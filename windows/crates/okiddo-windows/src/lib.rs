//! The few things Okiddo asks of Windows. Nothing here reads what is typed, goes inside another
//! program or draws over one, so games and their anti-cheat see nothing unusual.
#![cfg(windows)]

pub mod front;
pub mod program;
pub mod vault;
