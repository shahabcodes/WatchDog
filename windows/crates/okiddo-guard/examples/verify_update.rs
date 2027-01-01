//! Checks an update manifest against a public key with the very code the service uses.
//!
//! `verify_update <public-key-base64> <manifest.json>` prints "ok" when
//! [okiddo_guard::update::offer] would accept the manifest as a newer, signed
//! release, and "no" otherwise. It treats the running version as 0.0.0, so any
//! well-formed, correctly signed manifest with a numeric version is accepted.
//! Use it to check a release before publishing it, or a new signing key.

use std::fs;

fn main() {
    let mut args = std::env::args().skip(1);
    let (Some(key), Some(path)) = (args.next(), args.next()) else {
        eprintln!("verify_update <public-key-base64> <manifest.json>");
        std::process::exit(2);
    };
    let told = fs::read_to_string(&path).expect("read the manifest");
    match okiddo_guard::update::offer(&told, &key, "0.0.0") {
        Some(offer) => println!("ok {}", offer.version),
        None => {
            println!("no");
            std::process::exit(1);
        }
    }
}
