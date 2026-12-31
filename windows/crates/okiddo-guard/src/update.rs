//! New versions: looked for now and then, and only put in when they carry Okiddo's signature.
//! A build made without a key and an address never looks.

use crate::setup;
use base64::Engine;
use base64::prelude::BASE64_STANDARD;
use p256::ecdsa::signature::Verifier;
use p256::ecdsa::{Signature, VerifyingKey};
use serde_json::Value;
use sha2::{Digest, Sha256};
use std::path::Path;
use std::time::{Duration, Instant};
use windows::Win32::UI::Shell::{
    QUNS_BUSY, QUNS_PRESENTATION_MODE, QUNS_RUNNING_D3D_FULL_SCREEN, SHQueryUserNotificationState,
};

const FIRST_LOOK: Duration = Duration::from_secs(10 * 60);
const EVERY: Duration = Duration::from_secs(6 * 60 * 60);
const LARGEST: usize = 64 * 1024 * 1024;
/// The public half of the key that signs releases, and where the newest version is told.
const KEY: Option<&str> = option_env!("OKIDDO_UPDATE_KEY");
const FROM: Option<&str> = option_env!("OKIDDO_UPDATE_URL");

/// When to look for a new version.
pub struct When(Instant);

impl When {
    pub fn new() -> Self {
        Self(Instant::now() + FIRST_LOOK)
    }

    /// Whether it is time, and how long until the next time.
    pub fn look(&mut self) -> (bool, Duration) {
        if KEY.is_none() || FROM.is_none() {
            return (false, EVERY);
        }
        let due = Instant::now() >= self.0;
        if due {
            self.0 = Instant::now() + EVERY;
        }
        (due, self.0.saturating_duration_since(Instant::now()))
    }
}

impl Default for When {
    fn default() -> Self {
        Self::new()
    }
}

/// "1.10.2" as numbers that can be compared. None when it isn't a version.
pub fn version(text: &str) -> Option<[u32; 3]> {
    let mut parts = text.split('.').map(|p| p.parse().ok());
    let made = [parts.next()??, parts.next()??, parts.next()??];
    parts.next().is_none().then_some(made)
}

pub struct Offer {
    pub version: String,
    pub file: String,
    sha256: String,
}

/// What the server tells, if it is newer than [ours] and signed with [key]. The signature covers the
/// version too, so an old file can't be passed off as a new one.
pub fn offer(told: &str, key: &str, ours: &str) -> Option<Offer> {
    let v: Value = serde_json::from_str(told).ok()?;
    let text = |k: &str| v[k].as_str().map(str::to_string);
    let (new, sha256) = (text("version")?, text("sha256")?);
    let key = VerifyingKey::from_sec1_bytes(&BASE64_STANDARD.decode(key).ok()?).ok()?;
    let mark = Signature::from_der(&BASE64_STANDARD.decode(text("signature")?).ok()?).ok()?;
    key.verify(format!("okiddo-kids-windows\n{new}\n{sha256}").as_bytes(), &mark)
        .ok()?;
    (version(&new)? > version(ours)?).then_some(())?;
    Some(Offer {
        version: new,
        file: text("file")?,
        sha256,
    })
}

impl Offer {
    pub fn holds(&self, file: &[u8]) -> bool {
        let sum: String = Sha256::digest(file).iter().map(|b| format!("{b:02x}")).collect();
        sum == self.sha256.to_lowercase()
    }
}

/// A game or a film fills the screen: not now.
fn busy() -> bool {
    let state = unsafe { SHQueryUserNotificationState() };
    state.is_ok_and(|s| matches!(s, QUNS_BUSY | QUNS_RUNNING_D3D_FULL_SCREEN | QUNS_PRESENTATION_MODE))
}

async fn fetch(url: &str, most: usize) -> Option<Vec<u8>> {
    let http = reqwest::Client::builder()
        .https_only(true)
        .timeout(Duration::from_secs(600))
        .build()
        .ok()?;
    let mut answer = http.get(url).send().await.ok()?.error_for_status().ok()?;
    let mut all = Vec::new();
    while let Some(part) = answer.chunk().await.ok()? {
        all.extend_from_slice(&part);
        if all.len() > most {
            return None;
        }
    }
    Some(all)
}

/// Looks once, and starts the new version's setup if there is one. [data] is where only Windows and
/// administrators can write, so nobody can swap the file between the check and the start.
pub fn look(data: &Path) -> Option<()> {
    let (key, from) = (KEY?, FROM?);
    if busy() {
        return None;
    }
    let runtime = tokio::runtime::Builder::new_current_thread()
        .enable_all()
        .build()
        .ok()?;
    let told = runtime.block_on(fetch(from, 16 * 1024))?;
    let offer = offer(std::str::from_utf8(&told).ok()?, key, env!("CARGO_PKG_VERSION"))?;
    let file = runtime.block_on(fetch(&offer.file, LARGEST))?;
    if !offer.holds(&file) || busy() {
        return None;
    }
    let new = data.join("update.exe");
    std::fs::write(&new, file).ok()?;
    std::process::Command::new(new)
        .args(["install", setup::SILENT])
        .spawn()
        .ok()?;
    Some(())
}

#[cfg(test)]
mod tests {
    use super::*;
    use p256::ecdsa::SigningKey;
    use p256::ecdsa::signature::Signer;
    use serde_json::json;

    #[test]
    fn only_a_newer_version_with_our_signature_is_taken() {
        let ours = SigningKey::from_slice(&[7; 32]).unwrap();
        let other = SigningKey::from_slice(&[8; 32]).unwrap();
        let key = BASE64_STANDARD.encode(ours.verifying_key().to_sec1_point(false).as_bytes());
        let sum = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";
        let told = |by: &SigningKey, signed: &str, version: &str| {
            let mark: Signature = by.sign(format!("okiddo-kids-windows\n{signed}\n{sum}").as_bytes());
            let mark = BASE64_STANDARD.encode(mark.to_der().as_bytes());
            json!({"version": version, "file": "https://x/y.exe", "sha256": sum, "signature": mark}).to_string()
        };
        let good = offer(&told(&ours, "0.10.0", "0.10.0"), &key, "0.9.1").unwrap();
        assert!(good.holds(b"abc") && !good.holds(b"abd"));
        assert!(offer(&told(&ours, "0.10.0", "0.10.0"), &key, "0.10.0").is_none());
        assert!(offer(&told(&ours, "0.1.0", "0.10.0"), &key, "0.9.1").is_none());
        assert!(offer(&told(&other, "0.10.0", "0.10.0"), &key, "0.9.1").is_none());
        assert!(offer("{}", &key, "0.9.1").is_none());
        assert_eq!(version("1.2"), None);
        assert_eq!(version("1.2.3.4"), None);
    }
}
