//! Okiddo's connection to Firebase from a PC. Firebase has no app library for this, so it talks to
//! the published interfaces: sign-in and functions over HTTPS, Firestore over gRPC. The child's own
//! sign-in is used throughout, so the security rules decide what it may do, as on the phones.

pub mod auth;
pub mod config;
pub mod error;
pub mod functions;
pub mod listen;
pub mod proto;
pub mod store;
pub mod value;

pub use config::Config;
pub use error::LinkError;
