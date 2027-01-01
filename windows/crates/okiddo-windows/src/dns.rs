//! Listening to the names programs look up, so a site is seen even in a private
//! window that writes nothing to the browser's history.
//!
//! This is a real-time trace of the Windows DNS-Client provider: every time any
//! program resolves a name, Windows already raises an event, and this reads those
//! events. It sends nothing and touches no connection, so it costs the network
//! nothing; it only listens to what Windows does anyway. Starting the trace needs
//! to run as Windows itself, which the agent does.
//!
//! Each event carries the looked-up name and the id of the program that asked, so
//! a look-up can be tied back to the browser it came from. Names resolved over
//! DNS-over-HTTPS do not reach the OS resolver and so are not seen here.

use std::io;
use std::path::Path;
use windows::Win32::System::Diagnostics::Etw::{
    CONTROLTRACE_HANDLE, CloseTrace, ControlTraceW, EVENT_CONTROL_CODE_ENABLE_PROVIDER, EVENT_RECORD,
    EVENT_TRACE_CONTROL_STOP, EVENT_TRACE_LOGFILEW, EVENT_TRACE_PROPERTIES, EVENT_TRACE_REAL_TIME_MODE, EnableTraceEx2,
    OpenTraceW, PROCESS_TRACE_MODE_EVENT_RECORD, PROCESS_TRACE_MODE_REAL_TIME, PROPERTY_DATA_DESCRIPTOR, ProcessTrace,
    StartTraceW, TdhGetProperty, TdhGetPropertySize, WNODE_FLAG_TRACED_GUID,
};
use windows::core::{GUID, PCWSTR, PWSTR, w};

/// A name a program looked up, and the program that asked for it.
#[derive(Debug, Clone)]
pub struct Visit {
    pub host: String,
    pub pid: u32,
}

// Microsoft-Windows-DNS-Client.
const PROVIDER: GUID = GUID::from_u128(0x1c95126e_7eea_49a9_a3fe_a378b03ddb4d);
// "DNS query completed" — carries the looked-up name and the result.
const QUERY_DONE: u16 = 3008;
const SESSION: PCWSTR = w!("Okiddo-DNS");
const VERBOSE: u8 = 5;

// Enough room for EVENT_TRACE_PROPERTIES and the session name after it.
#[repr(C)]
struct Props {
    base: EVENT_TRACE_PROPERTIES,
    name: [u16; 32],
}

fn props() -> Props {
    let mut p: Props = unsafe { std::mem::zeroed() };
    p.base.Wnode.BufferSize = size_of::<Props>() as u32;
    p.base.Wnode.Flags = WNODE_FLAG_TRACED_GUID;
    p.base.Wnode.ClientContext = 1; // QPC timestamps
    p.base.LogFileMode = EVENT_TRACE_REAL_TIME_MODE;
    p.base.LoggerNameOffset = std::mem::offset_of!(Props, name) as u32;
    p
}

/// A running trace. Listening happens in [run] (which blocks); [stop] ends it from
/// another thread. Dropping it stops the session so nothing is left behind.
pub struct Trace {
    control: u64,
}

// The handles are plain numbers; using them to stop the trace from another thread is fine.
unsafe impl Send for Trace {}
unsafe impl Sync for Trace {}

impl Trace {
    /// Starts the session and turns the DNS-Client provider on for it.
    pub fn start() -> io::Result<Trace> {
        // A session of this name may be left over from a crash; clear it first.
        let mut old = props();
        let _ = unsafe {
            ControlTraceW(
                CONTROLTRACE_HANDLE::default(),
                SESSION,
                &mut old.base,
                EVENT_TRACE_CONTROL_STOP,
            )
        };
        let mut p = props();
        let mut control = CONTROLTRACE_HANDLE::default();
        let made = unsafe { StartTraceW(&mut control, SESSION, &mut p.base) };
        if made.0 != 0 {
            return Err(io::Error::from_raw_os_error(made.0 as i32));
        }
        let on = unsafe {
            EnableTraceEx2(
                control,
                &PROVIDER,
                EVENT_CONTROL_CODE_ENABLE_PROVIDER.0,
                VERBOSE,
                0,
                0,
                0,
                None,
            )
        };
        if on.0 != 0 {
            let mut p = props();
            let _ = unsafe { ControlTraceW(control, SESSION, &mut p.base, EVENT_TRACE_CONTROL_STOP) };
            return Err(io::Error::from_raw_os_error(on.0 as i32));
        }
        Ok(Trace { control: control.Value })
    }

    /// Reads events until [stop] is called, handing each look-up to [on]. Blocks.
    pub fn run(&self, on: &mut dyn FnMut(Visit)) {
        let mut sink = Sink { on };
        let mut log = EVENT_TRACE_LOGFILEW {
            LoggerName: PWSTR(SESSION.0.cast_mut()),
            Context: (&raw mut sink).cast(),
            ..Default::default()
        };
        log.Anonymous1.ProcessTraceMode = PROCESS_TRACE_MODE_REAL_TIME | PROCESS_TRACE_MODE_EVENT_RECORD;
        log.Anonymous2.EventRecordCallback = Some(on_event);
        let handle = unsafe { OpenTraceW(&mut log) };
        if handle.Value == u64::MAX {
            return;
        }
        let _ = unsafe { ProcessTrace(&[handle], None, None) };
        let _ = unsafe { CloseTrace(handle) };
    }

    /// Ends the session, so a blocked [run] returns.
    pub fn stop(&self) {
        let mut p = props();
        let handle = CONTROLTRACE_HANDLE { Value: self.control };
        let _ = unsafe { ControlTraceW(handle, SESSION, &mut p.base, EVENT_TRACE_CONTROL_STOP) };
    }
}

impl Drop for Trace {
    fn drop(&mut self) {
        self.stop();
    }
}

struct Sink<'a> {
    on: &'a mut dyn FnMut(Visit),
}

unsafe extern "system" fn on_event(record: *mut EVENT_RECORD) {
    let event = unsafe { &*record };
    if event.EventHeader.EventDescriptor.Id != QUERY_DONE {
        return;
    }
    let Some(host) = (unsafe { query_name(record) }) else {
        return;
    };
    let sink = unsafe { &mut *(event.UserContext.cast::<Sink>()) };
    (sink.on)(Visit {
        host,
        pid: event.EventHeader.ProcessId,
    });
}

/// Reads the "QueryName" field of a DNS event, by asking Windows' trace helpers to
/// find it in the provider's own schema, so the exact byte layout never matters.
unsafe fn query_name(record: *mut EVENT_RECORD) -> Option<String> {
    let name: Vec<u16> = "QueryName\0".encode_utf16().collect();
    let want = PROPERTY_DATA_DESCRIPTOR {
        PropertyName: name.as_ptr() as u64,
        ArrayIndex: 0,
        Reserved: 0,
    };
    let mut size = 0u32;
    if unsafe { TdhGetPropertySize(record, None, &[want], &mut size) } != 0 || size == 0 {
        return None;
    }
    let mut buf = vec![0u8; size as usize];
    if unsafe { TdhGetProperty(record, None, &[want], &mut buf) } != 0 {
        return None;
    }
    let wide = unsafe { std::slice::from_raw_parts(buf.as_ptr().cast::<u16>(), buf.len() / 2) };
    let end = wide.iter().position(|c| *c == 0).unwrap_or(wide.len());
    let host = String::from_utf16_lossy(&wide[..end]);
    (!host.trim().is_empty()).then_some(host)
}

/// The friendly name of the browser a look-up came from, or None when the program
/// is not a browser Okiddo follows.
pub fn browser_of(pid: u32) -> Option<&'static str> {
    browser_named(&crate::program::path_of(pid)?)
}

fn browser_named(path: &Path) -> Option<&'static str> {
    let file = path.file_name()?.to_string_lossy().to_ascii_lowercase();
    Some(match file.as_str() {
        "chrome.exe" => "Chrome",
        "msedge.exe" => "Edge",
        "firefox.exe" => "Firefox",
        "brave.exe" => "Brave",
        "opera.exe" | "opera_gx.exe" => "Opera",
        "vivaldi.exe" => "Vivaldi",
        "iexplore.exe" => "Internet Explorer",
        // Yandex and some Chromium builds call the process browser.exe.
        "browser.exe" => "Yandex",
        _ => return None,
    })
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::path::PathBuf;

    #[test]
    fn browsers_are_recognised_by_their_program_name() {
        assert_eq!(
            browser_named(&PathBuf::from(r"C:\Program Files\Google\Chrome\Application\chrome.exe")),
            Some("Chrome")
        );
        assert_eq!(
            browser_named(&PathBuf::from(r"C:\Program Files\Mozilla Firefox\firefox.exe")),
            Some("Firefox")
        );
        assert_eq!(browser_named(&PathBuf::from(r"D:\games\league\LeagueClient.exe")), None);
        assert_eq!(browser_named(&PathBuf::from("msedge.exe")), Some("Edge"));
    }
}
