//! The child's window of Okiddo Kids: a tray icon that is always there, notices, and the pages,
//! which are only loaded while they are looked at.
#![windows_subsystem = "windows"]

mod look;
mod notice;
mod pages;
mod pipe;
mod shell;

use shell::{Event, Shell};
use std::path::PathBuf;
use tao::event_loop::{ControlFlow, EventLoopBuilder};
use windows::Win32::Foundation::{ERROR_ALREADY_EXISTS, GetLastError};
use windows::Win32::System::Threading::{CreateEventW, INFINITE, SetEvent, WaitForSingleObject};
use windows::core::w;

const PIPE: &str = r"\\.\pipe\OkiddoKids";

fn main() {
    let words: Vec<String> = std::env::args().skip(1).collect();
    let quietly = words.iter().any(|w| w == "--quiet");
    let pipe = words.iter().find(|w| w.starts_with(r"\\")).map_or(PIPE, String::as_str);

    // One window for each person: a second start only shows the first.
    let Ok(shown) = (unsafe { CreateEventW(None, false, false, w!(r"Local\OkiddoKidsShow")) }) else {
        return;
    };
    if unsafe { GetLastError() } == ERROR_ALREADY_EXISTS {
        if !quietly {
            let _ = unsafe { SetEvent(shown) };
        }
        return;
    }

    let events = EventLoopBuilder::<Event>::with_user_event().build();
    let proxy = events.create_proxy();
    let shown = shown.0 as isize;
    std::thread::spawn(move || {
        let shown = windows::Win32::Foundation::HANDLE(shown as *mut _);
        while unsafe { WaitForSingleObject(shown, INFINITE) }.0 == 0 {
            let _ = proxy.send_event(Event::Open);
        }
    });

    let home = std::env::var_os("LOCALAPPDATA").map_or_else(std::env::temp_dir, PathBuf::from);
    let folder = home.join("Okiddo Kids");
    if std::fs::create_dir_all(&folder).is_err() {
        return;
    }
    let Some(mut shell) = Shell::new(&folder, pipe, events.create_proxy()) else {
        return;
    };
    if !quietly {
        let _ = events.create_proxy().send_event(Event::Open);
    }
    events.run(move |event, target, flow| {
        *flow = ControlFlow::Wait;
        shell.on(event, target);
    });
}
