//! Which of a parent's keys this device shares with (`SharedKeyPolicy.kt`). A key nobody approved
//! never gets the child's data: it waits for approval on this device.

use std::collections::HashSet;

/// What the server says the parent's shared (per-account) key is, by fingerprint.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum SharedKey<'a> {
    Offline(Option<&'a str>),
    Missing,
    Present(&'a str),
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum Action {
    Wrap,
    PinAndWrap,
    Skip,
    Drop,
    Ask,
}

/// What this device knows about one parent's keys.
#[derive(Debug, Default)]
pub struct Known {
    pub pinned: Option<String>,
    /// Keys of phones that signed out.
    pub revoked: HashSet<String>,
    /// The key the existing shared copy was sealed for.
    pub shared_wrap: Option<String>,
    pub approved_devices: HashSet<String>,
    /// The parent's phones on the server now; None when that could not be read.
    pub listed_devices: Option<HashSet<String>>,
}

impl Known {
    fn listed(&self, fp: &str) -> bool {
        self.listed_devices.as_ref().is_some_and(|l| l.contains(fp))
    }

    pub fn shared_key_action(&self, shared: SharedKey<'_>) -> Action {
        match shared {
            SharedKey::Missing => Action::Drop,
            SharedKey::Offline(None) => Action::Skip,
            SharedKey::Offline(Some(fp)) if self.revoked.contains(fp) => Action::Skip,
            SharedKey::Offline(Some(fp)) => match &self.pinned {
                Some(pin) if pin != fp => Action::Skip,
                _ => Action::Wrap,
            },
            SharedKey::Present(fp) => self.present(fp),
        }
    }

    fn present(&self, fp: &str) -> Action {
        if self.revoked.contains(fp) {
            return if self.listed(fp) {
                Action::PinAndWrap
            } else {
                Action::Drop
            };
        }
        match &self.pinned {
            None => Action::PinAndWrap,
            Some(pin) if pin == fp => Action::Wrap,
            Some(_) if self.shared_wrap.as_deref() == Some(fp) || self.approved_devices.contains(fp) => {
                Action::PinAndWrap
            }
            Some(pin) if self.listed(pin) => Action::Skip,
            Some(_) => Action::Ask,
        }
    }
}

/// Whether one phone's key can be trusted without asking.
pub fn device_trusted(
    fp: &str,
    pinned: Option<&str>,
    has_any_pin: bool,
    shared_pin: Option<&str>,
    revoked: &HashSet<String>,
) -> bool {
    pinned == Some(fp) || revoked.contains(fp) || (pinned.is_none() && (!has_any_pin || shared_pin == Some(fp)))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn a_changed_key_waits_for_approval() {
        let known = Known {
            pinned: Some("old".into()),
            listed_devices: Some(HashSet::new()),
            ..Default::default()
        };
        assert_eq!(known.shared_key_action(SharedKey::Present("new")), Action::Ask);
        assert_eq!(known.shared_key_action(SharedKey::Present("old")), Action::Wrap);
        assert_eq!(known.shared_key_action(SharedKey::Offline(Some("new"))), Action::Skip);
        assert_eq!(known.shared_key_action(SharedKey::Missing), Action::Drop);
        assert!(!device_trusted("new", None, true, Some("old"), &HashSet::new()));
        assert!(!device_trusted("new", Some("old"), true, Some("old"), &HashSet::new()));
    }

    #[test]
    fn the_first_key_is_trusted_and_a_signed_out_one_is_not() {
        assert_eq!(
            Known::default().shared_key_action(SharedKey::Present("a")),
            Action::PinAndWrap
        );
        assert!(device_trusted("a", None, false, None, &HashSet::new()));
        let gone = Known {
            revoked: HashSet::from(["a".into()]),
            ..Default::default()
        };
        assert_eq!(gone.shared_key_action(SharedKey::Present("a")), Action::Drop);
    }
}
