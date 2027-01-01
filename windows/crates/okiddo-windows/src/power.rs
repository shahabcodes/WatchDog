//! When the PC is switched off, put to sleep or signed out of, and when the child last used it.

use std::cell::RefCell;
use std::sync::mpsc::channel;
use std::time::Duration;
use windows::Win32::Foundation::{HWND, LPARAM, LRESULT, WPARAM};
use windows::Win32::System::SystemInformation::GetTickCount;
use windows::Win32::UI::Input::KeyboardAndMouse::{GetLastInputInfo, LASTINPUTINFO};
use windows::Win32::UI::Shell::{
    QUNS_BUSY, QUNS_PRESENTATION_MODE, QUNS_RUNNING_D3D_FULL_SCREEN, SHQueryUserNotificationState,
};
use windows::Win32::UI::WindowsAndMessaging::{
    CreateWindowExW, DefWindowProcW, DispatchMessageW, GetMessageW, MSG, PBT_APMRESUMEAUTOMATIC, PBT_APMSUSPEND,
    RegisterClassW, WINDOW_EX_STYLE, WM_ENDSESSION, WM_POWERBROADCAST, WNDCLASSW, WS_POPUP,
};
use windows::core::w;

/// Windows gives a program a few seconds when it shuts down, and two before it sleeps.
pub const BEFORE_OFF: Duration = Duration::from_secs(3);
pub const BEFORE_SLEEP: Duration = Duration::from_millis(1500);

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum Power {
    /// Everything ends once this is answered: there is so long for it.
    Off(Duration),
    Back,
}

type Told = Box<dyn Fn(Power)>;

thread_local! {
    static TOLD: RefCell<Option<Told>> = const { RefCell::new(None) };
}

fn tell(what: Power) {
    TOLD.with_borrow(|told| {
        if let Some(told) = told {
            told(what);
        }
    });
}

unsafe extern "system" fn on_message(window: HWND, what: u32, w: WPARAM, l: LPARAM) -> LRESULT {
    match what {
        WM_ENDSESSION if w.0 != 0 => tell(Power::Off(BEFORE_OFF)),
        WM_POWERBROADCAST if w.0 == PBT_APMSUSPEND as usize => tell(Power::Off(BEFORE_SLEEP)),
        WM_POWERBROADCAST if w.0 == PBT_APMRESUMEAUTOMATIC as usize => tell(Power::Back),
        _ => return unsafe { DefWindowProcW(window, what, w, l) },
    }
    LRESULT(1)
}

/// Listens for as long as this program runs. Windows waits while [told] runs, so it must come back
/// in the time it is given. False when Windows wouldn't have it. Gives the window that listens.
pub fn listen(told: impl Fn(Power) + Send + 'static) -> Option<isize> {
    let (started, ready) = channel();
    std::thread::Builder::new()
        .name("power".into())
        .spawn(move || {
            TOLD.set(Some(Box::new(told)));
            let class = WNDCLASSW {
                lpfnWndProc: Some(on_message),
                lpszClassName: w!("OkiddoPower"),
                ..Default::default()
            };
            // Never shown. Not a "message only" window: those aren't told about either.
            let window = unsafe {
                RegisterClassW(&class);
                let (style, look) = (WINDOW_EX_STYLE(0), WS_POPUP);
                CreateWindowExW(
                    style,
                    class.lpszClassName,
                    w!(""),
                    look,
                    0,
                    0,
                    0,
                    0,
                    None,
                    None,
                    None,
                    None,
                )
            };
            let _ = started.send(window.as_ref().ok().map(|w| w.0 as isize));
            let mut message = MSG::default();
            while window.is_ok() && unsafe { GetMessageW(&mut message, None, 0, 0) }.0 > 0 {
                unsafe { DispatchMessageW(&message) };
            }
        })
        .ok()?;
    ready.recv().ok()?
}

/// A game, a film or a presentation fills the screen.
pub fn screen_is_filled() -> bool {
    let full = [QUNS_BUSY, QUNS_RUNNING_D3D_FULL_SCREEN, QUNS_PRESENTATION_MODE];
    unsafe { SHQueryUserNotificationState() }.is_ok_and(|now| full.contains(&now))
}

/// How long ago a key, the mouse or the screen was last touched.
pub fn untouched() -> Option<Duration> {
    let mut last = LASTINPUTINFO {
        cbSize: size_of::<LASTINPUTINFO>() as u32,
        ..Default::default()
    };
    // Windows counts both in milliseconds that start again after 49 days.
    unsafe { GetLastInputInfo(&mut last) }
        .as_bool()
        .then(|| Duration::from_millis(u64::from(unsafe { GetTickCount() }.wrapping_sub(last.dwTime))))
}
