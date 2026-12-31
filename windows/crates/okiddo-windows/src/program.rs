//! A running program: what it is called and how it is closed.

use std::os::windows::fs::OpenOptionsExt;
use std::os::windows::io::AsRawHandle;
use std::path::{Path, PathBuf};
use windows::Win32::Foundation::{CloseHandle, FILETIME, HANDLE, HLOCAL, HWND, LPARAM, LocalFree, WPARAM};
use windows::Win32::Security::Authorization::{ConvertSidToStringSidW, GetNamedSecurityInfoW, SE_FILE_OBJECT};
use windows::Win32::Security::{
    AdjustTokenPrivileges, ImpersonateLoggedOnUser, LookupPrivilegeValueW, OWNER_SECURITY_INFORMATION,
    PSECURITY_DESCRIPTOR, PSID, SE_BACKUP_NAME, SE_PRIVILEGE_ENABLED, TOKEN_ADJUST_PRIVILEGES, TOKEN_PRIVILEGES,
};
use windows::Win32::Storage::FileSystem::{
    BY_HANDLE_FILE_INFORMATION, FILE_BASIC_INFO, FILE_FLAG_BACKUP_SEMANTICS, FileBasicInfo, GetFileInformationByHandle,
    GetFileInformationByHandleEx, GetFileVersionInfoSizeW, GetFileVersionInfoW, VerQueryValueW,
};
use windows::Win32::System::ProcessStatus::{
    EnumProcesses, GetProcessMemoryInfo, PROCESS_MEMORY_COUNTERS, PROCESS_MEMORY_COUNTERS_EX,
};
use windows::Win32::System::RemoteDesktop::{ProcessIdToSessionId, WTSQueryUserToken};
use windows::Win32::System::SystemInformation::{GetSystemWindowsDirectoryW, GetTickCount64};
use windows::Win32::System::Threading::{
    BELOW_NORMAL_PRIORITY_CLASS, GetCurrentProcess, GetProcessTimes, OpenProcess, OpenProcessToken,
    PROCESS_ACCESS_RIGHTS, PROCESS_NAME_WIN32, PROCESS_QUERY_LIMITED_INFORMATION, PROCESS_SYNCHRONIZE,
    PROCESS_TERMINATE, QueryFullProcessImageNameW, SetPriorityClass, TerminateProcess, WaitForSingleObject,
};
use windows::Win32::System::WindowsProgramming::QueryUnbiasedInterruptTime;
use windows::Win32::UI::WindowsAndMessaging::{
    IsWindowVisible, PostMessageW, SW_SHOWMINNOACTIVE, ShowWindowAsync, WM_CLOSE,
};
use windows::core::{HSTRING, PWSTR};

const LONGEST_PATH: usize = 32_768;
const LONGEST_NAME: usize = 200;
/// The server takes names up to this long.
const LONGEST_LABEL: usize = 100;

struct Process(HANDLE);

impl Process {
    fn open(pid: u32, rights: PROCESS_ACCESS_RIGHTS) -> Option<Self> {
        unsafe { OpenProcess(rights, false, pid) }.ok().map(Self)
    }
}

impl Drop for Process {
    fn drop(&mut self) {
        let _ = unsafe { CloseHandle(self.0) };
    }
}

/// A window and the program it belongs to.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Program {
    pub window: isize,
    pub pid: u32,
    pub path: PathBuf,
}

impl Program {
    pub(crate) fn of(window: HWND, pid: u32) -> Option<Self> {
        Some(Self {
            window: window.0 as isize,
            pid,
            path: path_of(pid)?,
        })
    }

    /// The app's name in the rules, such as "win.minecraft".
    pub fn app(&self) -> String {
        app_id(&self.path)
    }

    /// A part of Windows itself: a game renamed to "explorer.exe" is still a game.
    pub fn essential(&self) -> bool {
        windows_folder().is_some_and(|w| essential(&self.path, &w)) && belongs_to_windows(&self.path)
    }

    /// As if the child pressed the X, so the app can ask to save.
    pub fn ask_to_close(&self) {
        let _ = unsafe { PostMessageW(Some(self.hwnd()), WM_CLOSE, WPARAM(0), LPARAM(0)) };
    }

    pub fn put_away(&self) {
        let _ = unsafe { ShowWindowAsync(self.hwnd(), SW_SHOWMINNOACTIVE) };
    }

    /// Ends it at once, if the number still belongs to the same program.
    pub fn end(&self) -> bool {
        path_of(self.pid).is_some_and(|p| p == self.path)
            && Process::open(self.pid, PROCESS_TERMINATE).is_some_and(|p| unsafe { TerminateProcess(p.0, 1) }.is_ok())
    }

    /// Its window is still there. Put away counts; closed to the tray doesn't.
    pub fn open(&self) -> bool {
        self.running() && unsafe { IsWindowVisible(self.hwnd()) }.as_bool()
    }

    /// The name its maker gave it, such as "Minecraft Launcher", or else the file's.
    pub fn label(&self) -> String {
        described(&self.path).unwrap_or_else(|| self.path.file_stem().unwrap_or_default().to_string_lossy().into())
    }

    pub fn running(&self) -> bool {
        path_of(self.pid).is_some_and(|p| p == self.path)
    }

    fn hwnd(&self) -> HWND {
        HWND(self.window as *mut _)
    }
}

/// Where the program with this number is on the disk.
pub fn path_of(pid: u32) -> Option<PathBuf> {
    let process = Process::open(pid, PROCESS_QUERY_LIMITED_INFORMATION)?;
    let mut name = vec![0u16; LONGEST_PATH];
    let mut len = name.len() as u32;
    let into = PWSTR(name.as_mut_ptr());
    unsafe { QueryFullProcessImageNameW(process.0, PROCESS_NAME_WIN32, into, &mut len) }.ok()?;
    Some(String::from_utf16_lossy(&name[..len as usize]).into())
}

/// "FileDescription" from the program's version details.
pub(crate) fn described(path: &Path) -> Option<String> {
    if far(path) {
        return None;
    }
    let file = HSTRING::from(path.as_os_str());
    let size = unsafe { GetFileVersionInfoSizeW(&file, None) };
    let mut data = vec![0u8; size as usize];
    unsafe { GetFileVersionInfoW(&file, None, size, data.as_mut_ptr().cast()) }.ok()?;
    let read = |what: &str| {
        let (mut at, mut len) = (std::ptr::null_mut(), 0u32);
        let found = unsafe { VerQueryValueW(data.as_ptr().cast(), &HSTRING::from(what), &mut at, &mut len) };
        (found.as_bool() && !at.is_null() && len > 0).then_some((at.cast::<u16>(), len as usize))
    };
    let (language, words) = read("\\VarFileInfo\\Translation")?;
    if words < 4 {
        return None;
    }
    let (language, page) = unsafe { (language.read_unaligned(), language.add(1).read_unaligned()) };
    let (text, len) = read(&format!("\\StringFileInfo\\{language:04x}{page:04x}\\FileDescription"))?;
    let name = String::from_utf16_lossy(unsafe { std::slice::from_raw_parts(text, len) });
    let name = name.trim_end_matches('\0').trim();
    (!name.is_empty()).then(|| name.chars().take(LONGEST_LABEL).collect())
}

/// A file as the disk knows it: the same after a new name, another one for a copy.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct FileMark {
    pub id: String,
    pub size: u64,
    /// When it came onto this PC, in milliseconds.
    pub created: i64,
    /// When anything about it last changed, its dates included.
    pub changed: i64,
    /// Somebody closed it to other programs.
    pub hidden: bool,
}

pub fn file_mark(path: &Path) -> Option<FileMark> {
    if far(path) {
        return None;
    }
    let hidden = std::fs::File::open(path).is_err();
    let file = std::fs::OpenOptions::new()
        .read(true)
        .custom_flags(FILE_FLAG_BACKUP_SEMANTICS.0)
        .open(path)
        .ok()?;
    let handle = HANDLE(file.as_raw_handle());
    let (mut info, mut dates) = (BY_HANDLE_FILE_INFORMATION::default(), FILE_BASIC_INFO::default());
    unsafe {
        GetFileInformationByHandle(handle, &mut info).ok()?;
        let into = (&raw mut dates).cast();
        GetFileInformationByHandleEx(handle, FileBasicInfo, into, size_of::<FILE_BASIC_INFO>() as u32).ok()?;
    }
    // Windows counts tenths of microseconds since 1601.
    let millis = |t: i64| t / 10_000 - 11_644_473_600_000;
    Some(FileMark {
        id: format!(
            "{:x}-{:x}-{:x}",
            info.dwVolumeSerialNumber, info.nFileIndexHigh, info.nFileIndexLow
        ),
        size: file.metadata().ok()?.len(),
        created: millis(dates.CreationTime),
        changed: millis(dates.ChangeTime),
        hidden,
    })
}

/// Came with Windows.
pub fn of_windows(path: &Path) -> bool {
    windows_folder().is_some_and(|w| inside(path, &w)) && belongs_to_windows(path)
}

fn inside(path: &Path, folder: &Path) -> bool {
    let (path, folder) = (
        path.to_string_lossy().to_lowercase(),
        folder.to_string_lossy().to_lowercase(),
    );
    path.strip_prefix(folder.trim_end_matches('\\'))
        .is_some_and(|rest| rest.starts_with('\\'))
}

fn windows_folder() -> Option<PathBuf> {
    let mut name = [0u16; 260];
    let len = unsafe { GetSystemWindowsDirectoryW(Some(&mut name)) } as usize;
    (len > 0 && len < name.len()).then(|| String::from_utf16_lossy(&name[..len]).into())
}

/// Windows' own parts that must keep working while everything else is closed, and where they are.
/// The name alone says nothing: a game can be called "explorer.exe" too.
const IN_WINDOWS: [&str; 1] = ["explorer"];
const IN_SYSTEM: [&str; 10] = [
    "logonui",
    "shellhost",
    "consent",
    "credentialuibroker",
    "sihost",
    "dwm",
    // For those who need them to use the PC at all.
    "narrator",
    "magnify",
    "osk",
    "voiceaccess",
];
const IN_SYSTEM_APPS: [&str; 6] = [
    "lockapp",
    "startmenuexperiencehost",
    "searchhost",
    "searchapp",
    "shellexperiencehost",
    "textinputhost",
];

fn stem(path: &Path) -> String {
    path.file_stem().unwrap_or_default().to_string_lossy().to_lowercase()
}

fn essential(path: &Path, windows: &Path) -> bool {
    let name = stem(path);
    let right_in = |folder: &Path| {
        path.parent()
            .is_some_and(|p| p.as_os_str().eq_ignore_ascii_case(folder))
    };
    let has = |list: &[&str]| list.contains(&name.as_str());
    (right_in(windows) && has(&IN_WINDOWS))
        || (right_in(&windows.join("System32")) && has(&IN_SYSTEM))
        || (inside(path, &windows.join("SystemApps")) && has(&IN_SYSTEM_APPS))
}

/// Put there by Windows or an administrator. A few folders inside Windows let anybody write, but
/// what a child puts there belongs to the child.
fn belongs_to_windows(path: &Path) -> bool {
    let (mut owner, mut all) = (PSID::default(), PSECURITY_DESCRIPTOR::default());
    let file = HSTRING::from(path.as_os_str());
    let what = OWNER_SECURITY_INFORMATION;
    unsafe {
        let read = GetNamedSecurityInfoW(
            &file,
            SE_FILE_OBJECT,
            what,
            Some(&mut owner),
            None,
            None,
            None,
            &mut all,
        );
        if read.is_err() {
            return false;
        }
        let mut text = PWSTR::null();
        let known = ConvertSidToStringSidW(owner, &mut text).is_ok() && {
            let sid = text.to_string().unwrap_or_default();
            LocalFree(Some(HLOCAL(text.0.cast())));
            OWNERS.contains(&sid.as_str())
        };
        LocalFree(Some(HLOCAL(all.0)));
        known
    }
}

/// Windows itself, administrators, and Windows' own installer.
const OWNERS: [&str; 3] = [
    "S-1-5-18",
    "S-1-5-32-544",
    "S-1-5-80-956008885-3418522649-1831038044-1853292631-2271478464",
];

/// The frame that Windows puts around some Store apps.
pub(crate) fn is_frame(path: &Path) -> bool {
    windows_folder().is_some_and(|w| {
        let frame = w.join("System32\\ApplicationFrameHost.exe");
        path.as_os_str().eq_ignore_ascii_case(frame.as_os_str())
    })
}

/// On another computer. Never opened: that would show this PC's own sign-in to it.
pub(crate) fn far(path: &Path) -> bool {
    path.as_os_str().as_encoded_bytes().starts_with(br"\\")
}

/// Lets this program read files that somebody closed to it. Only Windows itself may.
pub fn read_everything() {
    let mut token = HANDLE::default();
    let mut right = TOKEN_PRIVILEGES {
        PrivilegeCount: 1,
        ..Default::default()
    };
    right.Privileges[0].Attributes = SE_PRIVILEGE_ENABLED;
    unsafe {
        if LookupPrivilegeValueW(None, SE_BACKUP_NAME, &mut right.Privileges[0].Luid).is_ok()
            && OpenProcessToken(GetCurrentProcess(), TOKEN_ADJUST_PRIVILEGES, &mut token).is_ok()
        {
            let _ = AdjustTokenPrivileges(token, false, Some(&right), 0, None, None);
            let _ = CloseHandle(token);
        }
    }
}

/// On this thread, sees the PC as whoever is signed in here does. For reading what they made.
pub fn as_the_child() {
    let (mut session, mut token) = (0, HANDLE::default());
    unsafe {
        if ProcessIdToSessionId(std::process::id(), &mut session).is_ok()
            && WTSQueryUserToken(session, &mut token).is_ok()
        {
            let _ = ImpersonateLoggedOnUser(token);
            let _ = CloseHandle(token);
        }
    }
}

/// Ends every program that runs from [path], except this one.
pub fn end_all(path: &Path) {
    let mut pids = vec![0u32; 4096];
    let mut size = 0;
    let most = size_of_val(pids.as_slice()) as u32;
    if unsafe { EnumProcesses(pids.as_mut_ptr(), most, &mut size) }.is_err() {
        return;
    }
    pids.truncate(size as usize / size_of::<u32>());
    for pid in pids {
        if path_of(pid).is_some_and(|p| p.as_os_str().eq_ignore_ascii_case(path.as_os_str())) {
            end_one(pid);
        }
    }
}

pub fn end_one(pid: u32) {
    if pid == std::process::id() {
        return;
    }
    if let Some(p) = Process::open(pid, PROCESS_TERMINATE | PROCESS_SYNCHRONIZE) {
        unsafe {
            let _ = TerminateProcess(p.0, 0);
            WaitForSingleObject(p.0, 5000);
        }
    }
}

/// "C:\Games\My Game.exe" is "win.my_game": lower case and safe in a server path.
pub fn app_id(path: &Path) -> String {
    let safe = |c: char| {
        if c.is_alphanumeric() || matches!(c, '-' | '.') {
            c
        } else {
            '_'
        }
    };
    let name: String = stem(path).chars().map(safe).take(LONGEST_NAME).collect();
    format!("win.{name}")
}

/// What a program has cost the PC so far.
pub struct Cost {
    pub cpu: std::time::Duration,
    /// Bytes of memory in use now, and those no other program shares.
    pub working: f64,
    pub private: f64,
}

pub fn cost(pid: u32) -> Option<Cost> {
    let process = Process::open(pid, PROCESS_QUERY_LIMITED_INFORMATION)?;
    let mut memory = PROCESS_MEMORY_COUNTERS_EX::default();
    let size = size_of::<PROCESS_MEMORY_COUNTERS_EX>() as u32;
    unsafe { GetProcessMemoryInfo(process.0, (&raw mut memory).cast::<PROCESS_MEMORY_COUNTERS>(), size) }.ok()?;
    let mut t = [FILETIME::default(); 4];
    let [made, gone, kernel, user] = &mut t;
    unsafe { GetProcessTimes(process.0, made, gone, kernel, user) }.ok()?;
    let ticks = |f: &FILETIME| (u64::from(f.dwHighDateTime) << 32) | u64::from(f.dwLowDateTime);
    Some(Cost {
        cpu: std::time::Duration::from_nanos((ticks(&t[2]) + ticks(&t[3])) * 100),
        working: memory.WorkingSetSize as f64,
        private: memory.PrivateUsage as f64,
    })
}

/// Lets games and everything else go first.
pub fn be_quiet() {
    let _ = unsafe { SetPriorityClass(GetCurrentProcess(), BELOW_NORMAL_PRIORITY_CLASS) };
}

/// Milliseconds the PC has been awake since it started. Sleep and the clock don't change it.
pub fn running_millis() -> u64 {
    let mut ticks = 0u64;
    let _ = unsafe { QueryUnbiasedInterruptTime(&mut ticks) };
    ticks / 10_000
}

/// Milliseconds since the PC started, sleep included.
pub fn ticks() -> i64 {
    let ticks = unsafe { GetTickCount64() };
    ticks as i64
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn a_renamed_game_is_not_a_part_of_windows() {
        let windows = Path::new("C:\\WINDOWS");
        assert!(essential(Path::new("C:\\Windows\\explorer.exe"), windows));
        assert!(!essential(Path::new("C:\\Games\\explorer.exe"), windows));
        assert!(!essential(Path::new("C:\\Windows2\\explorer.exe"), windows));
        assert!(!essential(Path::new("C:\\Windows\\System32\\mspaint.exe"), windows));
        assert!(!essential(Path::new("C:\\Windows\\Tasks\\explorer.exe"), windows));
        assert!(!essential(Path::new("C:\\Windows\\System32\\explorer.exe"), windows));
        assert!(essential(Path::new("C:\\Windows\\System32\\consent.exe"), windows));
    }

    #[test]
    fn what_a_child_puts_among_windows_files_is_not_of_windows() {
        let explorer = windows_folder().unwrap().join("explorer.exe");
        assert!(belongs_to_windows(&explorer) && of_windows(&explorer));
        // Its own file, as a child's would be.
        let mine = std::env::temp_dir().join(format!("okiddo-owner-{}.exe", std::process::id()));
        std::fs::write(&mine, "x").unwrap();
        let mark = file_mark(&mine).unwrap();
        assert!(!belongs_to_windows(&mine) && !mark.hidden && mark.created > 1_700_000_000_000);
        std::fs::remove_file(&mine).unwrap();
        assert!(file_mark(Path::new(r"\\nobody\x\game.exe")).is_none());
    }

    #[test]
    fn names_are_safe_in_a_path() {
        assert_eq!(app_id(Path::new("C:\\Games\\My Game.exe")), "win.my_game");
        assert_eq!(
            app_id(Path::new("C:\\a\\\u{644}\u{639}\u{628}\u{629}.exe")),
            "win.\u{644}\u{639}\u{628}\u{629}"
        );
    }
}
