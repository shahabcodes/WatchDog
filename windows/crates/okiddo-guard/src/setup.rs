//! Puts Okiddo Kids on this PC and takes it off again. Both need an administrator, and it only
//! comes off while no parent looks after the PC.

use crate::account::{Account, at_the_screen, called, is_administrator};
use crate::update::version;
use crate::words::Say;
use crate::{AGENT, DATA, FIRST, GUARD, PIPE, service};
use serde_json::Value;
use std::io::{self, BufRead, Error};
use std::os::windows::io::AsRawHandle;
use std::path::{Path, PathBuf};
use std::time::{Duration, Instant};
use windows::Win32::Foundation::{ERROR_SERVICE_DOES_NOT_EXIST, HANDLE, HLOCAL, LocalFree};
use windows::Win32::Security::Authorization::{ConvertStringSecurityDescriptorToSecurityDescriptorW, SDDL_REVISION_1};
use windows::Win32::Security::{PSECURITY_DESCRIPTOR, SECURITY_ATTRIBUTES};
use windows::Win32::Storage::FileSystem::{CreateDirectoryW, MOVEFILE_DELAY_UNTIL_REBOOT, MoveFileExW};
use windows::Win32::System::Com::{
    CLSCTX_INPROC_SERVER, COINIT_APARTMENTTHREADED, CoCreateInstance, CoInitializeEx, CoTaskMemFree, IPersistFile,
};
use windows::Win32::System::Pipes::GetNamedPipeServerProcessId;
use windows::Win32::System::Registry::{
    HKEY_LOCAL_MACHINE, REG_DWORD, REG_SZ, RRF_RT_REG_SZ, RegDeleteTreeW, RegGetValueW, RegSetKeyValueW,
};
use windows::Win32::System::Services::{
    ChangeServiceConfig2W, ChangeServiceConfigW, CloseServiceHandle, ControlService, CreateServiceW, DeleteService,
    ENUM_SERVICE_TYPE, OpenSCManagerW, OpenServiceW, QueryServiceStatus, SC_ACTION, SC_ACTION_RESTART, SC_HANDLE,
    SC_MANAGER_ALL_ACCESS, SERVICE_ALL_ACCESS, SERVICE_AUTO_START, SERVICE_CONFIG_DESCRIPTION,
    SERVICE_CONFIG_FAILURE_ACTIONS, SERVICE_CONFIG_FAILURE_ACTIONS_FLAG, SERVICE_CONTROL_STOP, SERVICE_DESCRIPTIONW,
    SERVICE_ERROR_NORMAL, SERVICE_FAILURE_ACTIONS_FLAG, SERVICE_FAILURE_ACTIONSW, SERVICE_STATUS, SERVICE_STOPPED,
    SERVICE_WIN32_OWN_PROCESS, StartServiceW,
};
use windows::Win32::UI::Shell::{
    FOLDERID_CommonPrograms, FOLDERID_ProgramFiles, IShellLinkW, IsUserAnAdmin, KF_FLAG_DEFAULT, SHGetKnownFolderPath,
    ShellExecuteW, ShellLink,
};
use windows::Win32::UI::WindowsAndMessaging::SW_SHOWNORMAL;
use windows::core::{GUID, HSTRING, Interface, PWSTR, w};

include!(concat!(env!("OUT_DIR"), "/files.rs"));

/// No questions: for an update.
pub const SILENT: &str = "--silent";
const OURS: &str = r"SOFTWARE\Okiddo Kids";
const LISTED: &str = r"SOFTWARE\Microsoft\Windows\CurrentVersion\Uninstall\OkiddoKids";
/// So that it also runs when Windows starts in safe mode.
const SAFE_MODE: [&str; 2] = [
    r"SYSTEM\CurrentControlSet\Control\SafeBoot\Minimal\OkiddoKids",
    r"SYSTEM\CurrentControlSet\Control\SafeBoot\Network\OkiddoKids",
];
/// Windows itself and its administrators, and nobody else.
const PRIVATE: &str = "O:BAD:P(A;OICI;FA;;;SY)(A;OICI;FA;;;BA)";
const STOPS_WITHIN: Duration = Duration::from_secs(30);

fn known(folder: &GUID) -> io::Result<PathBuf> {
    unsafe {
        let at = SHGetKnownFolderPath(folder, KF_FLAG_DEFAULT, None)?;
        let text = at.to_string().map_err(Error::other);
        CoTaskMemFree(Some(at.0.cast()));
        text.map(PathBuf::from)
    }
}

fn home() -> io::Result<PathBuf> {
    Ok(known(&FOLDERID_ProgramFiles)?.join("Okiddo Kids"))
}

fn read(key: &str, name: &str) -> Option<String> {
    let mut text = [0u16; 512];
    let mut size = size_of_val(&text) as u32;
    let (key, name) = (HSTRING::from(key), HSTRING::from(name));
    let into = Some(text.as_mut_ptr().cast());
    unsafe {
        RegGetValueW(
            HKEY_LOCAL_MACHINE,
            &key,
            &name,
            RRF_RT_REG_SZ,
            None,
            into,
            Some(&mut size),
        )
    }
    .ok()
    .ok()?;
    let len = text.iter().position(|c| *c == 0)?;
    Some(String::from_utf16_lossy(&text[..len]))
}

/// What setup wrote down, such as whose account it is. Only an administrator can change it.
pub fn kept(name: &str) -> Option<String> {
    read(OURS, name)
}

fn write(key: &str, name: &str, value: &str) -> io::Result<()> {
    let (key, name, value) = (HSTRING::from(key), HSTRING::from(name), HSTRING::from(value));
    let size = (value.len() + 1) * 2;
    unsafe {
        RegSetKeyValueW(
            HKEY_LOCAL_MACHINE,
            &key,
            &name,
            REG_SZ.0,
            Some(value.as_ptr().cast()),
            size as u32,
        )
    }
    .ok()?;
    Ok(())
}

fn write_number(key: &str, name: &str, value: u32) -> io::Result<()> {
    let (key, name) = (HSTRING::from(key), HSTRING::from(name));
    let from = Some((&raw const value).cast());
    unsafe { RegSetKeyValueW(HKEY_LOCAL_MACHINE, &key, &name, REG_DWORD.0, from, 4) }.ok()?;
    Ok(())
}

/// A handle to Windows' list of services, or to one of them.
struct Services(SC_HANDLE);

impl Drop for Services {
    fn drop(&mut self) {
        let _ = unsafe { CloseServiceHandle(self.0) };
    }
}

fn all_services() -> io::Result<Services> {
    Ok(Services(unsafe { OpenSCManagerW(None, None, SC_MANAGER_ALL_ACCESS) }?))
}

fn our_service(all: &Services) -> io::Result<Option<Services>> {
    match unsafe { OpenServiceW(all.0, service::NAME, SERVICE_ALL_ACCESS) } {
        Ok(s) => Ok(Some(Services(s))),
        Err(e) if e.code() == ERROR_SERVICE_DOES_NOT_EXIST.to_hresult() => Ok(None),
        Err(e) => Err(e.into()),
    }
}

fn stop(ours: &Services) -> io::Result<()> {
    let mut now = SERVICE_STATUS::default();
    // Not running already is as good.
    let _ = unsafe { ControlService(ours.0, SERVICE_CONTROL_STOP, &mut now) };
    let start = Instant::now();
    while start.elapsed() < STOPS_WITHIN {
        unsafe { QueryServiceStatus(ours.0, &mut now) }?;
        if now.dwCurrentState == SERVICE_STOPPED {
            return Ok(());
        }
        std::thread::sleep(Duration::from_millis(100));
    }
    Err(Error::other("the service did not stop"))
}

fn enlist(all: &Services, exe: &Path) -> io::Result<Services> {
    let line = HSTRING::from(format!("\"{}\" service", exe.display()));
    let (kind, start, wrong) = (SERVICE_WIN32_OWN_PROCESS, SERVICE_AUTO_START, SERVICE_ERROR_NORMAL);
    let name = w!("Okiddo Kids");
    let ours = match our_service(all)? {
        Some(s) => {
            let kind = ENUM_SERVICE_TYPE(kind.0);
            unsafe { ChangeServiceConfigW(s.0, kind, start, wrong, &line, None, None, None, None, None, name) }?;
            s
        }
        None => Services(unsafe {
            CreateServiceW(
                all.0,
                service::NAME,
                name,
                SERVICE_ALL_ACCESS,
                kind,
                start,
                wrong,
                &line,
                None,
                None,
                None,
                None,
                None,
            )
        }?),
    };
    let mut again = [SC_ACTION {
        Type: SC_ACTION_RESTART,
        Delay: 1000,
    }; 3];
    let failure = SERVICE_FAILURE_ACTIONSW {
        dwResetPeriod: 60 * 60,
        cActions: again.len() as u32,
        lpsaActions: again.as_mut_ptr(),
        ..Default::default()
    };
    // Also when it ends by itself with an error.
    let always = SERVICE_FAILURE_ACTIONS_FLAG {
        fFailureActionsOnNonCrashFailures: true.into(),
    };
    let mut about: Vec<u16> = "Keeps the rules that parents set on this computer."
        .encode_utf16()
        .chain([0])
        .collect();
    let about = SERVICE_DESCRIPTIONW {
        lpDescription: PWSTR(about.as_mut_ptr()),
    };
    unsafe {
        ChangeServiceConfig2W(
            ours.0,
            SERVICE_CONFIG_FAILURE_ACTIONS,
            Some((&raw const failure).cast()),
        )?;
        ChangeServiceConfig2W(
            ours.0,
            SERVICE_CONFIG_FAILURE_ACTIONS_FLAG,
            Some((&raw const always).cast()),
        )?;
        ChangeServiceConfig2W(ours.0, SERVICE_CONFIG_DESCRIPTION, Some((&raw const about).cast()))?;
    }
    Ok(ours)
}

/// Makes [folder] so that only Windows itself and administrators can open it.
pub fn private_folder(folder: &Path) -> io::Result<()> {
    if folder.exists() {
        return Ok(());
    }
    let mut who = PSECURITY_DESCRIPTOR::default();
    unsafe {
        ConvertStringSecurityDescriptorToSecurityDescriptorW(&HSTRING::from(PRIVATE), SDDL_REVISION_1, &mut who, None)?;
        let rights = SECURITY_ATTRIBUTES {
            nLength: size_of::<SECURITY_ATTRIBUTES>() as u32,
            lpSecurityDescriptor: who.0,
            bInheritHandle: false.into(),
        };
        let made = CreateDirectoryW(&HSTRING::from(folder.as_os_str()), Some(&rights));
        LocalFree(Some(HLOCAL(who.0)));
        Ok(made?)
    }
}

/// Puts the programs in [folder]: those this file carries, or else those beside it.
pub fn unpack(folder: &Path) -> io::Result<()> {
    let put = |name: &str, bytes: &[u8]| {
        let new = folder.join(format!("{name}.new"));
        std::fs::write(&new, bytes)?;
        std::fs::rename(new, folder.join(name))
    };
    for (name, bytes) in FILES {
        put(name, bytes)?;
    }
    if FILES.is_empty() {
        let exe = std::env::current_exe()?;
        let here = exe.parent().unwrap_or(&exe);
        if here != folder {
            for name in [AGENT, crate::WINDOW, GUARD] {
                put(name, &std::fs::read(here.join(name))?)?;
            }
        }
    }
    Ok(())
}

fn shortcut() -> io::Result<PathBuf> {
    Ok(known(&FOLDERID_CommonPrograms)?.join("Okiddo Kids.lnk"))
}

/// "Okiddo Kids" in the Start menu.
pub fn make_shortcut(at: &Path, to: &Path) -> io::Result<()> {
    unsafe {
        let _ = CoInitializeEx(None, COINIT_APARTMENTTHREADED);
        let link: IShellLinkW = CoCreateInstance(&ShellLink, None, CLSCTX_INPROC_SERVER)?;
        link.SetPath(&HSTRING::from(to.as_os_str()))?;
        link.cast::<IPersistFile>()?
            .Save(&HSTRING::from(at.as_os_str()), true)?;
    }
    Ok(())
}

/// Starts this program again with an administrator's password. True when Windows asked for it.
fn as_administrator(words: &[String]) -> bool {
    let Ok(exe) = std::env::current_exe() else { return false };
    let words = HSTRING::from(words.iter().map(|w| format!("\"{w}\" ")).collect::<String>());
    let exe = HSTRING::from(exe.as_os_str());
    let made = unsafe { ShellExecuteW(None, w!("runas"), &exe, &words, None, SW_SHOWNORMAL) };
    made.0 as usize > 32
}

fn administrator() -> bool {
    unsafe { IsUserAnAdmin() }.as_bool()
}

fn put_on(account: &Account) -> io::Result<()> {
    let folder = home()?;
    let all = all_services()?;
    if let Some(ours) = our_service(&all)? {
        stop(&ours)?;
    }
    let new = kept("Account").is_none();
    std::fs::create_dir_all(&folder)?;
    let data = folder.join(DATA);
    private_folder(&data)?;
    unpack(&folder)?;
    write(OURS, "Account", &account.sid)?;
    if new {
        std::fs::write(data.join(FIRST), "")?;
    }
    for key in SAFE_MODE {
        write(key, "", "Service")?;
    }
    let guard = folder.join(GUARD);
    for (name, value) in [
        ("DisplayName", "Okiddo Kids"),
        ("DisplayVersion", env!("CARGO_PKG_VERSION")),
        ("Publisher", "Okiddo"),
        ("DisplayIcon", &folder.join(crate::WINDOW).display().to_string()),
        ("UninstallString", &format!("\"{}\" uninstall", guard.display())),
    ] {
        write(LISTED, name, value)?;
    }
    write_number(LISTED, "NoModify", 1)?;
    write_number(LISTED, "NoRepair", 1)?;
    make_shortcut(&shortcut()?, &folder.join(crate::WINDOW))?;
    let ours = enlist(&all, &guard)?;
    unsafe { StartServiceW(ours.0, None) }?;
    Ok(())
}

/// Puts it on this PC, or a newer version over an older one with everything kept.
pub fn install(words: &[String]) -> bool {
    let silent = words.iter().any(|w| w == SILENT);
    let say = |what: Say, detail: &str| silent || what.show(detail);
    if !administrator() {
        return !silent && as_administrator(words);
    }
    let there = read(LISTED, "DisplayVersion").and_then(|v| version(&v));
    if there > version(env!("CARGO_PKG_VERSION")) {
        say(Say::Older, "");
        return false;
    }
    let named = words.iter().position(|w| w == "--for").and_then(|i| words.get(i + 1));
    let account = match (named, kept("Account")) {
        (Some(name), _) => called(name),
        (None, Some(sid)) => Ok(Account {
            sid,
            name: String::new(),
        }),
        (None, None) => at_the_screen(),
    };
    let done = account.and_then(|account| {
        // Over an older version there is nothing to ask.
        if !account.name.is_empty() {
            let ready = if is_administrator(&account.sid) {
                Say::ReadyAdministrator
            } else {
                Say::Ready
            };
            if !say(ready, &account.name) {
                return Ok(false);
            }
        }
        put_on(&account).map(|()| true)
    });
    match done {
        Ok(true) => say(Say::Installed, ""),
        Ok(false) => false,
        Err(e) => {
            say(Say::Failed, &e.to_string());
            false
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum Looked {
    /// A parent looks after this PC.
    After,
    /// Nobody does.
    Alone,
    /// The program that knows didn't say.
    Unknown,
}

/// Asks [agent], the program that keeps the rules. Another program on its pipe is not believed.
pub fn looked_after(pipe: &str, agent: &Path) -> Looked {
    let Ok(file) = std::fs::OpenOptions::new().read(true).write(true).open(pipe) else {
        return Looked::Unknown;
    };
    let mut pid = 0;
    let there = unsafe { GetNamedPipeServerProcessId(HANDLE(file.as_raw_handle()), &mut pid) }.is_ok();
    let same = |p: PathBuf| p.as_os_str().eq_ignore_ascii_case(agent.as_os_str());
    if !there || !okiddo_windows::program::path_of(pid).is_some_and(same) {
        return Looked::Unknown;
    }
    // Icons, news and the state come as lines; the state comes at once.
    for line in io::BufReader::new(file).lines().take(20) {
        let Ok(line) = line else { break };
        let Ok(v) = serde_json::from_str::<Value>(&line) else {
            break;
        };
        let state = &v["state"];
        match (state["loaded"].as_bool(), state["supervised"].as_bool()) {
            (Some(true), Some(false)) => return Looked::Alone,
            (_, Some(true)) => return Looked::After,
            _ => {}
        }
    }
    Looked::Unknown
}

fn take_off() -> io::Result<()> {
    let folder = home()?;
    let all = all_services()?;
    if let Some(ours) = our_service(&all)? {
        stop(&ours)?;
        unsafe { DeleteService(ours.0) }?;
    }
    for key in SAFE_MODE.into_iter().chain([LISTED, OURS]) {
        let _ = unsafe { RegDeleteTreeW(HKEY_LOCAL_MACHINE, &HSTRING::from(key)) };
    }
    let _ = std::fs::remove_file(shortcut()?);
    std::fs::remove_dir_all(folder.join(DATA))?;
    std::fs::remove_file(folder.join(AGENT))?;
    std::fs::remove_file(folder.join(crate::WINDOW))?;
    // This very program can't take itself away: Windows does that when it next starts.
    for last in [folder.join(GUARD), folder] {
        let last = HSTRING::from(last.as_os_str());
        let _ = unsafe { MoveFileExW(&last, None, MOVEFILE_DELAY_UNTIL_REBOOT) };
    }
    Ok(())
}

pub fn uninstall(words: &[String]) -> bool {
    if !administrator() {
        return as_administrator(words);
    }
    let agent = home().map(|h| h.join(AGENT)).unwrap_or_default();
    match looked_after(PIPE, &agent) {
        Looked::After => Say::AskAParent.show(""),
        Looked::Unknown => Say::NotRunning.show(""),
        Looked::Alone => {
            if !Say::TakeOff.show("") {
                return false;
            }
            match take_off() {
                Ok(()) => return Say::TakenOff.show(""),
                Err(e) => Say::Failed.show(&e.to_string()),
            }
        }
    };
    false
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn only_the_real_agent_can_say_that_no_parent_looks_after_the_pc() {
        assert_eq!(
            looked_after(r"\\.\pipe\OkiddoNobodyHere", Path::new("x")),
            Looked::Unknown
        );
    }

    #[test]
    fn the_shortcut_and_the_private_folder_are_made() {
        let folder = std::env::temp_dir().join(format!("okiddo-setup-{}", std::process::id()));
        std::fs::create_dir_all(&folder).unwrap();
        make_shortcut(&folder.join("x.lnk"), &std::env::current_exe().unwrap()).unwrap();
        assert!(std::fs::metadata(folder.join("x.lnk")).unwrap().len() > 100);
        std::fs::remove_dir_all(&folder).unwrap();
    }
}
