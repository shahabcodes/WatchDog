//! The few things Okiddo asks of Windows. Nothing here reads what is typed, goes inside another
//! program or draws over one, so games and their anti-cheat see nothing unusual.
#![cfg(windows)]

pub mod apps;
pub mod dns;
pub mod front;
pub mod power;
pub mod program;
pub mod screen;
pub mod vault;

/// Set by the service for the program it starts: whether the child's account could take Okiddo off.
pub const KEPT_BY: &str = "OKIDDO_ACCOUNT";
pub const STANDARD: &str = "standard";
