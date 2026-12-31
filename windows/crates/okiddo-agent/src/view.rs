//! What the child's window shows, as JSON: numbers and names only. The window has the words.

use crate::known::Known;
use crate::sealed::Copy;
use crate::uploads::Keys;
use okiddo_core::decide::{Inputs, Reason};
use okiddo_core::focus::{Focus, FocusWindow};
use okiddo_core::locks::{Lock, LockKind};
use okiddo_core::moment::Moment;
use okiddo_core::rules::{AppRule, RuleBlock, TimeWindow, evaluate};
use okiddo_core::tally::Tally;
use okiddo_link::store::Doc;
use serde_json::{Map, Value, json};

/// An ask from longer ago is no longer shown.
const ASK_SHOWN: i64 = 24 * 60 * 60_000;

pub struct Scene<'a> {
    pub copy: &'a Copy,
    pub inputs: &'a Inputs,
    pub locks: Vec<&'a Lock>,
    pub tally: &'a Tally,
    pub known: &'a Known,
    pub keys: &'a Keys,
    pub now: &'a Moment,
    /// None until the server or the disk said something.
    pub loaded: bool,
    pub online: bool,
}

fn focus_window(w: &FocusWindow) -> Value {
    json!({"on": w.enabled, "start": w.start, "end": w.end, "days": w.days, "allDay": w.all_day})
}

fn hours(list: &[TimeWindow]) -> Value {
    list.iter()
        .map(|w| json!({"start": w.start, "end": w.end, "days": w.days}))
        .collect()
}

/// The rest time that is on, and when it ends.
fn rest(focus: &Focus, now: &Moment, lifted: bool) -> Value {
    if focus.closed_at(now.millis) {
        return json!({"kind": "closed", "until": focus.closed_until});
    }
    let on = |w: &FocusWindow| w.active(now);
    let own = |list: &[FocusWindow]| list.iter().find(|w| on(w)).map(|w| w.end);
    let found = if lifted {
        None
    } else if on(&focus.school) {
        Some(("school", focus.school.end))
    } else if on(&focus.bedtime) {
        Some(("bedtime", focus.bedtime.end))
    } else {
        own(&focus.school_times)
            .map(|end| ("own_school", end))
            .or_else(|| own(&focus.quiet_times).map(|end| ("quiet", end)))
    };
    found.map_or(Value::Null, |(kind, end)| json!({"kind": kind, "end": end}))
}

/// The first minute without a rest time, after one that follows straight on another.
fn opens_at(focus: &Focus, now: &Moment) -> Option<u32> {
    const DAY: u32 = okiddo_core::moment::MINUTES_PER_DAY;
    focus.active(now)?;
    (1..=DAY).find_map(|ahead| {
        let minute = (now.minute + ahead) % DAY;
        let later = now.later(ahead);
        focus.active(&later).is_none().then_some(minute)
    })
}

fn rule_json(r: &AppRule) -> Value {
    json!({
        "limit": r.daily_limit_minutes, "blocked": r.blocked, "watch": r.watch_every_seconds,
        "schedule": hours(&r.schedule), "scheduleBlocks": r.schedule_blocks,
        "ownClosed": hours(&r.locked_hours), "ownOpen": hours(&r.locked_allowed_hours),
    })
}

fn lock_json(l: &Lock) -> Value {
    let (kind, minutes, window, school) = match &l.kind {
        LockKind::AppBlock => ("block", 0, None, false),
        LockKind::AppLimit(m) => ("limit", *m, None, false),
        LockKind::AppHours(w) => ("closed_hours", 0, Some(w), false),
        LockKind::AppAllowedHours(w) => ("open_hours", 0, Some(w), false),
        LockKind::AppSupervise(s) => ("watch", *s, None, false),
        LockKind::QuietTime(w, school) => ("quiet", 0, Some(w), *school),
        LockKind::Other(_) => ("other", 0, None, false),
    };
    let window = window.map(|w| json!({"start": w.start, "end": w.end, "days": w.days}));
    json!({"id": l.id, "kind": kind, "app": l.app, "label": l.label, "minutes": minutes, "window": window, "school": school})
}

impl Scene<'_> {
    pub fn to_json(&self) -> Value {
        let (inputs, now) = (self.inputs, self.now);
        let lifted = inputs.grants.focus_lifted(now.millis);
        let child = self.copy.child.as_ref().map(|c| &c.fields);
        let of_profile = |k: &str| child.map_or(Value::Null, |c| c["profile"][k].clone());
        let days: Map<String, Value> = self
            .tally
            .before
            .iter()
            .map(|(d, m)| (d.clone(), (*m).into()))
            .collect();
        json!({
            "loaded": self.loaded, "online": self.online, "supervised": inputs.supervised,
            "name": of_profile("name"), "character": of_profile("character"), "colour": of_profile("colour"),
            "now": now.millis, "minute": now.minute, "weekday": now.weekday, "day": now.day_key(),
            "total": self.tally.report().values().sum::<u32>(),
            "before": days,
            "apps": self.apps(),
            "installed": self.installed(),
            "rest": rest(&inputs.focus, now, lifted),
            "opensAt": opens_at(&inputs.focus, now),
            "liftedUntil": if lifted { inputs.grants.focus_until() } else { 0 },
            "bedtime": focus_window(&inputs.focus.bedtime), "school": focus_window(&inputs.focus.school),
            "ownSchool": inputs.focus.school_times.iter().map(focus_window).collect::<Vec<_>>(),
            "quiet": inputs.focus.quiet_times.iter().map(focus_window).collect::<Vec<_>>(),
            "newApps": if inputs.block_new_apps { "closed" } else if inputs.watch_new_apps { "watched" } else { "open" },
            "locks": self.locks.iter().map(|l| lock_json(l)).collect::<Vec<_>>(),
            "asks": self.asks(),
            "joining": people(&self.copy.joining, now.millis), "leaving": people(&self.copy.leaving, now.millis),
            "changedKeys": self.keys.waiting.iter().map(|(k, m)| json!({"key": k, "model": m})).collect::<Vec<_>>(),
            "ready": self.keys.ready,
        })
    }

    fn apps(&self) -> Value {
        let (inputs, now) = (self.inputs, self.now);
        let minutes = self.tally.report();
        let mut names: Vec<&String> = minutes
            .keys()
            .chain(inputs.rules.keys())
            .chain(&inputs.pending)
            .collect();
        names.sort();
        names.dedup();
        // Rules for a phone's apps say nothing here.
        let here = names.into_iter().filter(|a| a.starts_with("win."));
        let one = |app: &String| {
            let used = minutes.get(app).copied().unwrap_or(0);
            let rule = inputs.rules.get(app);
            let label = self.known.apps.get(app).map(|a| a.label.clone());
            let label = label.or_else(|| rule.map(|r| r.label.clone()).filter(|l| !l.is_empty()));
            let reason = inputs.decide(app, false, used, now);
            let by_rule = rule.and_then(|r| evaluate(r, used, now));
            let hours = matches!(by_rule, Some(RuleBlock::BlockedHours | RuleBlock::OutsideHours));
            let let_through = inputs
                .grants
                .app_until(app, now.millis, rule.map_or(0, |r| r.updated_at));
            json!({
                "app": app, "label": label.unwrap_or_else(|| app.trim_start_matches("win.").into()), "minutes": used,
                "rule": rule.map(rule_json), "closed": reason.map(Reason::name), "closedByHours": hours,
                "allowedUntil": let_through.unwrap_or(0), "isNew": inputs.pending.contains(app),
            })
        };
        here.map(one).collect()
    }

    /// What a rule of their own can be about.
    fn installed(&self) -> Value {
        let all = self.known.apps.iter().filter(|(_, a)| a.listed);
        all.map(|(app, a)| json!([app, a.label])).collect()
    }

    fn asks(&self) -> Value {
        let recent = |d: &&Doc| {
            let at = |k: &str| d.fields[k].as_i64().unwrap_or(0);
            self.now.millis - at("createdAtMillis").max(at("respondedAtMillis")) < ASK_SHOWN
        };
        let one = |d: &Doc| {
            let f = &d.fields;
            json!({
                "id": d.id, "kind": f["kind"], "app": f["appPackage"], "label": f["appLabel"], "minutes": f["minutes"],
                "status": f["status"], "at": f["createdAtMillis"], "answeredAt": f["respondedAtMillis"],
            })
        };
        self.copy.asks.iter().filter(recent).map(one).collect()
    }
}

/// Parents waiting for an answer here.
fn people(docs: &[Doc], now: i64) -> Value {
    let one = |d: &Doc| json!({"id": d.id, "email": d.fields["email"], "by": d.fields["requestedByEmail"]});
    let expires = |d: &Doc| d.fields["expiresAt"].as_i64().unwrap_or(i64::MAX);
    docs.iter().filter(|d| expires(d) > now).map(one).collect()
}
