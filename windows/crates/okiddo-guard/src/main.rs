//! `install [--for account] [--silent]`, `uninstall`, `update`, and `service`, which only Windows
//! uses. Opened with a double click, the setup file installs.
#![windows_subsystem = "windows"]

use okiddo_guard::{DATA, service, setup, update};
use std::process::ExitCode;

fn main() -> ExitCode {
    let mut words: Vec<String> = std::env::args().skip(1).collect();
    if words.is_empty() {
        words.push("install".into());
    }
    let done = match words[0].as_str() {
        "install" => setup::install(&words),
        "uninstall" => setup::uninstall(&words),
        "service" => service::serve().is_ok(),
        "update" => std::env::current_exe()
            .ok()
            .and_then(|exe| update::look(&exe.parent()?.join(DATA)))
            .is_some(),
        _ => false,
    };
    if done { ExitCode::SUCCESS } else { ExitCode::FAILURE }
}
