//! A running program: what it is called and how it is closed.

use std::os::windows::io::AsRawHandle;
use std::path::{Path, PathBuf};
use windows::Win32::Foundation::{CloseHandle, FILETIME, HANDLE, HWND, LPARAM, WPARAM};
use windows::Win32::Storage::FileSystem::{
    BY_HANDLE_FILE_INFORMATION, GetFileInformationByHandle, GetFileVersionInfoSizeW, GetFileVersionInfoW,
    VerQueryValueW,
};
use windows::Win32::System::ProcessStatus::{
    GetProcessMemoryInfo, PROCESS_MEMORY_COUNTERS, PROCESS_MEMORY_COUNTERS_EX,
};
use windows::Win32::System::SystemInformation::{GetSystemWindowsDirectoryW, GetTickCount64};
use windows::Win32::System::Threading::{
    BELOW_NORMAL_PRIORITY_CLASS, GetCurrentProcess, GetProcessTimes, OpenProcess, PROCESS_ACCESS_RIGHTS,
    PROCESS_NAME_WIN32, PROCESS_QUERY_LIMITED_INFORMATION, PROCESS_TERMINATE, QueryFullProcessImageNameW,
    SetPriorityClass, TerminateProcess,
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

    /// A part of Windows itself, by where it is. Only an administrator can put a file there, so
    /// a game renamed to "explorer.exe" is still a game.
    pub fn essential(&self) -> bool {
        windows_folder().is_some_and(|w| essential(&self.path, &w))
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
}

pub fn file_mark(path: &Path) -> Option<FileMark> {
    let file = std::fs::File::open(path).ok()?;
    let mut info = BY_HANDLE_FILE_INFORMATION::default();
    unsafe { GetFileInformationByHandle(HANDLE(file.as_raw_handle()), &mut info) }.ok()?;
    let created = file
        .metadata()
        .ok()?
        .created()
        .ok()?
        .duration_since(std::time::UNIX_EPOCH)
        .ok()?;
    let id = format!(
        "{:x}-{:x}-{:x}",
        info.dwVolumeSerialNumber, info.nFileIndexHigh, info.nFileIndexLow
    );
    let size = file.metadata().ok()?.len();
    Some(FileMark {
        id,
        size,
        created: created.as_millis() as i64,
    })
}

/// Came with Windows.
pub fn of_windows(path: &Path) -> bool {
    windows_folder().is_some_and(|w| inside(path, &w))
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

/// Windows' own parts that must keep working while everything else is closed.
const ESSENTIAL: [&str; 16] = [
    "explorer",
    "lockapp",
    "logonui",
    "startmenuexperiencehost",
    "searchhost",
    "shellexperiencehost",
    "shellhost",
    "textinputhost",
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

fn stem(path: &Path) -> String {
    path.file_stem().unwrap_or_default().to_string_lossy().to_lowercase()
}

fn essential(path: &Path, windows: &Path) -> bool {
    inside(path, windows) && ESSENTIAL.contains(&stem(path).as_str())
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
