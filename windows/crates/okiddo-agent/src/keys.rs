//! This PC's keys, and sharing the data keys with the parents (`ChildKeySync.kt`, `DeviceWraps.kt`).
//! A parent's key that nobody approved never gets them.

use okiddo_core::crypto::{CryptoError, Identity, MAX_RING, Ring, b64, fingerprint, unb64};
use okiddo_core::keyshare::{Action, Known, SharedKey, device_trusted};
use okiddo_link::LinkError;
use okiddo_link::store::{Doc, Put, Store};
use serde::{Deserialize, Serialize};
use serde_json::{Map, Value, json};
use std::collections::{BTreeMap, BTreeSet, HashSet};

/// Everything about keys that is kept between runs.
#[derive(Serialize, Deserialize)]
pub struct Book {
    identity: String,
    ring: String,
    /// Approved keys: "parent" for the shared one, "parent/device" for one phone.
    pins: BTreeMap<String, String>,
    /// Keys waiting for the child's approval.
    pub waiting: BTreeMap<String, Waiting>,
    /// Keys of phones that signed out, by parent.
    revoked: BTreeMap<String, BTreeSet<String>>,
    linked: BTreeSet<String>,
    /// Every parent has the newest keys.
    pub ready: bool,
    /// Every parent's app understands data bound to its place.
    pub slots: bool,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct Waiting {
    pub fingerprint: String,
    pub model: String,
}

struct Phone {
    id: String,
    public: Vec<u8>,
    fp: String,
    model: String,
    slots: bool,
}

fn crypto(e: CryptoError) -> LinkError {
    LinkError::Other(e.to_string())
}

fn object(v: Value) -> Map<String, Value> {
    if let Value::Object(o) = v { o } else { Map::new() }
}

fn public_of(doc: &Doc) -> Option<(Vec<u8>, String)> {
    let public = unb64(doc.fields["e2ePublicKey"].as_str()?).ok()?;
    let fp = fingerprint(&public);
    Some((public, fp))
}

fn text(doc: &Option<Doc>, field: &str) -> Option<String> {
    doc.as_ref()?.fields[field].as_str().map(Into::into)
}

impl Book {
    pub fn new() -> Result<Self, CryptoError> {
        Ok(Self {
            identity: b64(&Identity::new()?.to_pkcs8()?),
            ring: b64(&Ring::new()?.encode()),
            pins: BTreeMap::new(),
            waiting: BTreeMap::new(),
            revoked: BTreeMap::new(),
            linked: BTreeSet::new(),
            ready: false,
            slots: false,
        })
    }

    pub fn ring(&self) -> Result<Ring, CryptoError> {
        Ring::decode(&unb64(&self.ring)?)
    }

    pub fn public(&self) -> Result<String, CryptoError> {
        Ok(b64(self.identity()?.public()))
    }

    fn identity(&self) -> Result<Identity, CryptoError> {
        Identity::from_pkcs8(&unb64(&self.identity)?)
    }

    fn rotate(&mut self) -> Result<(), LinkError> {
        let mut ring = self.ring().map_err(crypto)?;
        ring.rotate().map_err(crypto)?;
        self.ring = b64(&ring.encode());
        Ok(())
    }

    fn revoked(&self, parent: &str) -> HashSet<String> {
        self.revoked.get(parent).into_iter().flatten().cloned().collect()
    }

    fn wait(&mut self, key: &str, fp: &str, model: &str) {
        self.waiting.insert(
            key.into(),
            Waiting {
                fingerprint: fp.into(),
                model: model.into(),
            },
        );
    }

    fn pin(&mut self, key: &str, fp: &str) {
        self.pins.insert(key.into(), fp.into());
        self.waiting.remove(key);
        let parent = key.split('/').next().unwrap_or(key);
        if let Some(gone) = self.revoked.get_mut(parent) {
            gone.remove(fp);
        }
    }

    /// The child approved the changed key it was shown.
    pub fn approve(&mut self, key: &str) {
        if let Some(w) = self.waiting.get(key).cloned() {
            self.pin(key, &w.fingerprint);
        }
    }

    fn forget(&mut self, parent: &str) {
        let theirs = |k: &String| k.split('/').next() == Some(parent);
        self.pins.retain(|k, _| !theirs(k));
        self.waiting.retain(|k, _| !theirs(k));
        self.revoked.remove(parent);
    }

    /// Brings the parents' copies of the keys up to date. After an error it can simply run again.
    pub async fn sync(&mut self, store: &Store, child: &str, linked: &[String]) -> Result<(), LinkError> {
        let me = self.identity().map_err(crypto)?;
        let mine = json!({"e2ePublicKey": b64(me.public()), "aad2": true});
        let published = store.get(&format!("publicKeys/{child}")).await?;
        if published.as_ref().map(|d| &d.fields) != Some(&mine) {
            store
                .put(&format!("publicKeys/{child}"), &object(mine), Put::Replace)
                .await?;
        }
        let now: BTreeSet<String> = linked.iter().cloned().collect();
        let removed: Vec<String> = self.linked.difference(&now).cloned().collect();
        if !removed.is_empty() {
            self.rotate()?;
            for parent in &removed {
                self.forget(parent);
            }
        }
        // Kept until the copies are really gone, so a break in between doesn't leave one behind.
        for parent in &removed {
            for d in store.list(&wrap_devices(child, parent)).await? {
                store
                    .delete(&format!("{}/{}", wrap_devices(child, parent), d.id))
                    .await?;
            }
            store.delete(&wrap(child, parent)).await?;
            self.linked.remove(parent);
        }
        self.linked = now;
        self.take_restored(store, &me, child).await?;
        let mut ready = !linked.is_empty();
        let mut slots = true;
        // Twice when the ring changed on the way, so everyone gets the newest.
        for _ in 0..2 {
            let before = self.ring.clone();
            (ready, slots) = (!linked.is_empty(), true);
            for parent in linked {
                let (shared, reads_slots) = self.share_with(store, &me, child, parent).await?;
                ready &= shared;
                slots &= reads_slots;
            }
            if before == self.ring {
                break;
            }
        }
        (self.ready, self.slots) = (ready, slots);
        Ok(())
    }

    /// A parent handing back the keys of the device this one replaces.
    async fn take_restored(&mut self, store: &Store, me: &Identity, child: &str) -> Result<(), LinkError> {
        let path = format!("children/{child}/ringImport");
        for d in store.list(&path).await? {
            let bytes = |f: &str| d.fields[f].as_str().and_then(|s| unb64(s).ok());
            if let (Some(sender), Some(wrapped)) = (bytes("senderPub"), bytes("wrapped"))
                && self.linked.contains(&d.id)
                && known_key(store, &d.id, &fingerprint(&sender)).await?
                && let Some(old) = me
                    .unwrap_from(&sender, &wrapped)
                    .ok()
                    .and_then(|r| Ring::decode(&r).ok())
            {
                self.add_old_keys(&old)?;
            }
            store.delete(&format!("{path}/{}", d.id)).await?;
        }
        Ok(())
    }

    fn add_old_keys(&mut self, old: &Ring) -> Result<(), LinkError> {
        let mut keys = self.ring().map_err(crypto)?.keys().to_vec();
        for k in old.keys() {
            if !keys.contains(k) && keys.len() < MAX_RING {
                keys.push(*k);
            }
        }
        let mut bytes = vec![keys.len() as u8];
        keys.iter().for_each(|k| bytes.extend_from_slice(k));
        self.ring = b64(&bytes);
        Ok(())
    }

    /// (doesn't hold up sealing, reads data bound to its place)
    async fn share_with(
        &mut self,
        store: &Store,
        me: &Identity,
        child: &str,
        parent: &str,
    ) -> Result<(bool, bool), LinkError> {
        let phones: Vec<Phone> = store
            .list(&format!("publicKeys/{parent}/devices"))
            .await?
            .iter()
            .filter_map(phone)
            .collect();
        let had_pin = self.pins.keys().any(|k| k.split('/').next() == Some(parent));
        let shared_pin = self.pins.get(parent).cloned();
        let mut any = false;
        for p in &phones {
            let key = format!("{parent}/{}", p.id);
            let path = format!("{}/{}", wrap_devices(child, parent), p.id);
            let existing = store.get(&path).await?;
            let pinned = self.pins.get(&key).map(String::as_str);
            if !device_trusted(&p.fp, pinned, had_pin, shared_pin.as_deref(), &self.revoked(parent))
                && text(&existing, "parentKeyFp").as_deref() != Some(&p.fp)
            {
                self.wait(&key, &p.fp, &p.model);
                continue;
            }
            self.pin(&key, &p.fp);
            self.put_wrap(store, me, &path, existing, &p.public, &p.fp).await?;
            any = true;
        }
        self.drop_gone(store, child, parent, &phones).await?;
        let shared = store.get(&format!("publicKeys/{parent}")).await?;
        let legacy = self
            .share_shared(store, me, child, parent, shared.as_ref(), &phones)
            .await?;
        let waiting = self.waiting.keys().any(|k| k.split('/').next() == Some(parent));
        // Signed out everywhere: nobody to seal for, but nothing is sent plainly because of it.
        let signed_out = phones.is_empty() && shared.is_none();
        let shared_reads = shared.map(|d| d.fields["aad2"] == true);
        let phones_read = (!phones.is_empty()).then(|| phones.iter().all(|p| p.slots));
        let slots =
            shared_reads.unwrap_or(true) && phones_read.unwrap_or(true) && (shared_reads.or(phones_read)).is_some();
        Ok((any || legacy || waiting || signed_out, slots || signed_out))
    }

    async fn drop_gone(&mut self, store: &Store, child: &str, parent: &str, phones: &[Phone]) -> Result<(), LinkError> {
        let here = |id: &str| phones.iter().any(|p| p.id == id);
        let theirs = format!("{parent}/");
        self.waiting.retain(|k, _| k.strip_prefix(&theirs).is_none_or(here));
        let folder = wrap_devices(child, parent);
        let gone: Vec<Doc> = store
            .list(&folder)
            .await?
            .into_iter()
            .filter(|d| !here(&d.id))
            .collect();
        if gone.is_empty() {
            return Ok(());
        }
        self.rotate()?;
        for d in gone {
            let key = format!("{parent}/{}", d.id);
            let fp = self
                .pins
                .remove(&key)
                .or_else(|| d.fields["parentKeyFp"].as_str().map(Into::into));
            if let Some(fp) = fp.filter(|fp| phones.iter().all(|p| p.fp != *fp)) {
                self.revoked.entry(parent.into()).or_default().insert(fp);
            }
            store.delete(&format!("{folder}/{}", d.id)).await?;
        }
        Ok(())
    }

    /// The one key per account that older versions of Okiddo read.
    async fn share_shared(
        &mut self,
        store: &Store,
        me: &Identity,
        child: &str,
        parent: &str,
        shared: Option<&Doc>,
        phones: &[Phone],
    ) -> Result<bool, LinkError> {
        let path = wrap(child, parent);
        let existing = store.get(&path).await?;
        let key = shared.and_then(public_of);
        let known = Known {
            pinned: self.pins.get(parent).cloned(),
            revoked: self.revoked(parent),
            shared_wrap: text(&existing, "parentKeyFp"),
            approved_devices: phones
                .iter()
                .filter_map(|p| self.pins.get(&format!("{parent}/{}", p.id)).cloned())
                .collect(),
            listed_devices: Some(phones.iter().map(|p| p.fp.clone()).collect()),
        };
        let action = known.shared_key_action(
            key.as_ref()
                .map_or(SharedKey::Missing, |(_, fp)| SharedKey::Present(fp)),
        );
        match (action, key) {
            (Action::Wrap | Action::PinAndWrap, Some((public, fp))) => {
                self.pin(parent, &fp);
                self.put_wrap(store, me, &path, existing, &public, &fp).await?;
                Ok(true)
            }
            (Action::Ask, Some((_, fp))) => {
                self.wait(parent, &fp, "");
                Ok(false)
            }
            (Action::Drop, _) => {
                self.waiting.remove(parent);
                if existing.is_some() {
                    self.rotate()?;
                    store.delete(&path).await?;
                }
                Ok(false)
            }
            _ => Ok(false),
        }
    }

    async fn put_wrap(
        &self,
        store: &Store,
        me: &Identity,
        path: &str,
        existing: Option<Doc>,
        public: &[u8],
        fp: &str,
    ) -> Result<(), LinkError> {
        let ring = unb64(&self.ring).map_err(crypto)?;
        let ring_fp = fingerprint(&ring);
        let same = |field: &str, value: &str| text(&existing, field).as_deref() == Some(value);
        if same("parentKeyFp", fp) && same("ringFp", &ring_fp) {
            return Ok(());
        }
        let wrapped = b64(&me.wrap_for(public, &ring).map_err(crypto)?);
        let at = std::time::SystemTime::now()
            .duration_since(std::time::UNIX_EPOCH)
            .map_or(0, |d| d.as_millis() as i64);
        let doc = json!({"wrapped": wrapped, "ringFp": ring_fp, "parentKeyFp": fp, "updatedAt": at});
        store.put(path, &object(doc), Put::Replace).await
    }

    /// A parent asked for their copy again: it is made anew at the next [sync].
    pub async fn resync(&mut self, store: &Store, child: &str, parent: &str) -> Result<(), LinkError> {
        if self.linked.contains(parent) {
            for d in store.list(&wrap_devices(child, parent)).await? {
                // Marked as old, not removed: a missing copy would look like a phone that left.
                let stale = object(json!({"ringFp": ""}));
                let path = format!("{}/{}", wrap_devices(child, parent), d.id);
                store.put(&path, &stale, Put::Fields(vec!["ringFp".into()])).await?;
            }
            if store.get(&wrap(child, parent)).await?.is_some() {
                let stale = object(json!({"ringFp": ""}));
                store
                    .put(&wrap(child, parent), &stale, Put::Fields(vec!["ringFp".into()]))
                    .await?;
            }
        }
        store.delete(&format!("children/{child}/keyResync/{parent}")).await
    }
}

async fn known_key(store: &Store, parent: &str, fp: &str) -> Result<bool, LinkError> {
    let is = |d: &Doc| public_of(d).is_some_and(|(_, known)| known == fp);
    if store
        .get(&format!("publicKeys/{parent}"))
        .await?
        .as_ref()
        .is_some_and(is)
    {
        return Ok(true);
    }
    Ok(store
        .list(&format!("publicKeys/{parent}/devices"))
        .await?
        .iter()
        .any(is))
}

fn phone(d: &Doc) -> Option<Phone> {
    let (public, fp) = public_of(d)?;
    let model = d.fields["model"].as_str().unwrap_or_default().into();
    Some(Phone {
        id: d.id.clone(),
        public,
        fp,
        model,
        slots: d.fields["aad2"] == true,
    })
}

fn wrap(child: &str, parent: &str) -> String {
    format!("children/{child}/e2eeKeys/{parent}")
}

fn wrap_devices(child: &str, parent: &str) -> String {
    format!("{}/devices", wrap(child, parent))
}
