//! Okiddo Kids in the background. For now it only knows the local test server.
#![windows_subsystem = "windows"]

use okiddo_agent::desktop::Windows;
use okiddo_agent::start::sign_in;
use okiddo_link::Config;
use okiddo_windows::front::Watcher;
use okiddo_windows::program::be_quiet;
use std::path::PathBuf;
use std::time::Duration;
use tokio::sync::mpsc;

/// How long to wait before trying to sign in again.
const SIGN_IN_AGAIN: Duration = Duration::from_secs(15);

#[tokio::main(flavor = "current_thread")]
async fn main() {
    be_quiet();
    let Some(folder) = std::env::args_os().nth(1).map(PathBuf::from) else {
        return;
    };
    let child = loop {
        match sign_in(&Config::local(), &folder).await {
            Ok(child) => break child,
            Err(_) => tokio::time::sleep(SIGN_IN_AGAIN).await,
        }
    };
    let (changed, front) = mpsc::channel(4);
    // A full list already says "look again".
    let Some(_watcher) = Watcher::start(move || changed.try_send(()).unwrap_or(())) else {
        return;
    };
    let Ok((_jobs, agent)) = child.run(Windows::new(|_| {}), front) else {
        return;
    };
    agent.await;
}
