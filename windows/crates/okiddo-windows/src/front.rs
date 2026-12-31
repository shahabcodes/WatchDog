//! Which program is in front. Windows says when that changes, so nothing runs in between.

use crate::program::Program;
use std::cell::RefCell;
use std::sync::mpsc::{Receiver, Sender, channel};
use std::thread::JoinHandle;
use windows::Win32::Foundation::{HWND, LPARAM, WPARAM};
use windows::Win32::System::Threading::GetCurrentThreadId;
use windows::Win32::UI::Accessibility::{HWINEVENTHOOK, SetWinEventHook, UnhookWinEvent};
use windows::Win32::UI::WindowsAndMessaging::{
    DispatchMessageW, EVENT_SYSTEM_FOREGROUND, EVENT_SYSTEM_MINIMIZEEND, FindWindowExW, GetForegroundWindow,
    GetMessageW, GetWindowThreadProcessId, MSG, PostThreadMessageW, WINEVENT_OUTOFCONTEXT, WM_QUIT,
};
use windows::core::w;

thread_local! {
    static CHANGED: RefCell<Option<Sender<()>>> = const { RefCell::new(None) };
}

/// The program in front now, or None: a locked screen, or nothing open.
pub fn now() -> Option<Program> {
    let window = unsafe { GetForegroundWindow() };
    if window.is_invalid() {
        return None;
    }
    let program = Program::of(window, owner(window))?;
    if program.app() == "win.applicationframehost" {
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
    pub changed: Receiver<()>,
    thread_id: u32,
    thread: Option<JoinHandle<()>>,
}

unsafe extern "system" fn on_change(_: HWINEVENTHOOK, _: u32, _: HWND, _: i32, _: i32, _: u32, _: u32) {
    CHANGED.with_borrow(|out| {
        if let Some(out) = out {
            let _ = out.send(());
        }
    });
}

impl Watcher {
    pub fn start() -> Option<Self> {
        let (out, changed) = channel();
        let (started, ready) = channel();
        let thread = std::thread::Builder::new()
            .name("front".into())
            .spawn(move || {
                CHANGED.set(Some(out));
                let hook = |event| unsafe {
                    SetWinEventHook(event, event, None, Some(on_change), 0, 0, WINEVENT_OUTOFCONTEXT)
                };
                let hooks = [hook(EVENT_SYSTEM_FOREGROUND), hook(EVENT_SYSTEM_MINIMIZEEND)];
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
            changed,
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
