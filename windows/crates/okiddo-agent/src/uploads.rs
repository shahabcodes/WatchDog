//! Everything sent to the server, beside the rules and never in their way. What can't be sent yet
//! waits; only the newest of each kind matters, except tries, which are all kept.

use crate::brain::Attempt;
use crate::keys::Book;
use crate::sealed::{seal_text, sealed_doc};
use okiddo_core::codec::{self, InstalledApp, Site};
use okiddo_core::crypto::{DataKey, Ring};
use okiddo_link::LinkError;
use okiddo_link::store::{Put, Store};
use okiddo_windows::{KEPT_BY, STANDARD};
use serde_json::{Map, Value, json};
use std::collections::{BTreeMap, VecDeque};
use std::path::PathBuf;
use std::time::Duration;
use tokio::sync::{mpsc, watch};
use tokio::time::Instant;

pub enum Job {
    Linked(Vec<String>),
    /// These parents asked for the keys again.
    Resync(Vec<String>),
    /// The child approved a parent's changed key.
    Approve(String),
    Usage {
        day: String,
        minutes: BTreeMap<String, u32>,
        at: i64,
    },
    Apps {
        apps: Vec<InstalledApp>,
        at: i64,
    },
    Tried(Attempt),
    /// A new app, for the parents to look at.
    NewApp {
        app: String,
        label: String,
        at: i64,
    },
    /// A picture of a watched app; None when it hides itself.
    Watched {
        app: String,
        label: String,
        jpeg: Option<Vec<u8>>,
        at: i64,
    },
    /// The picture a parent asked for, or why there is none.
    Asked {
        jpeg: Result<Vec<u8>, &'static str>,
        at: i64,
    },
    /// A regular picture of the whole screen on the deskShots schedule; None when it hides itself.
    Desk {
        jpeg: Option<Vec<u8>>,
        at: i64,
    },
    RingStopped,
    /// The recent sites browsers looked up; only the newest report is kept.
    Sites {
        sites: Vec<Site>,
        at: i64,
    },
    /// A proxy or anonymiser was opened, for the parents' push. The host is sealed;
    /// only the kind word reaches the server.
    SiteAlarm {
        kind: &'static str,
        host: String,
        browser: String,
        at: i64,
    },
    /// Whether the PC is as it should be, for the parents' alert.
    Guard(Map<String, Value>),
    /// The PC is going off or to sleep. Answered once the server knows.
    Off(std::sync::mpsc::Sender<()>),
    /// It is awake again.
    Back,
}

/// What the rest needs to know about the keys.
#[derive(Clone)]
pub struct Keys {
    pub ring: Ring,
    pub ready: bool,
    pub slots: bool,
    /// This PC's own public key, for the pairing code.
    pub public: String,
    /// Parents' keys waiting for the child's approval, with the phone's model.
    pub waiting: Vec<(String, String)>,
}

const HEARTBEAT: Duration = Duration::from_secs(120);
const KEYS_EVERY: Duration = Duration::from_secs(180);
const TRY_AGAIN: Duration = Duration::from_secs(15);
const USAGE_EVERY: Duration = Duration::from_secs(60);
const MOST_TRIES_KEPT: usize = 50;

/// Sent once, in order.
enum Once {
    NewApp {
        app: String,
        label: String,
        at: i64,
    },
    Watched {
        app: String,
        label: String,
        jpeg: Option<Vec<u8>>,
        at: i64,
    },
    Asked {
        jpeg: Result<Vec<u8>, &'static str>,
        at: i64,
    },
    Desk {
        jpeg: Option<Vec<u8>>,
        at: i64,
    },
    RingStopped,
    SiteAlarm {
        kind: &'static str,
        host: String,
        browser: String,
        at: i64,
    },
}

/// Pictures are held in memory until they are sent, so not many.
const MOST_WAITING: usize = 20;
const KEEP_PICTURES: i64 = 3 * 24 * 60 * 60_000;

pub struct Uploads {
    pub store: Store,
    pub child: String,
    pub book: Book,
    pub book_file: PathBuf,
    pub keys: watch::Sender<Keys>,
    linked: Option<Vec<String>>,
    usage: Option<(String, BTreeMap<String, u32>, i64)>,
    apps: Option<(Vec<InstalledApp>, i64)>,
    sites: Option<(Vec<Site>, i64)>,
    tried: VecDeque<Attempt>,
    once: VecDeque<Once>,
    guard: Map<String, Value>,
    /// Waits to hear that the server knows this PC is going off.
    leaving: Option<std::sync::mpsc::Sender<()>>,
    resync: Vec<String>,
    keys_due: Instant,
    heartbeat_due: Instant,
    usage_due: Instant,
}

pub fn keys_of(book: &Book) -> Option<Keys> {
    let waiting = book.waiting.iter().map(|(k, w)| (k.clone(), w.model.clone())).collect();
    Some(Keys {
        ring: book.ring().ok()?,
        ready: book.ready,
        slots: book.slots,
        public: book.public().ok()?,
        waiting,
    })
}

impl Uploads {
    pub fn new(store: Store, child: String, book: Book, book_file: PathBuf, keys: watch::Sender<Keys>) -> Self {
        let now = Instant::now();
        Self {
            store,
            child,
            book,
            book_file,
            keys,
            linked: None,
            usage: None,
            apps: None,
            sites: None,
            tried: VecDeque::new(),
            once: VecDeque::new(),
            guard: Map::new(),
            leaving: None,
            resync: Vec::new(),
            keys_due: now,
            heartbeat_due: now,
            usage_due: now,
        }
    }

    /// Until the other side of [jobs] is gone.
    pub async fn run(mut self, mut jobs: mpsc::UnboundedReceiver<Job>) {
        // After a failure nothing is tried before this moment, whatever comes in.
        let mut not_before = Instant::now();
        loop {
            let wake = self.next().max(not_before);
            tokio::select! {
                biased;
                job = jobs.recv() => match job {
                    Some(job) => {
                        // Neither can wait for what failed before.
                        if matches!(job, Job::Off(_) | Job::Back) {
                            not_before = Instant::now();
                        }
                        self.take(job);
                    }
                    None => return,
                },
                () = tokio::time::sleep_until(wake) => {
                    if self.send().await.is_err() {
                        not_before = Instant::now() + TRY_AGAIN;
                    }
                }
            }
        }
    }

    /// When there is something to send again.
    fn next(&self) -> Instant {
        let now = Instant::now();
        let mut next = now + HEARTBEAT;
        if self.linked.is_some() {
            next = next.min(if self.resync.is_empty() { self.keys_due } else { now });
        }
        if self.book.ready {
            next = next.min(self.heartbeat_due);
            if self.usage.is_some() {
                next = next.min(self.usage_due);
            }
            if self.apps.is_some() || self.sites.is_some() || !self.tried.is_empty() || !self.once.is_empty() {
                next = now;
            }
        }
        next
    }

    fn take(&mut self, job: Job) {
        match job {
            Job::Linked(parents) => {
                if self.linked.as_ref() != Some(&parents) {
                    self.linked = Some(parents);
                    self.keys_due = Instant::now();
                }
            }
            Job::Resync(parents) => self.resync = parents,
            Job::Approve(key) => {
                self.book.approve(&key);
                self.keys_due = Instant::now();
            }
            Job::Usage { day, minutes, at } => self.usage = Some((day, minutes, at)),
            Job::Apps { apps, at } => self.apps = Some((apps, at)),
            Job::Sites { sites, at } => self.sites = Some((sites, at)),
            Job::SiteAlarm {
                kind,
                host,
                browser,
                at,
            } => self.later(Once::SiteAlarm {
                kind,
                host,
                browser,
                at,
            }),
            Job::Tried(attempt) => {
                self.tried.push_back(attempt);
                if self.tried.len() > MOST_TRIES_KEPT {
                    self.tried.pop_front();
                }
            }
            Job::NewApp { app, label, at } => self.later(Once::NewApp { app, label, at }),
            Job::Watched { app, label, jpeg, at } => self.later(Once::Watched { app, label, jpeg, at }),
            Job::Asked { jpeg, at } => self.once.push_front(Once::Asked { jpeg, at }),
            Job::Desk { jpeg, at } => self.later(Once::Desk { jpeg, at }),
            Job::RingStopped => self.once.push_front(Once::RingStopped),
            Job::Off(heard) => {
                // With no parent there is nobody to tell, and Windows needn't wait.
                self.leaving = self.book.ready.then_some(heard);
                self.heartbeat_due = Instant::now();
                self.usage_due = self.heartbeat_due;
            }
            Job::Back => {
                self.leaving = None;
                self.heartbeat_due = Instant::now();
            }
            Job::Guard(guard) => {
                if self.guard != guard {
                    self.guard = guard;
                    self.heartbeat_due = Instant::now();
                }
            }
        }
    }

    fn later(&mut self, what: Once) {
        self.once.push_back(what);
        if self.once.len() > MOST_WAITING
            && let Some(oldest) = self
                .once
                .iter()
                .position(|o| matches!(o, Once::Watched { .. } | Once::Desk { .. }))
        {
            self.once.remove(oldest);
        }
    }

    async fn send_once(&self, key: &DataKey, what: &Once) -> Result<(), LinkError> {
        let me = format!("children/{}", self.child);
        let object = |v: Value| if let Value::Object(o) = v { o } else { Map::new() };
        match what {
            Once::NewApp { app, label, at } => {
                let doc = json!({"packageName": app, "label": label, "installedAtMillis": at});
                self.store
                    .put(&format!("{me}/pendingApps/{app}"), &object(doc), Put::Replace)
                    .await
            }
            Once::Watched { app, label, jpeg, at } => {
                let path = format!("watchShots/{}", Store::new_id()?);
                let meta = json!({"p": app, "l": label, "h": jpeg.is_none()}).to_string();
                let e = self.seal(key, &format!("{path}/meta"), &meta)?;
                let data = match jpeg {
                    Some(j) => self.seal_bytes(key, &format!("{path}/image"), j)?,
                    None => String::new(),
                };
                let doc = json!({"enc": true, "e": e, "data": data, "capturedAtMillis": at});
                let path = format!("{me}/{path}");
                let write = self
                    .store
                    .write_with_time(&path, &object(doc), "expireAt", at + KEEP_PICTURES);
                self.store.commit(vec![write]).await
            }
            Once::Asked { jpeg, at } => {
                let status = match jpeg {
                    Ok(j) => {
                        let data = self.seal_bytes(key, "screenshots", j)?;
                        let doc = json!({"data": data, "capturedAtMillis": at, "enc": true});
                        self.store
                            .put(
                                &format!("{me}/screenshots/{}", Store::new_id()?),
                                &object(doc),
                                Put::Replace,
                            )
                            .await?;
                        format!("ok {}b", j.len())
                    }
                    Err(why) => (*why).to_string(),
                };
                let doc = json!({"status": status, "atMillis": at});
                self.store
                    .put(&format!("{me}/commands/screenshotStatus"), &object(doc), Put::Replace)
                    .await
            }
            Once::Desk { jpeg, at } => {
                let path = format!("deskShots/{}", Store::new_id()?);
                let data = match jpeg {
                    Some(j) => self.seal_bytes(key, &format!("{path}/image"), j)?,
                    None => String::new(),
                };
                let doc = json!({"enc": true, "data": data, "h": jpeg.is_none(), "capturedAtMillis": at});
                let path = format!("{me}/{path}");
                let write = self
                    .store
                    .write_with_time(&path, &object(doc), "expireAt", at + KEEP_PICTURES);
                self.store.commit(vec![write]).await
            }
            Once::RingStopped => {
                let stop = object(json!({"active": false}));
                self.store
                    .put(&format!("{me}/live/ring"), &stop, Put::Fields(vec!["active".into()]))
                    .await
            }
            Once::SiteAlarm {
                kind,
                host,
                browser,
                at,
            } => {
                let path = format!("siteAlerts/{}", Store::new_id()?);
                // Host and browser are sealed; only the kind word reaches the server.
                let e = self.seal(key, &path, &codec::site_alarm(host, browser))?;
                let doc = json!({"enc": true, "e": e, "kind": kind, "atMillis": at});
                self.store
                    .put(&format!("{me}/{path}"), &object(doc), Put::Replace)
                    .await
            }
        }
    }

    fn seal_bytes(&self, key: &DataKey, slot: &str, bytes: &[u8]) -> Result<String, LinkError> {
        crate::sealed::seal_bytes(key, &self.child, slot, self.book.slots, bytes)
            .ok_or(LinkError::Other("sealing failed".into()))
    }

    async fn send(&mut self) -> Result<(), LinkError> {
        self.share_keys().await?;
        // Nothing leaves this PC unsealed: until a parent has the keys, it waits here.
        let Some(key) = self
            .book
            .ready
            .then(|| self.book.ring().ok().map(|r| *r.newest()))
            .flatten()
        else {
            return Ok(());
        };
        // There are only seconds left: this goes before everything else.
        if self.leaving.is_some() {
            self.heartbeat(&key).await?;
            if let Some(heard) = self.leaving.take() {
                let _ = heard.send(());
            }
            // Still here in two minutes: then it isn't off after all, and says so.
            self.heartbeat_due = Instant::now() + HEARTBEAT;
        }
        while let Some(what) = self.once.front() {
            match self.send_once(&key, what).await {
                // The server will never take this one: the next must not wait for it.
                Ok(()) | Err(LinkError::Refused(_) | LinkError::NotFound | LinkError::Other(_)) => {
                    self.once.pop_front()
                }
                Err(e) => return Err(e),
            };
        }
        while let Some(a) = self.tried.front() {
            let id = Store::new_id()?;
            let text = codec::block_attempt(&a.app, &a.label, a.reason, a.tries);
            let at = a.at;
            let sent = self
                .put(&key, &format!("blockAttempts/{id}"), &text, "atMillis", at)
                .await;
            // One the server will never take must not hold up the rest.
            if let Err(e) = sent
                && !matches!(e, LinkError::Refused(_))
            {
                return Err(e);
            }
            self.tried.pop_front();
        }
        if let Some((apps, at)) = self.apps.take() {
            let sent = self
                .put(
                    &key,
                    "inventory/installed",
                    &codec::inventory(&apps),
                    "updatedAtMillis",
                    at,
                )
                .await;
            self.apps = if sent.is_err() { Some((apps, at)) } else { None };
            sent?;
        }
        if let Some((sites, at)) = self.sites.take() {
            let sent = self
                .put(&key, "sites/recent", &codec::sites(&sites), "updatedAtMillis", at)
                .await;
            self.sites = if sent.is_err() { Some((sites, at)) } else { None };
            sent?;
        }
        if Instant::now() >= self.usage_due
            && let Some((day, minutes, at)) = self.usage.take()
        {
            let sent = self
                .put(
                    &key,
                    &format!("usage/{day}"),
                    &codec::usage(&minutes),
                    "updatedAtMillis",
                    at,
                )
                .await;
            self.usage = if sent.is_err() { Some((day, minutes, at)) } else { None };
            sent?;
            self.usage_due = Instant::now() + USAGE_EVERY;
        }
        if Instant::now() >= self.heartbeat_due {
            self.heartbeat(&key).await?;
            self.heartbeat_due = Instant::now() + HEARTBEAT;
        }
        Ok(())
    }

    async fn put(&self, key: &DataKey, path: &str, text: &str, time: &str, at: i64) -> Result<(), LinkError> {
        let e = self.seal(
            key,
            if path.starts_with("blockAttempts/") || path.contains('/') {
                path
            } else {
                ""
            },
            text,
        )?;
        self.store
            .put(
                &format!("children/{}/{path}", self.child),
                &sealed_doc(e, time, at),
                Put::Replace,
            )
            .await
    }

    fn seal(&self, key: &DataKey, slot: &str, text: &str) -> Result<String, LinkError> {
        seal_text(key, &self.child, slot, self.book.slots, text).ok_or(LinkError::Other("sealing failed".into()))
    }

    async fn share_keys(&mut self) -> Result<(), LinkError> {
        let Some(linked) = self.linked.clone() else {
            return Ok(());
        };
        if self.keys_due > Instant::now() && self.resync.is_empty() {
            return Ok(());
        }
        while let Some(parent) = self.resync.last().cloned() {
            self.book.resync(&self.store, &self.child, &parent).await?;
            self.resync.pop();
        }
        let done = self.book.sync(&self.store, &self.child, &linked).await;
        // Saved even after an error: a new ring must not be lost once a parent has it.
        self.save_book()?;
        if let Some(keys) = keys_of(&self.book) {
            self.keys.send_replace(keys);
        }
        done?;
        self.keys_due = Instant::now() + if self.book.ready { KEYS_EVERY } else { TRY_AGAIN };
        Ok(())
    }

    fn save_book(&self) -> Result<(), LinkError> {
        let bytes = serde_json::to_vec(&self.book).map_err(|e| LinkError::Other(e.to_string()))?;
        okiddo_windows::vault::save(&self.book_file, &bytes).map_err(|e| LinkError::Other(e.to_string()))
    }

    async fn heartbeat(&mut self, key: &DataKey) -> Result<(), LinkError> {
        let mut guard = self.guard.clone();
        guard.insert("parentKeysOk".into(), self.book.waiting.is_empty().into());
        guard.insert("aad2".into(), true.into());
        guard.insert("kind".into(), "computer".into());
        guard.insert("off".into(), self.leaving.is_some().into());
        guard.insert("ver".into(), build_number().into());
        guard.insert("vn".into(), env!("CARGO_PKG_VERSION").into());
        // What keeps Okiddo Kids on a PC: the service started it, for an account that can't remove it.
        let kept = std::env::var_os(KEPT_BY).is_some_and(|v| v == STANDARD);
        guard.insert("admin".into(), kept.into());
        let at = guard.remove("at").unwrap_or(Value::Null);
        let hb = self.seal(key, "device/hb", &json!({"m": "Windows PC"}).to_string())?;
        let at = now_or(at);
        let perms = self.seal(key, "device/perms", &facts(at).to_string())?;
        let device = json!({
            "online": true, "lastSeenMillis": at, "hb": hb, "hbEnc": true, "guard": guard,
            "permsE": perms, "permsEnc": true,
        });
        let data = Map::from_iter([("device".to_string(), device), ("encActive".to_string(), true.into())]);
        let changed = [
            "device.online",
            "device.lastSeenMillis",
            "device.hb",
            "device.hbEnc",
            "device.guard",
            "device.permsE",
            "device.permsEnc",
            "encActive",
        ];
        let mask = Put::Fields(changed.map(Into::into).to_vec());
        self.store.put(&format!("children/{}", self.child), &data, mask).await
    }
}

/// "1.2.3" as one number that grows: the parents hear when it goes back.
fn build_number() -> u32 {
    let parts = env!("CARGO_PKG_VERSION").split('.');
    parts.fold(0, |n, p| n * 1000 + p.parse::<u32>().unwrap_or(0))
}

/// Untouched for longer, and with nothing filling the screen, nobody is using it.
const IN_HAND: Duration = Duration::from_secs(5 * 60);

/// What Okiddo shows about this PC. Each "true" is something a Windows program always may; there
/// is no place, so nothing is said about it.
fn facts(at: i64) -> Value {
    let used = okiddo_windows::power::untouched().map(|idle| {
        // A game played with a controller touches neither keys nor mouse.
        let in_hand =
            okiddo_windows::front::now().is_some() && (idle < IN_HAND || okiddo_windows::power::screen_is_filled());
        if in_hand {
            at
        } else {
            at - i64::try_from(idle.as_millis()).unwrap_or(0)
        }
    });
    json!({
        "deviceKind": "computer",
        "accessibility": true, "usageAccess": true, "notifications": true, "batteryUnrestricted": true,
        "fullScreenAlarm": true, "storageAccess": true,
        "startsOnBoot": std::env::var_os(KEPT_BY).is_some(),
        "lastUsedMillis": used,
        "reportedAtMillis": at,
    })
}

fn now_or(at: Value) -> i64 {
    at.as_i64().unwrap_or_else(|| {
        std::time::SystemTime::now()
            .duration_since(std::time::UNIX_EPOCH)
            .map_or(0, |d| d.as_millis() as i64)
    })
}
