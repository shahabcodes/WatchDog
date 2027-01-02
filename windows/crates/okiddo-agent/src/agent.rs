//! The loop: something happens on the desktop or a parent changes something, and the rules are
//! looked at again. In between it sleeps.

use crate::brain::{Brain, Desktop, Notice, Seen};
use crate::clock::Clock;
use crate::deskshots::{DEFAULT_EVERY_MINUTES, DeskShots};
use crate::known::{Known, lock};
use crate::news;
use crate::sealed::{Copy, Reader};
use crate::uploads::{Job, Keys};
use crate::view::Scene;
use okiddo_core::grants::GRANT_REQUESTS;
use okiddo_core::moment::Moment;
use okiddo_core::tally::Tally;
use okiddo_link::listen::{Event, Watch};
use okiddo_link::store::Doc;
use okiddo_windows::screen::Shot;
use okiddo_windows::{program, vault};
use serde_json::{Map, Value, json};
use std::collections::BTreeMap;
use std::path::PathBuf;
use std::sync::{Arc, Mutex};
use std::time::Duration;
use tokio::sync::{mpsc, watch};

const SAVE_EVERY: u64 = 60_000;
/// Several rules sent at once arrive together, so they are read once.
const SETTLE: Duration = Duration::from_millis(20);

/// As the phones: a request older than this is no longer answered, one right after another shares
/// the picture just taken.
const REQUEST_FRESH: i64 = 2 * 60_000;
const SAME_PICTURE: i64 = 3_000;
/// A picture must fit into one document when it is sealed.
const PICTURE_BYTES: usize = 600_000;
const ASKED_WIDTH: i32 = 1_000;
const WATCHED_WIDTH: i32 = 720;
const RING_FRESH: i64 = 10 * 60_000;

/// What [Agent::run] listens to, in this order.
pub fn watches(child: &str) -> Vec<Watch> {
    let me = format!("children/{child}");
    let all = |name: &str| Watch::Collection {
        path: format!("{me}/{name}"),
        newest_by: None,
    };
    vec![
        Watch::Document(me.clone()),
        all("appRules"),
        all("settings"),
        Watch::Collection {
            path: format!("{me}/requests"),
            newest_by: Some(("createdAtMillis".into(), GRANT_REQUESTS)),
        },
        all("childLocks"),
        all("pendingApps"),
        all("keyResync"),
        Watch::Document(format!("{me}/live/ring")),
        Watch::Document(format!("{me}/commands/screenshot")),
        all("parentRequests"),
        all("parentRemovals"),
    ]
}

pub struct Ears {
    pub server: mpsc::Receiver<Event>,
    /// The app in front may have changed.
    pub front: mpsc::Receiver<()>,
    /// The server's time, when it was asked for.
    pub time: mpsc::Receiver<i64>,
    pub keys: watch::Receiver<Keys>,
}

/// Where the agent's findings go.
pub struct Outlets {
    pub jobs: mpsc::UnboundedSender<Job>,
    /// What the window shows.
    pub state: watch::Sender<Value>,
    pub icons: watch::Sender<Value>,
}

pub struct Agent<D> {
    child: String,
    file: PathBuf,
    desktop: D,
    copy: Copy,
    reader: Reader,
    brain: Brain,
    clock: Clock,
    /// When to picture the whole screen, every few minutes while the PC is in use.
    desk_shots: DeskShots,
    jobs: mpsc::UnboundedSender<Job>,
    state: watch::Sender<Value>,
    icons: watch::Sender<Value>,
    known: Arc<Mutex<Known>>,
    known_file: PathBuf,
    keys: Option<Keys>,
    /// New apps the server doesn't list yet.
    unlisted: Vec<String>,
    online: bool,
    /// The server spoke, or the last run left its rules: there is something true to show.
    loaded: bool,
    /// The rules were read once, so a difference is news.
    settled: bool,
    last_request: i64,
    rung: i64,
    saved_at: u64,
    reported: BTreeMap<String, u32>,
    /// The zone Windows was in when Okiddo first ran, until a parent sets one.
    first_zone: String,
}

fn windows_millis() -> i64 {
    std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .map_or(0, |d| d.as_millis() as i64)
}

fn windows_zone() -> String {
    iana_time_zone::get_timezone().unwrap_or_else(|_| "UTC".into())
}

impl<D: Desktop> Agent<D> {
    /// Carries on from [file], or starts afresh when there is none.
    pub fn open(
        child: &str,
        file: PathBuf,
        desktop: D,
        known: Arc<Mutex<Known>>,
        out: Outlets,
    ) -> std::io::Result<Self> {
        // Damaged beyond its spare copy: the rules come from the server again.
        let kept: Value = vault::load(&file)
            .unwrap_or_default()
            .and_then(|b| serde_json::from_slice(&b).ok())
            .unwrap_or_default();
        let millis = serde_json::from_value(kept["millis"].clone()).unwrap_or_default();
        let mut tally = Tally::restore(kept["day"].as_str().unwrap_or_default(), millis);
        tally.before = serde_json::from_value(kept["before"].clone()).unwrap_or_default();
        let copy = Copy::from_json(&kept["copy"]);
        Ok(Self {
            child: child.into(),
            known_file: file.with_file_name("apps.bin"),
            file,
            desktop,
            loaded: copy.child.is_some(),
            settled: false,
            copy,
            known,
            keys: None,
            unlisted: Vec::new(),
            online: false,
            last_request: kept["request"].as_i64().unwrap_or(0),
            rung: kept["rung"].as_i64().unwrap_or(0),
            state: out.state,
            icons: out.icons,
            reader: Reader::default(),
            brain: Brain::with(tally),
            clock: Clock::restore(kept["floor"].as_i64().unwrap_or(0)),
            desk_shots: DeskShots::default(),
            jobs: out.jobs,
            saved_at: 0,
            reported: BTreeMap::new(),
            first_zone: kept["zone"].as_str().map_or_else(windows_zone, Into::into),
        })
    }

    pub async fn run(mut self, mut ears: Ears) {
        self.read_rules(&mut ears.keys);
        loop {
            let again_in = self.look();
            tokio::select! {
                event = ears.server.recv() => match event {
                    Some(event) => {
                        self.heard(event);
                        tokio::time::sleep(SETTLE).await;
                        while let Ok(more) = ears.server.try_recv() {
                            self.heard(more);
                        }
                        self.read_rules(&mut ears.keys);
                        self.save();
                    }
                    None => break,
                },
                front = ears.front.recv() => if front.is_none() { break } else { while ears.front.try_recv().is_ok() {} },
                Some(server) = ears.time.recv() => self.clock.heard(server, program::ticks()),
                Ok(()) = ears.keys.changed() => self.read_rules(&mut ears.keys),
                () = tokio::time::sleep(Duration::from_millis(again_in)) => {}
            }
        }
        self.look();
        self.save();
    }

    fn zone(&self) -> chrono_tz::Tz {
        let parents = self.copy.setting("timezone").and_then(|d| d.fields["zoneId"].as_str());
        parents
            .and_then(|z| z.parse().ok())
            .or_else(|| self.first_zone.parse().ok())
            .unwrap_or(chrono_tz::UTC)
    }

    fn look(&mut self) -> u64 {
        let (running, ticks, windows) = (program::running_millis(), program::ticks(), windows_millis());
        let now = Moment::at(self.clock.now(windows, ticks), self.zone());
        let checked = self.brain.check(&self.desktop, &now, running);
        self.note_apps(&now);
        if let Some(app) = checked.shoot {
            self.picture_watched(app, now.millis);
        }
        // The whole screen, every few minutes while the PC is in use (desktop/laptop only; on by default).
        let (on, every) = self.desk_shots_every();
        let desk = self.desk_shots.look(on, every, device_in_use(), running);
        if desk.shoot {
            self.picture_device(now.millis);
        }
        let again_in = checked.again_in.min(desk.again_in.unwrap_or(u64::MAX)).max(1);
        for attempt in checked.attempts {
            let _ = self.jobs.send(Job::Tried(attempt));
        }
        let minutes = self.brain.tally.report();
        if minutes != self.reported {
            self.reported.clone_from(&minutes);
            let _ = self.jobs.send(Job::Usage {
                day: now.day_key(),
                minutes,
                at: now.millis,
            });
        }
        let guard = json!({"clockOk": self.clock.windows_ok(windows, ticks), "tz": windows_zone(), "homeTz": self.zone().name()});
        let _ = self.jobs.send(Job::Guard(object(guard)));
        if running.saturating_sub(self.saved_at) >= SAVE_EVERY {
            self.saved_at = running;
            self.save();
        }
        self.show(&now);
        again_in
    }

    /// Whether device screenshots are on and how many milliseconds apart. A parent sets these in the
    /// `deskShots` setting; with none set they are on, every [DEFAULT_EVERY_MINUTES] minutes.
    fn desk_shots_every(&self) -> (bool, u64) {
        let doc = self.copy.setting("deskShots");
        let on = doc.and_then(|d| d.fields["on"].as_bool()).unwrap_or(true);
        let minutes = doc
            .and_then(|d| d.fields["everyMinutes"].as_i64())
            .filter(|m| *m > 0)
            .map_or(DEFAULT_EVERY_MINUTES, |m| m as u64);
        (on, minutes * 60_000)
    }

    /// New programs: told to the parents, kept on disk, and closed at once if that is the rule.
    fn note_apps(&mut self, now: &Moment) {
        let mut known = lock(&self.known);
        if !known.changed {
            return;
        }
        known.changed = false;
        let reviewed = self.brain.inputs.block_new_apps || self.brain.inputs.watch_new_apps;
        for (app, a) in std::mem::take(&mut known.fresh) {
            if reviewed && self.brain.inputs.supervised {
                self.brain.inputs.pending.insert(app.clone());
                self.unlisted.push(app.clone());
                let _ = self.jobs.send(Job::NewApp {
                    app,
                    label: a.label,
                    at: now.millis,
                });
            }
        }
        let _ = self.jobs.send(Job::Apps {
            apps: known.inventory(),
            at: now.millis,
        });
        self.icons.send_replace(known.icons());
        if let Ok(kept) = serde_json::to_vec(&*known) {
            let _ = vault::save(&self.known_file, &kept);
        }
    }

    fn picture_watched(&self, app: Seen, at: i64) {
        let (camera, jobs) = (self.desktop.camera(), self.jobs.clone());
        tokio::task::spawn_blocking(move || {
            let jpeg = match camera(Some(app.window), WATCHED_WIDTH, PICTURE_BYTES) {
                Some(Shot::Jpeg(j)) => Some(j),
                Some(Shot::Hidden) => None,
                None => return,
            };
            let _ = jobs.send(Job::Watched {
                app: app.app,
                label: app.label,
                jpeg,
                at,
            });
        });
    }

    /// A regular picture of the whole screen, on the `deskShots` schedule.
    fn picture_device(&self, at: i64) {
        let (camera, jobs) = (self.desktop.camera(), self.jobs.clone());
        tokio::task::spawn_blocking(move || {
            let jpeg = match camera(None, ASKED_WIDTH, PICTURE_BYTES) {
                Some(Shot::Jpeg(j)) => Some(j),
                Some(Shot::Hidden) => None,
                None => return,
            };
            let _ = jobs.send(Job::Desk { jpeg, at });
        });
    }

    /// A parent pressed "See screen" in Okiddo.
    fn picture_asked(&mut self, asked: i64) {
        let now = self.now().millis;
        let last = self.last_request;
        self.last_request = asked.max(last);
        if asked <= last || now - asked >= REQUEST_FRESH || asked - last < SAME_PICTURE {
            return;
        }
        let (camera, jobs) = (self.desktop.camera(), self.jobs.clone());
        tokio::task::spawn_blocking(move || {
            let jpeg = match camera(None, ASKED_WIDTH, PICTURE_BYTES) {
                Some(Shot::Jpeg(j)) => Ok(j),
                Some(Shot::Hidden) => Err("hidden"),
                None => Err("capture failed"),
            };
            let _ = jobs.send(Job::Asked { jpeg, at: now });
        });
    }

    fn ring(&mut self, d: &Doc) {
        let (nonce, on) = (d.fields["nonce"].as_i64().unwrap_or(0), d.fields["active"] == true);
        if !on {
            self.desktop.tell(Notice::News(json!({"kind": "ring", "on": false})));
        } else if nonce > self.rung && self.now().millis - nonce < RING_FRESH {
            self.rung = nonce;
            let message = d.fields["message"].as_str().unwrap_or_default();
            self.desktop
                .tell(Notice::News(json!({"kind": "ring", "on": true, "message": message})));
        }
    }

    fn now(&mut self) -> Moment {
        Moment::at(self.clock.now(windows_millis(), program::ticks()), self.zone())
    }

    fn show(&self, now: &Moment) {
        let Some(keys) = &self.keys else { return };
        let scene = Scene {
            copy: &self.copy,
            inputs: &self.brain.inputs,
            locks: self.reader.locks(),
            tally: &self.brain.tally,
            known: &lock(&self.known),
            keys,
            now,
            loaded: self.loaded,
            online: self.online,
        };
        let new = scene.to_json();
        self.state.send_if_modified(|old| {
            let same = *old == new;
            *old = new;
            !same
        });
    }

    fn heard(&mut self, event: Event) {
        let (watch, docs) = match event {
            Event::Docs { watch, docs } => (watch, docs),
            Event::Online => {
                (self.online, self.loaded) = (true, true);
                return;
            }
            Event::Offline | Event::SignedOut => {
                self.online = false;
                return;
            }
            Event::Refused { .. } => return,
        };
        match watch {
            0 => {
                // An unlinked child has a document with no parents; one that is missing is a hiccup.
                if let Some(d) = docs.into_iter().next() {
                    self.copy.child = Some(d);
                    let _ = self.jobs.send(Job::Linked(self.copy.linked_parents()));
                }
            }
            1 => self.copy.rules = docs,
            2 => self.copy.settings = docs,
            3 => {
                if self.settled {
                    for told in news::of_asks(&self.copy.asks, &docs) {
                        self.desktop.tell(Notice::News(told));
                    }
                }
                self.copy.asks = docs;
            }
            4 => self.copy.locks = docs,
            5 => {
                self.unlisted.retain(|a| docs.iter().all(|d| d.id != *a));
                self.copy.pending = docs;
            }
            7 => docs.iter().for_each(|d| self.ring(d)),
            8 => {
                if let Some(asked) = docs.first().and_then(|d| d.fields["nonce"].as_i64()) {
                    self.picture_asked(asked);
                }
            }
            9 => {
                if docs.len() > self.copy.joining.len() {
                    self.desktop.tell(Notice::News(json!({"kind": "joining"})));
                }
                self.copy.joining = docs;
            }
            10 => self.copy.leaving = docs,
            6 if !docs.is_empty() => {
                let _ = self
                    .jobs
                    .send(Job::Resync(docs.into_iter().map(|d: Doc| d.id).collect()));
            }
            _ => {}
        }
    }

    fn read_rules(&mut self, keys: &mut watch::Receiver<Keys>) {
        let now_keys = keys.borrow_and_update().clone();
        let mut inputs = self.reader.inputs(now_keys.ring.keys(), &self.child, &self.copy);
        self.keys = Some(now_keys);
        inputs.pending.extend(self.unlisted.iter().cloned());
        let before = std::mem::replace(&mut self.brain.inputs, inputs);
        if self.settled {
            let now = self.now().millis;
            for told in news::of_rules(&before, &self.brain.inputs, now) {
                self.desktop.tell(Notice::News(told));
            }
        }
        // The first full answer may bring rules set long ago: those are not news.
        self.settled |= self.online && self.loaded;
    }

    /// A full disk must not stop the rules, so a failure is left for the next minute.
    fn save(&self) {
        let kept = json!({
            "day": self.brain.tally.day(),
            "millis": self.brain.tally.millis(),
            "before": self.brain.tally.before,
            "request": self.last_request,
            "rung": self.rung,
            "floor": self.clock.floor(),
            "zone": self.first_zone,
            "copy": self.copy.to_json(),
        });
        let _ = vault::save(&self.file, kept.to_string().as_bytes());
    }
}

fn object(v: Value) -> Map<String, Value> {
    if let Value::Object(o) = v { o } else { Map::new() }
}

/// Untouched for longer than this, with nothing filling the screen, means nobody is using the PC.
const IN_USE_IDLE: Duration = Duration::from_secs(5 * 60);

/// Whether someone is at the PC right now: a window is in front, and input was recent (or a game
/// fills the screen with no key or mouse, as [crate::uploads] judges it for "last used").
fn device_in_use() -> bool {
    okiddo_windows::front::now().is_some()
        && okiddo_windows::power::untouched()
            .is_none_or(|idle| idle < IN_USE_IDLE || okiddo_windows::power::screen_is_filled())
}
