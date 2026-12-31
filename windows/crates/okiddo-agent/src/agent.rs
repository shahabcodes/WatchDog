//! The loop: something happens on the desktop or a parent changes something, and the rules are
//! looked at again. In between it sleeps.

use crate::brain::{Brain, Desktop};
use crate::clock::Clock;
use crate::sealed::{Copy, Reader};
use crate::uploads::{Job, Keys};
use okiddo_core::grants::GRANT_REQUESTS;
use okiddo_core::moment::Moment;
use okiddo_core::tally::Tally;
use okiddo_link::listen::{Event, Watch};
use okiddo_link::store::Doc;
use okiddo_windows::{program, vault};
use serde_json::{Map, Value, json};
use std::collections::BTreeMap;
use std::path::PathBuf;
use std::time::Duration;
use tokio::sync::{mpsc, watch};

const SAVE_EVERY: u64 = 60_000;
/// Several rules sent at once arrive together, so they are read once.
const SETTLE: Duration = Duration::from_millis(20);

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

pub struct Agent<D> {
    child: String,
    file: PathBuf,
    desktop: D,
    copy: Copy,
    reader: Reader,
    brain: Brain,
    clock: Clock,
    jobs: mpsc::UnboundedSender<Job>,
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
    pub fn open(child: &str, file: PathBuf, desktop: D, jobs: mpsc::UnboundedSender<Job>) -> std::io::Result<Self> {
        let kept: Value = vault::load(&file)?
            .and_then(|b| serde_json::from_slice(&b).ok())
            .unwrap_or_default();
        let millis = serde_json::from_value(kept["millis"].clone()).unwrap_or_default();
        let tally = Tally::restore(kept["day"].as_str().unwrap_or_default(), millis);
        Ok(Self {
            child: child.into(),
            file,
            desktop,
            copy: Copy::from_json(&kept["copy"]),
            reader: Reader::default(),
            brain: Brain::with(tally),
            clock: Clock::restore(kept["floor"].as_i64().unwrap_or(0)),
            jobs,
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
        checked.again_in
    }

    fn heard(&mut self, event: Event) {
        let Event::Docs { watch, docs } = event else { return };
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
            3 => self.copy.asks = docs,
            4 => self.copy.locks = docs,
            5 => self.copy.pending = docs,
            6 if !docs.is_empty() => {
                let _ = self
                    .jobs
                    .send(Job::Resync(docs.into_iter().map(|d: Doc| d.id).collect()));
            }
            _ => {}
        }
    }

    fn read_rules(&mut self, keys: &mut watch::Receiver<Keys>) {
        let ring = keys.borrow_and_update().ring.clone();
        self.brain.inputs = self.reader.inputs(ring.keys(), &self.child, &self.copy);
    }

    /// A full disk must not stop the rules, so a failure is left for the next minute.
    fn save(&self) {
        let kept = json!({
            "day": self.brain.tally.day(),
            "millis": self.brain.tally.millis(),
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
