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
use windows::Win32::Security::{DACL_SECURITY_INFORMATION, PSECURITY_DESCRIPTOR, SECURITY_ATTRIBUTES};
use windows::Win32::Storage::FileSystem::{CreateDirectoryW, MOVEFILE_DELAY_UNTIL_REBOOT, MoveFileExW};
use windows::Win32::System::Com::{
    CLSCTX_INPROC_SERVER, COINIT_APARTMENTTHREADED, CoCreateInstance, CoInitializeEx, CoTaskMemFree, IPersistFile,
};
use windows::Win32::System::Pipes::GetNamedPipeServerProcessId;
use windows::Win32::System::Registry::{
    HKEY, HKEY_LOCAL_MACHINE, REG_DWORD, REG_SAM_FLAGS, REG_SZ, RRF_RT_REG_SZ, RegCloseKey, RegDeleteTreeW,
    RegGetValueW, RegOpenKeyExW, RegSetKeySecurity, RegSetKeyValueW,
};
use windows::Win32::System::Services::{
    ChangeServiceConfig2W, ChangeServiceConfigW, CloseServiceHandle, ControlService, CreateServiceW, DeleteService,
    ENUM_SERVICE_TYPE, OpenSCManagerW, OpenServiceW, QueryServiceStatus, SC_ACTION, SC_ACTION_RESTART, SC_HANDLE,
    SC_MANAGER_ALL_ACCESS, SERVICE_ALL_ACCESS, SERVICE_AUTO_START, SERVICE_CONFIG_DESCRIPTION,
    SERVICE_CONFIG_FAILURE_ACTIONS, SERVICE_CONFIG_FAILURE_ACTIONS_FLAG, SERVICE_CONTROL_STOP, SERVICE_DESCRIPTIONW,
    SERVICE_ERROR_NORMAL, SERVICE_FAILURE_ACTIONS_FLAG, SERVICE_FAILURE_ACTIONSW, SERVICE_STATUS, SERVICE_STOPPED,
    SERVICE_WIN32_OWN_PROCESS, SetServiceObjectSecurity, StartServiceW,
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
// Only a build with OKIDDO_HIDDEN set hides the app; by default it is in plain sight.
const HIDDEN: bool = option_env!("OKIDDO_HIDDEN").is_some();
// The service's own permissions. Locked: an administrator may see and start it,
// but not stop, reconfigure or delete it through Windows' own tools — only the
// `uninstall` command (which unlocks it first, once no parent looks after the PC)
// takes it off. Open: stop and delete work, as Windows sets them by default.
// SYSTEM keeps full control either way. An administrator who deliberately rewrites
// these permissions can still remove it; this stops the everyday ways, not that.
const LOCKED: &str = "D:(A;;CCDCLCSWRPWPDTLOCRSDRCWDWO;;;SY)(A;;CCLCSWRPLOCRRCWD;;;BA)(A;;CCLCSWLOCRRC;;;IU)";
const OPEN: &str = "D:(A;;CCDCLCSWRPWPDTLOCRSDRCWDWO;;;SY)(A;;CCDCLCSWRPWPDTLOCRSDRCWDWO;;;BA)";
// The service's OWN registry key, under SYSTEM\CurrentControlSet\Services. Locking
// the service object above stops Windows' service tools, but an administrator could
// still flip the start value in the registry by hand; these permissions stop that
// everyday edit too. Protected (no inherited rights), SYSTEM keeps full control, and
// administrators keep only read and the right to rewrite these permissions (so the
// gated uninstall, which runs through Windows' own service manager as SYSTEM, still
// works) — not to change a value directly. The signed-in child gets read only. As
// with the service object, an administrator who deliberately rewrites these can still
// get in; this stops the everyday way, not that.
const LOCKED_KEY: &str = "D:P(A;CI;KA;;;SY)(A;CI;KRWD;;;BA)(A;CI;KR;;;IU)";
const OPEN_KEY: &str = "D:(A;CI;KA;;;SY)(A;CI;KA;;;BA)(A;CI;KR;;;IU)";
const PROGRAMS: [&str; 3] = [AGENT, crate::WINDOW, GUARD];
const STOPS_WITHIN: Duration = Duration::from_secs(if cfg!(test) { 1 } else { 30 });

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

fn open_service(all: &Services, access: u32) -> io::Result<Option<Services>> {
    match unsafe { OpenServiceW(all.0, service::NAME, access) } {
        Ok(s) => Ok(Some(Services(s))),
        Err(e) if e.code() == ERROR_SERVICE_DOES_NOT_EXIST.to_hresult() => Ok(None),
        Err(e) => Err(e.into()),
    }
}
fn our_service(all: &Services) -> io::Result<Option<Services>> {
    open_service(all, SERVICE_ALL_ACCESS)
}
// The standard right to rewrite an object's permissions; administrators keep it
// even while the service is [LOCKED], so the gated uninstall can open it up again.
const WRITE_DAC: u32 = 0x0004_0000;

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
    let more = [
        (SERVICE_CONFIG_FAILURE_ACTIONS, (&raw const failure).cast()),
        (SERVICE_CONFIG_FAILURE_ACTIONS_FLAG, (&raw const always).cast()),
        (SERVICE_CONFIG_DESCRIPTION, (&raw const about).cast()),
    ];
    for (what, value) in more {
        // A PC that won't have one of these still gets its service, which matters more.
        let _ = unsafe { ChangeServiceConfig2W(ours.0, what, Some(value)) };
    }
    Ok(ours)
}

/// Makes [folder] so that only Windows itself and administrators can open it.
// Sets the service's own permissions (see [LOCKED] and [OPEN]). Best effort: a
// system that does not keep service permissions, such as a Wine box, simply
// ignores it, and the gated uninstall still works there.
fn set_security(service: &Services, locked: bool) -> io::Result<()> {
    let sddl = HSTRING::from(if locked { LOCKED } else { OPEN });
    let mut who = PSECURITY_DESCRIPTOR::default();
    unsafe {
        ConvertStringSecurityDescriptorToSecurityDescriptorW(&sddl, SDDL_REVISION_1, &mut who, None)?;
        let done = SetServiceObjectSecurity(service.0, DACL_SECURITY_INFORMATION, who);
        LocalFree(Some(HLOCAL(who.0)));
        done?;
    }
    Ok(())
}

/// Locks or opens the service's own registry key, the way [set_security] does the
/// service object (see [LOCKED_KEY] and [OPEN_KEY]). The subkey name is
/// [`service::NAME`]. Best effort: a system that does not apply it still gets its
/// service, and opening a key whose permissions already bar this caller simply fails.
fn set_service_key(locked: bool) -> io::Result<()> {
    let sddl = HSTRING::from(if locked { LOCKED_KEY } else { OPEN_KEY });
    let mut key = HKEY::default();
    unsafe {
        // WRITE_DAC | READ_CONTROL: only the right to rewrite the key's permissions.
        RegOpenKeyExW(
            HKEY_LOCAL_MACHINE,
            w!(r"SYSTEM\CurrentControlSet\Services\OkiddoKids"),
            None,
            REG_SAM_FLAGS(0x0006_0000),
            &mut key,
        )
        .ok()?;
        let mut who = PSECURITY_DESCRIPTOR::default();
        let done = ConvertStringSecurityDescriptorToSecurityDescriptorW(&sddl, SDDL_REVISION_1, &mut who, None)
            .and_then(|()| RegSetKeySecurity(key, DACL_SECURITY_INFORMATION, who).ok());
        if !who.0.is_null() {
            LocalFree(Some(HLOCAL(who.0)));
        }
        let _ = RegCloseKey(key);
        done?;
    }
    Ok(())
}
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

fn beside(file: &Path, end: &str) -> PathBuf {
    PathBuf::from(format!("{}.{end}", file.display()))
}

/// Writes the programs beside those in [folder], as ".new": the ones this file carries, or else
/// those next to it. Nothing that runs is touched yet.
pub fn unpack(folder: &Path) -> io::Result<()> {
    let put = |name: &str, bytes: &[u8]| std::fs::write(beside(&folder.join(name), "new"), bytes);
    for (name, bytes) in FILES {
        put(name, bytes)?;
    }
    if FILES.is_empty() {
        let exe = std::env::current_exe()?;
        let here = exe.parent().unwrap_or(&exe);
        if here != folder {
            for name in PROGRAMS {
                put(name, &std::fs::read(here.join(name))?)?;
            }
        }
    }
    Ok(())
}

fn keep_trying(what: impl Fn() -> io::Result<()>) -> io::Result<()> {
    let start = Instant::now();
    loop {
        match what() {
            Err(_) if start.elapsed() < STOPS_WITHIN => std::thread::sleep(Duration::from_millis(100)),
            done => return done,
        }
    }
}

/// Puts the ".new" programs in their places: all of them, or none if one can't be moved. The old
/// ones step aside, which works even while they run.
pub fn swap(folder: &Path) -> io::Result<()> {
    let mark = format!("old{}", std::process::id());
    let mut done: Vec<PathBuf> = Vec::new();
    for name in PROGRAMS {
        let (file, had) = (folder.join(name), folder.join(name).exists());
        if !beside(&file, "new").exists() {
            continue;
        }
        let moved = if had {
            keep_trying(|| std::fs::rename(&file, beside(&file, &mark)))
        } else {
            Ok(())
        };
        let put = moved.and_then(|()| {
            std::fs::rename(beside(&file, "new"), &file).inspect_err(|_| {
                if had {
                    let _ = std::fs::rename(beside(&file, &mark), &file);
                }
            })
        });
        if let Err(e) = put {
            for file in done.iter().filter(|f| beside(f, &mark).exists()) {
                let _ = std::fs::rename(file, beside(file, "new"));
                let _ = std::fs::rename(beside(file, &mark), file);
            }
            return Err(e);
        }
        done.push(file);
    }
    for old in std::fs::read_dir(folder)?.flatten() {
        // One that still runs goes the next time.
        if old
            .path()
            .extension()
            .is_some_and(|e| e.to_string_lossy().starts_with("old"))
        {
            let _ = std::fs::remove_file(old.path());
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
    std::fs::create_dir_all(&folder)?;
    unpack(&folder)?;
    // An earlier install may have locked the service against administrators; open
    // it up so it can be stopped and reconfigured here. It is locked again at the end.
    if let Some(writable) = open_service(&all, WRITE_DAC)? {
        let _ = set_security(&writable, false);
    }
    let _ = set_service_key(false);
    let before = our_service(&all)?;
    let done = put_in(account, &folder, &all, before.as_ref());
    if let (Err(_), Some(ours)) = (&done, &before) {
        // The version that was there goes on keeping the rules.
        let _ = unsafe { StartServiceW(ours.0, None) };
    }
    done
}

fn put_in(account: &Account, folder: &Path, all: &Services, before: Option<&Services>) -> io::Result<()> {
    if let Some(ours) = before {
        stop(ours)?;
    }
    let new = kept("Account").is_none();
    let data = folder.join(DATA);
    private_folder(&data)?;
    swap(folder)?;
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
    // A hidden build keeps the entry (so it can still be removed in its own way) but
    // marks it a system component, which keeps it out of the list of installed apps,
    // and leaves no Start-menu shortcut.
    if HIDDEN {
        write_number(LISTED, "SystemComponent", 1)?;
        let _ = std::fs::remove_file(shortcut()?);
    } else {
        make_shortcut(&shortcut()?, &folder.join(crate::WINDOW))?;
    }
    let ours = enlist(all, &guard)?;
    unsafe { StartServiceW(ours.0, None) }?;
    let _ = set_security(&ours, true);
    let _ = set_service_key(true);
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
    // Undo the install-time lock first: open it for only the right to rewrite its
    // permissions (which administrators keep), open them up, then stop and delete.
    if let Some(writable) = open_service(&all, WRITE_DAC)? {
        let _ = set_security(&writable, false);
    }
    let _ = set_service_key(false);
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
    // Under another name, so that one set up again before that stays.
    let last = folder.join(format!("{GUARD}.old{}", std::process::id()));
    std::fs::rename(folder.join(GUARD), &last)?;
    for last in [last, folder] {
        let last = HSTRING::from(last.as_os_str());
        let _ = unsafe { MoveFileExW(&last, None, MOVEFILE_DELAY_UNTIL_REBOOT) };
    }
    Ok(())
}

pub fn uninstall(words: &[String]) -> bool {
    if !administrator() {
        return as_administrator(words);
    }
    let folder = home().unwrap_or_default();
    // Without an account it never reached the server, so no parent can have joined.
    let never_joined = folder.join(DATA).is_dir()
        && std::fs::read_dir(folder.join(DATA)).is_ok_and(|mut all| {
            !all.any(|f| f.map_or(true, |f| f.file_name().to_string_lossy().starts_with("account.bin")))
        });
    let looked = if never_joined {
        Looked::Alone
    } else {
        looked_after(PIPE, &folder.join(AGENT))
    };
    match looked {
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
    fn new_programs_are_put_in_together_or_not_at_all() {
        use std::os::windows::fs::OpenOptionsExt;
        let folder = std::env::temp_dir().join(format!("okiddo-swap-{}", std::process::id()));
        std::fs::create_dir_all(&folder).unwrap();
        let write = |end: &str, text: &str| {
            for name in PROGRAMS {
                std::fs::write(folder.join(format!("{name}{end}")), text).unwrap();
            }
        };
        let all = |text: &str| {
            PROGRAMS
                .iter()
                .all(|n| std::fs::read_to_string(folder.join(n)).unwrap() == text)
        };
        write("", "one");
        write(".new", "two");
        // Somebody holds the last one, and lets nobody move it.
        let held = std::fs::OpenOptions::new()
            .read(true)
            .share_mode(1)
            .open(folder.join(GUARD))
            .unwrap();
        assert!(swap(&folder).is_err() && all("one"));
        drop(held);
        write(".new", "two");
        swap(&folder).unwrap();
        assert!(all("two"));
        assert_eq!(std::fs::read_dir(&folder).unwrap().count(), PROGRAMS.len());
        std::fs::remove_dir_all(&folder).unwrap();
    }

    #[test]
    fn the_shortcut_and_the_private_folder_are_made() {
        let folder = std::env::temp_dir().join(format!("okiddo-setup-{}", std::process::id()));
        std::fs::create_dir_all(&folder).unwrap();
        make_shortcut(&folder.join("x.lnk"), &std::env::current_exe().unwrap()).unwrap();
        assert!(std::fs::metadata(folder.join("x.lnk")).unwrap().len() > 100);
        std::fs::remove_dir_all(&folder).unwrap();
    }

    // The right administrators keep on a locked service, read straight from the
    // security text Windows parses. CC query, LC status, SW enum, RP start,
    // LO interrogate, CR user control, RC read, WD rewrite-permissions — but not
    // WP stop, SD delete or DC reconfigure.
    fn administrators_may(sddl: &str) -> u32 {
        use windows::Win32::Security::{ACCESS_ALLOWED_ACE, ACL, GetAce, GetSecurityDescriptorDacl};
        use windows::core::BOOL;
        unsafe {
            let mut who = PSECURITY_DESCRIPTOR::default();
            ConvertStringSecurityDescriptorToSecurityDescriptorW(&HSTRING::from(sddl), SDDL_REVISION_1, &mut who, None)
                .unwrap();
            let (mut present, mut defaulted) = (BOOL::default(), BOOL::default());
            let mut dacl: *mut ACL = std::ptr::null_mut();
            GetSecurityDescriptorDacl(who, &mut present, &mut dacl, &mut defaulted).unwrap();
            // Our lists put administrators second, after SYSTEM.
            let mut ace: *mut core::ffi::c_void = std::ptr::null_mut();
            GetAce(dacl, 1, &mut ace).unwrap();
            let mask = (*ace.cast::<ACCESS_ALLOWED_ACE>()).Mask;
            LocalFree(Some(HLOCAL(who.0)));
            mask
        }
    }

    #[test]
    fn a_locked_service_keeps_administrators_from_stopping_or_removing_it() {
        const STOP: u32 = 0x0020;
        const DELETE: u32 = 0x0001_0000;
        const CHANGE_CONFIG: u32 = 0x0002;
        const START: u32 = 0x0010;
        const WRITE_DAC: u32 = 0x0004_0000;
        let locked = administrators_may(LOCKED);
        assert_eq!(
            locked & (STOP | DELETE | CHANGE_CONFIG),
            0,
            "must deny stop, delete and reconfigure"
        );
        assert_eq!(locked & START, START, "may still start it");
        assert_eq!(
            locked & WRITE_DAC,
            WRITE_DAC,
            "the gated uninstall reopens the permissions"
        );
        let open = administrators_may(OPEN);
        assert_eq!(
            open & (STOP | DELETE),
            STOP | DELETE,
            "an open service can be stopped and deleted"
        );
    }

    #[test]
    #[allow(clippy::assertions_on_constants)] // guards the default: a plain build must stay visible
    fn the_app_is_visible_unless_a_build_asks_to_hide_it() {
        assert!(!HIDDEN, "OKIDDO_HIDDEN was set while building the tests");
    }
}
