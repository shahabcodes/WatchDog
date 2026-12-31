//! Which program is in front. Windows says when that changes, so nothing runs in between.

use crate::program::{Program, is_frame};
use std::cell::RefCell;
use std::sync::mpsc::channel;
use std::thread::JoinHandle;
use windows::Win32::Foundation::{HANDLE, HWND, LPARAM, WPARAM};
use windows::Win32::System::StationsAndDesktops::{
    CloseDesktop, DESKTOP_CONTROL_FLAGS, DESKTOP_READOBJECTS, DESKTOP_SWITCHDESKTOP, GetUserObjectInformationW, HDESK,
    OpenDesktopW, OpenInputDesktop, SwitchDesktop, UOI_NAME,
};
use windows::Win32::System::Threading::GetCurrentThreadId;
use windows::Win32::UI::Accessibility::{HWINEVENTHOOK, SetWinEventHook, UnhookWinEvent};
use windows::Win32::UI::WindowsAndMessaging::{
    DispatchMessageW, EVENT_SYSTEM_DESKTOPSWITCH, EVENT_SYSTEM_FOREGROUND, EVENT_SYSTEM_MINIMIZEEND, FindWindowExW,
    GetForegroundWindow, GetMessageW, GetWindowThreadProcessId, MSG, PostThreadMessageW, SPI_GETSCREENSAVERRUNNING,
    SYSTEM_PARAMETERS_INFO_UPDATE_FLAGS, SystemParametersInfoW, WINEVENT_OUTOFCONTEXT, WM_QUIT,
};
use windows::core::w;

thread_local! {
    static CHANGED: RefCell<Option<Box<dyn Fn()>>> = const { RefCell::new(None) };
}

/// The program in front now, or None: a locked screen, or nothing open.
pub fn now() -> Option<Program> {
    let window = unsafe { GetForegroundWindow() };
    if window.is_invalid() {
        return None;
    }
    let program = Program::of(window, owner(window))?;
    if is_frame(&program.path) {
        inside_frame(window)
    } else {
        Some(program)
    }
}

fn owner(window: HWND) -> u32 {
    let mut pid = 0;
    unsafe { GetWindowThreadProcessId(window, Some(&mut pid)) };
    pid
}

fn name_of(desktop: HDESK) -> Option<String> {
    let mut name = [0u16; 256];
    let (into, size) = (name.as_mut_ptr().cast(), size_of_val(&name) as u32);
    unsafe { GetUserObjectInformationW(HANDLE(desktop.0), UOI_NAME, Some(into), size, None) }.ok()?;
    let len = name.iter().position(|c| *c == 0)?;
    Some(String::from_utf16_lossy(&name[..len]))
}

fn saver_runs() -> bool {
    let mut on = windows::core::BOOL::default();
    let (into, none) = (Some((&raw mut on).cast()), SYSTEM_PARAMETERS_INFO_UPDATE_FLAGS(0));
    unsafe { SystemParametersInfoW(SPI_GETSCREENSAVERRUNNING, 0, into, none) }.is_ok() && on.as_bool()
}

/// Windows can show a second, separate desktop where nothing here is noticed. If a program made
/// one, this goes back to the usual one. True when it had to.
pub fn back_to_the_desktop() -> bool {
    unsafe {
        // Not allowed to open it: that is Windows' own, for signing in and for passwords.
        let Ok(shown) = OpenInputDesktop(DESKTOP_CONTROL_FLAGS(0), false, DESKTOP_READOBJECTS) else {
            return false;
        };
        let name = name_of(shown);
        let _ = CloseDesktop(shown);
        let fine = match name.as_deref() {
            Some(n) if n.eq_ignore_ascii_case("Screen-saver") => saver_runs(),
            Some(n) => ["Default", "Winlogon", "Disconnect"]
                .iter()
                .any(|ok| n.eq_ignore_ascii_case(ok)),
            None => true,
        };
        if fine {
            return false;
        }
        let Ok(usual) = OpenDesktopW(w!("Default"), DESKTOP_CONTROL_FLAGS(0), false, DESKTOP_SWITCHDESKTOP.0) else {
            return false;
        };
        let back = SwitchDesktop(usual).is_ok();
        let _ = CloseDesktop(usual);
        back
    }
}

/// Some Store apps sit in a frame that Windows owns; the app is the window inside it.
fn inside_frame(frame: HWND) -> Option<Program> {
    let core = unsafe { FindWindowExW(Some(frame), None, w!("Windows.UI.Core.CoreWindow"), None) }.ok()?;
    let app = Program::of(core, owner(core))?;
    Some(Program {
        window: frame.0 as isize,
        ..app
    })
}

/// Tells when the program in front may have changed, until it is dropped.
pub struct Watcher {
    thread_id: u32,
    thread: Option<JoinHandle<()>>,
}

unsafe extern "system" fn on_change(_: HWINEVENTHOOK, _: u32, _: HWND, _: i32, _: i32, _: u32, _: u32) {
    CHANGED.with_borrow(|out| {
        if let Some(out) = out {
            out();
        }
    });
}

impl Watcher {
    /// [changed] must be quick: it runs between Windows' own messages.
    pub fn start(changed: impl Fn() + Send + 'static) -> Option<Self> {
        let (started, ready) = channel();
        let thread = std::thread::Builder::new()
            .name("front".into())
            .spawn(move || {
                CHANGED.set(Some(Box::new(changed)));
                let hook = |event| unsafe {
                    SetWinEventHook(event, event, None, Some(on_change), 0, 0, WINEVENT_OUTOFCONTEXT)
                };
                let hooks = [
                    hook(EVENT_SYSTEM_FOREGROUND),
                    hook(EVENT_SYSTEM_MINIMIZEEND),
                    hook(EVENT_SYSTEM_DESKTOPSWITCH),
                ];
                let id = hooks
                    .iter()
                    .all(|h| !h.is_invalid())
                    .then(|| unsafe { GetCurrentThreadId() });
                let _ = started.send(id);
                let mut message = MSG::default();
                while id.is_some() && unsafe { GetMessageW(&mut message, None, 0, 0) }.0 > 0 {
                    unsafe { DispatchMessageW(&message) };
                }
                for h in hooks {
                    let _ = unsafe { UnhookWinEvent(h) };
                }
            })
            .ok()?;
        let thread_id = ready.recv().ok()??;
        Some(Self {
            thread_id,
            thread: Some(thread),
        })
    }
}

impl Drop for Watcher {
    fn drop(&mut self) {
        let _ = unsafe { PostThreadMessageW(self.thread_id, WM_QUIT, WPARAM(0), LPARAM(0)) };
        if let Some(thread) = self.thread.take() {
            let _ = thread.join();
        }
    }
}
