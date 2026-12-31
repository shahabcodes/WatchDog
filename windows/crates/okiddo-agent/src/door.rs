//! The way between this program and the child's window: lines of JSON over a named pipe that only
//! this PC can reach.

use crate::desk::Desk;
use okiddo_link::LinkError;
use okiddo_windows::program::end_one;
use serde_json::{Value, json};
use std::ffi::c_void;
use std::os::windows::io::AsRawHandle;
use std::sync::Arc;
use std::time::Duration;
use tokio::io::{AsyncBufReadExt, AsyncReadExt, AsyncWriteExt, BufReader};
use tokio::net::windows::named_pipe::{NamedPipeServer, ServerOptions};
use tokio::sync::{Semaphore, broadcast, mpsc, watch};
use windows::Win32::Foundation::{HANDLE, HLOCAL, LocalFree};
use windows::Win32::Security::Authorization::{ConvertStringSecurityDescriptorToSecurityDescriptorW, SDDL_REVISION_1};
use windows::Win32::Security::{PSECURITY_DESCRIPTOR, SECURITY_ATTRIBUTES};
use windows::Win32::System::Pipes::GetNamedPipeServerProcessId;
use windows::core::HSTRING;

/// Windows itself and its administrators fully; people at this PC may only read and write.
/// Not creating a pipe of the same name, so nobody can stand in for this program.
const WHO: &str = "D:P(A;;GA;;;SY)(A;;GA;;;BA)(A;;GA;;;OW)(A;;0x0012019b;;;IU)";
const LONGEST_LINE: u64 = 16 * 1024;
/// The child's window needs one. Any program of the child's can ask, so there is an end to it.
const MOST_WINDOWS: usize = 16;
const MOST_AT_ONCE: usize = 4;
const TRY_AGAIN: Duration = Duration::from_secs(5);

/// What the window is shown.
pub struct Shown {
    pub state: watch::Receiver<Value>,
    pub icons: watch::Receiver<Value>,
    pub news: broadcast::Sender<Value>,
}

fn pipe(name: &str, first: bool) -> std::io::Result<NamedPipeServer> {
    let mut who = PSECURITY_DESCRIPTOR::default();
    unsafe {
        ConvertStringSecurityDescriptorToSecurityDescriptorW(&HSTRING::from(WHO), SDDL_REVISION_1, &mut who, None)?;
        let mut rights = SECURITY_ATTRIBUTES {
            nLength: size_of::<SECURITY_ATTRIBUTES>() as u32,
            lpSecurityDescriptor: who.0,
            bInheritHandle: false.into(),
        };
        let made = ServerOptions::new()
            .first_pipe_instance(first)
            .reject_remote_clients(true)
            .create_with_security_attributes_raw(name, (&raw mut rights).cast::<c_void>());
        LocalFree(Some(HLOCAL(who.0)));
        made
    }
}

/// Another program took the name before this one could: it is ended, and the name is free again.
fn end_impostor(name: &str) {
    let Ok(there) = std::fs::OpenOptions::new().read(true).write(true).open(name) else {
        return;
    };
    let mut pid = 0;
    let handle = HANDLE(there.as_raw_handle());
    if unsafe { GetNamedPipeServerProcessId(handle, &mut pid) }.is_ok() {
        end_one(pid);
    }
}

/// Lets windows in for as long as the program runs. [asked] hears that a window wants to be shown.
pub async fn keep_open(name: String, shown: Shown, desk: Arc<Desk>) {
    let places = Arc::new(Semaphore::new(MOST_WINDOWS));
    let mut first = true;
    loop {
        let Ok(place) = places.clone().acquire_owned().await else {
            return;
        };
        let Ok(server) = pipe(&name, first) else {
            if first {
                end_impostor(&name);
            }
            tokio::time::sleep(TRY_AGAIN).await;
            continue;
        };
        first = false;
        if server.connect().await.is_err() {
            continue;
        }
        let (state, icons, news) = (shown.state.clone(), shown.icons.clone(), shown.news.subscribe());
        let serving = serve(server, state, icons, news, desk.clone());
        tokio::spawn(async move {
            serving.await;
            drop(place);
        });
    }
}

async fn serve(
    pipe: NamedPipeServer,
    mut state: watch::Receiver<Value>,
    mut icons: watch::Receiver<Value>,
    mut news: broadcast::Receiver<Value>,
    desk: Arc<Desk>,
) {
    let (read, mut write) = tokio::io::split(pipe);
    let (answer, mut answers) = mpsc::channel::<Value>(8);
    let reading = tokio::spawn(async move {
        let mut read = BufReader::new(read);
        let turns = Arc::new(Semaphore::new(MOST_AT_ONCE));
        loop {
            let mut line = String::new();
            // An endless line would fill the memory.
            match (&mut read).take(LONGEST_LINE).read_line(&mut line).await {
                Ok(n) if n > 0 && line.ends_with('\n') => {}
                _ => return,
            }
            let Ok(v) = serde_json::from_str::<Value>(&line) else {
                return;
            };
            // Reads on only when there is room: answers nobody takes hold up only who asked.
            let Ok(turn) = turns.clone().acquire_owned().await else {
                return;
            };
            let (desk, answer) = (desk.clone(), answer.clone());
            tokio::spawn(async move {
                let result = desk.act(&v).await;
                let _ = answer.send(reply(&v["n"], result)).await;
                drop(turn);
            });
        }
    });
    state.mark_changed();
    icons.mark_changed();
    loop {
        let line = tokio::select! {
            Ok(()) = icons.changed() => json!({"icons": *icons.borrow_and_update()}),
            Ok(()) = state.changed() => json!({"state": *state.borrow_and_update()}),
            Ok(n) = news.recv() => json!({"news": n}),
            answer = answers.recv() => match answer { Some(a) => a, None => break },
        };
        if write.write_all(format!("{line}\n").as_bytes()).await.is_err() {
            break;
        }
    }
    reading.abort();
}

fn reply(n: &Value, result: Result<Value, LinkError>) -> Value {
    match result {
        Ok(v) => json!({"reply": n, "ok": true, "value": v}),
        Err(LinkError::Said { reason, .. }) => json!({"reply": n, "ok": false, "why": reason}),
        Err(LinkError::Offline(_)) => json!({"reply": n, "ok": false, "why": "offline"}),
        Err(_) => json!({"reply": n, "ok": false, "why": "failed"}),
    }
}
