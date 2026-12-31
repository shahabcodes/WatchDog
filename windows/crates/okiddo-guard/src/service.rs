//! The part that Windows starts by itself and starts again if it ever ends.

use crate::account::{Pc, Together};
use crate::keeper::keep;
use crate::{setup, update};
use std::ffi::c_void;
use std::sync::OnceLock;
use windows::Win32::Foundation::{ERROR_CALL_NOT_IMPLEMENTED, HANDLE, NO_ERROR};
use windows::Win32::System::Services::{
    RegisterServiceCtrlHandlerExW, SERVICE_ACCEPT_SESSIONCHANGE, SERVICE_ACCEPT_SHUTDOWN, SERVICE_ACCEPT_STOP,
    SERVICE_CONTROL_INTERROGATE, SERVICE_CONTROL_SESSIONCHANGE, SERVICE_CONTROL_SHUTDOWN, SERVICE_CONTROL_STOP,
    SERVICE_RUNNING, SERVICE_STATUS, SERVICE_STATUS_CURRENT_STATE, SERVICE_STOPPED, SERVICE_TABLE_ENTRYW,
    SERVICE_WIN32_OWN_PROCESS, SetServiceStatus, StartServiceCtrlDispatcherW,
};
use windows::Win32::System::Threading::{CreateEventW, SetEvent};
use windows::core::{PCWSTR, PWSTR, w};

pub const NAME: PCWSTR = w!("OkiddoKids");

/// Set from Windows' own thread: stop, and someone signed in or out.
static EVENTS: OnceLock<[isize; 2]> = OnceLock::new();

fn set(which: usize) {
    if let Some(all) = EVENTS.get() {
        let _ = unsafe { SetEvent(HANDLE(all[which] as *mut c_void)) };
    }
}

unsafe extern "system" fn told(what: u32, _: u32, _: *mut c_void, _: *mut c_void) -> u32 {
    match what {
        SERVICE_CONTROL_STOP | SERVICE_CONTROL_SHUTDOWN => set(0),
        SERVICE_CONTROL_SESSIONCHANGE => set(1),
        SERVICE_CONTROL_INTERROGATE => {}
        _ => return ERROR_CALL_NOT_IMPLEMENTED.0,
    }
    NO_ERROR.0
}

unsafe extern "system" fn begin(_: u32, _: *mut PWSTR) {
    let Ok(handle) = (unsafe { RegisterServiceCtrlHandlerExW(NAME, Some(told), None) }) else {
        return;
    };
    let say = |state: SERVICE_STATUS_CURRENT_STATE, code: u32| {
        let status = SERVICE_STATUS {
            dwServiceType: SERVICE_WIN32_OWN_PROCESS,
            dwCurrentState: state,
            dwControlsAccepted: SERVICE_ACCEPT_STOP | SERVICE_ACCEPT_SHUTDOWN | SERVICE_ACCEPT_SESSIONCHANGE,
            dwWin32ExitCode: code,
            ..Default::default()
        };
        let _ = unsafe { SetServiceStatus(handle, &status) };
    };
    let event = || unsafe { CreateEventW(None, false, false, None) };
    let (Ok(stop), Ok(wake)) = (event(), event()) else {
        return say(SERVICE_STOPPED, 1);
    };
    let _ = EVENTS.set([stop.0 as isize, wake.0 as isize]);
    say(SERVICE_RUNNING, 0);
    let done = run(stop, wake);
    say(SERVICE_STOPPED, u32::from(done.is_err()));
}

fn run(stop: HANDLE, wake: HANDLE) -> std::io::Result<()> {
    let exe = std::env::current_exe()?;
    let mut pc = Pc {
        account: setup::kept("Account").ok_or_else(|| std::io::Error::other("not set up"))?,
        folder: exe.parent().unwrap_or(&exe).into(),
        together: Together::new()?,
        updates: update::When::new(),
    };
    keep(&mut pc, stop, wake);
    Ok(())
}

/// Hands this program to Windows. An error means that it wasn't Windows that started it.
pub fn serve() -> windows::core::Result<()> {
    let table = [
        SERVICE_TABLE_ENTRYW {
            lpServiceName: PWSTR(NAME.0.cast_mut()),
            lpServiceProc: Some(begin),
        },
        SERVICE_TABLE_ENTRYW::default(),
    ];
    unsafe { StartServiceCtrlDispatcherW(table.as_ptr()) }
}
