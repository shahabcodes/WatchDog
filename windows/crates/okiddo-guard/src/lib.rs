//! Keeps Okiddo Kids on a PC: a small Windows service that starts the program that keeps the rules
//! and the child's window, and starts them again if they stop.
#![cfg(windows)]

pub mod account;
pub mod keeper;
pub mod service;
pub mod setup;
pub mod update;
pub mod words;

pub const PIPE: &str = r"\\.\pipe\OkiddoKids";
pub const AGENT: &str = "okiddo-agent.exe";
pub const WINDOW: &str = "okiddo-kids.exe";
pub const GUARD: &str = "okiddo-guard.exe";
/// Beside the programs. Only Windows itself and administrators can open it.
pub const DATA: &str = "Data";
/// Left by setup, so that the window shows itself once instead of waiting by the clock.
pub const FIRST: &str = "first";
