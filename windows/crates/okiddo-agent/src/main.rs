//! Okiddo Kids in the background. It knows the local test server unless it was built for another.
#![windows_subsystem = "windows"]

use okiddo_agent::desktop::Windows;
use okiddo_agent::start::{look_for_apps, sign_in};
use okiddo_link::Config;
use okiddo_windows::apps::start_menus;
use okiddo_windows::front::Watcher;
use okiddo_windows::program::{be_quiet, read_everything};
use std::path::PathBuf;
use std::time::Duration;
use tokio::sync::{broadcast, mpsc};

/// How long to wait before trying to sign in again.
const SIGN_IN_AGAIN: Duration = Duration::from_secs(15);
const NEWS_KEPT: usize = 16;

#[tokio::main(flavor = "current_thread")]
async fn main() {
    be_quiet();
    read_everything();
    let mut words = std::env::args_os().skip(1);
    let (Some(folder), Some(pipe)) = (words.next().map(PathBuf::from), words.next()) else {
        return;
    };
    let child = loop {
        match sign_in(&Config::built(), &folder).await {
            Ok(child) => break child,
            Err(_) => tokio::time::sleep(SIGN_IN_AGAIN).await,
        }
    };
    let Ok(known) = child.known() else { return };
    let (changed, front) = mpsc::channel(4);
    // A full list already says "look again".
    let Some(_watcher) = Watcher::start(move || changed.try_send(()).unwrap_or(())) else {
        return;
    };
    let (news, _) = broadcast::channel(NEWS_KEPT);
    let teller = news.clone();
    // Without a window there is nobody to tell.
    let desktop = Windows::new(known.clone(), move |n| drop(teller.send(n.to_json())));
    let roaming = std::env::var_os("OKIDDO_ROAMING").or_else(|| std::env::var_os("APPDATA"));
    look_for_apps(known.clone(), start_menus(roaming.map(PathBuf::from)));
    let Ok(agent) = child.run(desktop, known, news, front, pipe.to_string_lossy().into()) else {
        return;
    };
    agent.await;
}
