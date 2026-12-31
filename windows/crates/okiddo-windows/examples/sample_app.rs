//! A small window for the tests to open and close. With "stubborn" it ignores the X.
#![windows_subsystem = "windows"]
#![allow(clippy::unwrap_used)]

use windows::Win32::Foundation::{HWND, LPARAM, LRESULT, WPARAM};
use windows::Win32::UI::WindowsAndMessaging::{
    CreateWindowExW, DefWindowProcW, DispatchMessageW, GetMessageW, MSG, PostQuitMessage, RegisterClassW,
    SetForegroundWindow, WINDOW_EX_STYLE, WM_CLOSE, WM_DESTROY, WNDCLASSW, WS_OVERLAPPEDWINDOW, WS_VISIBLE,
};
use windows::core::w;

unsafe extern "system" fn on_message(window: HWND, message: u32, a: WPARAM, b: LPARAM) -> LRESULT {
    match message {
        WM_CLOSE if std::env::args().any(|a| a == "stubborn") => LRESULT(0),
        WM_DESTROY => {
            unsafe { PostQuitMessage(0) };
            LRESULT(0)
        }
        _ => unsafe { DefWindowProcW(window, message, a, b) },
    }
}

fn main() {
    let class = WNDCLASSW {
        lpfnWndProc: Some(on_message),
        lpszClassName: w!("OkiddoSample"),
        ..Default::default()
    };
    unsafe {
        RegisterClassW(&class);
        let style = WS_OVERLAPPEDWINDOW | WS_VISIBLE;
        let window = CreateWindowExW(
            WINDOW_EX_STYLE(0),
            w!("OkiddoSample"),
            w!("Okiddo test window"),
            style,
            200,
            200,
            360,
            200,
            None,
            None,
            None,
            None,
        )
        .unwrap();
        let _ = SetForegroundWindow(window);
        let mut message = MSG::default();
        while GetMessageW(&mut message, None, 0, 0).0 > 0 {
            DispatchMessageW(&message);
        }
    }
}
