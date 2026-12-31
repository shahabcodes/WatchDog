//! The way to the program that keeps the rules: lines of JSON over its named pipe.

use std::os::windows::io::IntoRawHandle;
use std::time::Duration;
use tokio::io::{AsyncBufReadExt, AsyncRead, AsyncWrite, AsyncWriteExt, BufReader};
use tokio::net::windows::named_pipe::{ClientOptions, NamedPipeClient};
use tokio::sync::mpsc;

const TRY_AGAIN: Duration = Duration::from_millis(500);
/// Reading and writing, and nothing else: all that a person at this PC is given when Windows itself runs it.
const JUST_TALK: u32 = 0x0012_019b;
const OVERLAPPED: u32 = 0x4000_0000;

fn open(name: &str) -> std::io::Result<NamedPipeClient> {
    use std::os::windows::fs::OpenOptionsExt;
    ClientOptions::new().open(name).or_else(|_| {
        let file = std::fs::OpenOptions::new()
            .access_mode(JUST_TALK)
            .custom_flags(OVERLAPPED)
            .open(name)?;
        // The handle was opened for overlapped use just above, and is handed over whole.
        unsafe { NamedPipeClient::from_raw_handle(file.into_raw_handle()) }
    })
}

async fn talk(pipe: impl AsyncRead + AsyncWrite, out: &mut mpsc::UnboundedReceiver<String>, heard: &impl Fn(String)) {
    let (read, mut write) = tokio::io::split(pipe);
    let mut lines = BufReader::new(read).lines();
    loop {
        tokio::select! {
            line = lines.next_line() => match line {
                Ok(Some(line)) => heard(line),
                _ => return,
            },
            Some(line) = out.recv() => {
                if write.write_all(format!("{line}\n").as_bytes()).await.is_err() {
                    return;
                }
            }
        }
    }
}

/// Stays joined on a thread of its own. [linked] hears when it is and isn't; what is sent
/// meanwhile is dropped, and the window says so by itself.
pub fn stay(
    name: String,
    heard: impl Fn(String) + Send + 'static,
    linked: impl Fn(bool) + Send + 'static,
) -> std::io::Result<mpsc::UnboundedSender<String>> {
    let (send, mut out) = mpsc::unbounded_channel();
    let runtime = tokio::runtime::Builder::new_current_thread().enable_all().build()?;
    std::thread::Builder::new().name("pipe".into()).spawn(move || {
        runtime.block_on(async {
            let mut told = true;
            loop {
                if let Ok(pipe) = open(&name) {
                    linked(true);
                    told = false;
                    talk(pipe, &mut out, &heard).await;
                }
                if !told {
                    linked(false);
                    told = true;
                }
                tokio::time::sleep(TRY_AGAIN).await;
                while out.try_recv().is_ok() {}
            }
        });
    })?;
    Ok(send)
}
