//! The JSON inside sealed documents, in the phones' own field names.

use crate::focus::{Focus, FocusWindow};
use crate::locks::{Lock, LockKind};
use crate::moment::{Days, MINUTES_PER_DAY, every_day};
use crate::rules::{AppRule, TimeWindow};
use serde_json::{Value, json};
use std::collections::BTreeMap;

fn int(v: &Value, key: &str, default: i64) -> i64 {
    let v = &v[key];
    v.as_i64().or_else(|| v.as_f64().map(|f| f as i64)).unwrap_or(default)
}

fn count(v: &Value, key: &str) -> u32 {
    int(v, key, 0).clamp(0, i64::from(u32::MAX)) as u32
}

fn text(v: &Value, key: &str) -> String {
    v[key].as_str().unwrap_or_default().to_string()
}

fn flag(v: &Value, key: &str) -> bool {
    v[key].as_bool().unwrap_or(false)
}

fn minute(v: &Value, key: &str, default: u32) -> u32 {
    int(v, key, i64::from(default)).clamp(0, i64::from(MINUTES_PER_DAY)) as u32
}

/// None when the field is missing.
fn days(v: &Value) -> Option<Days> {
    Some(
        v.as_array()?
            .iter()
            .filter_map(Value::as_i64)
            .filter(|d| (1..=7).contains(d))
            .map(|d| d as u8)
            .collect(),
    )
}

/// `sha256(app)`, so the app's name is not in the path.
pub fn rule_doc_id(app: &str) -> String {
    crate::crypto::hex(&crate::crypto::sha256(app.as_bytes()))
}

pub fn app_rule(v: &Value, updated_at: i64) -> AppRule {
    let schedule = v["sch"].as_array().into_iter().flatten().map(|w| TimeWindow {
        start: minute(w, "s", 0),
        end: minute(w, "e", MINUTES_PER_DAY),
        days: days(&w["d"]).unwrap_or_else(every_day),
    });
    AppRule {
        app: text(v, "p"),
        label: text(v, "l"),
        daily_limit_minutes: u32::try_from(int(v, "dl", -1)).ok(),
        schedule: schedule.collect(),
        schedule_blocks: flag(v, "sb"),
        blocked: flag(v, "b"),
        updated_at,
        watch_every_seconds: count(v, "w"),
        ..Default::default()
    }
}

/// The unsealed form, written before a parent's key is shared.
pub fn plain_app_rule(v: &Value, id: &str, updated_at: i64) -> AppRule {
    let schedule = v["schedule"].as_array().into_iter().flatten().map(|w| TimeWindow {
        start: minute(w, "startMinuteOfDay", 0),
        end: minute(w, "endMinuteOfDay", MINUTES_PER_DAY),
        days: days(&w["daysOfWeek"]).unwrap_or_else(every_day),
    });
    AppRule {
        app: v["packageName"].as_str().unwrap_or(id).to_string(),
        label: text(v, "appLabel"),
        daily_limit_minutes: v["dailyLimitMinutes"].as_i64().and_then(|m| u32::try_from(m).ok()),
        schedule: schedule.collect(),
        schedule_blocks: flag(v, "scheduleBlocks"),
        blocked: flag(v, "blocked"),
        updated_at,
        watch_every_seconds: count(v, "watchEverySeconds"),
        ..Default::default()
    }
}

/// Bedtime, school and "Close apps"; the sealed and the plain form have the same names.
pub fn focus(v: &Value) -> Focus {
    let base = Focus::default();
    Focus {
        bedtime: focus_window(&v["bedtime"], base.bedtime),
        school: focus_window(&v["school"], base.school),
        closed_until: int(v, "closedUntilMillis", 0),
        closed_since: int(v, "closedSinceMillis", 0),
        ..Focus::default()
    }
}

fn focus_window(v: &Value, base: FocusWindow) -> FocusWindow {
    if !v.is_object() {
        return base;
    }
    FocusWindow {
        enabled: flag(v, "enabled"),
        start: minute(v, "startMinute", base.start),
        end: minute(v, "endMinute", base.end),
        days: days(&v["days"]).filter(|d| !d.is_empty()).unwrap_or(base.days),
        allowed: v["allowedPackages"]
            .as_array()
            .into_iter()
            .flatten()
            .filter_map(|a| a.as_str().map(Into::into))
            .collect(),
        all_day: false,
    }
}

pub fn lock(id: &str, v: &Value, created_at: i64) -> Lock {
    let window = TimeWindow {
        start: minute(v, "start", 0).min(MINUTES_PER_DAY - 1),
        end: minute(v, "end", MINUTES_PER_DAY).max(1),
        days: days(&v["days"]).filter(|d| !d.is_empty()).unwrap_or_else(every_day),
    };
    let kind = match v["kind"].as_str().unwrap_or_default() {
        "APP_BLOCK" => LockKind::AppBlock,
        "APP_LIMIT" => LockKind::AppLimit(count(v, "dailyLimitMinutes")),
        "APP_HOURS" => LockKind::AppHours(window),
        "APP_ALLOWED_HOURS" => LockKind::AppAllowedHours(window),
        "APP_SUPERVISE" => LockKind::AppSupervise(count(v, "watchEverySeconds")),
        "QUIET_TIME" => LockKind::QuietTime(window, v["focusName"] == "SCHOOL"),
        other => LockKind::Other(other.to_string()),
    };
    Lock {
        id: id.to_string(),
        kind,
        app: text(v, "packageName"),
        label: text(v, "appLabel"),
        created_at,
    }
}

/// Minutes used today, by app.
pub fn usage(minutes: &BTreeMap<String, u32>) -> String {
    json!(minutes).to_string()
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct InstalledApp {
    pub app: String,
    pub label: String,
    /// A small PNG in base64, or empty.
    pub icon: String,
    pub installed_at: i64,
    pub preinstalled: bool,
}

pub fn inventory(apps: &[InstalledApp]) -> String {
    let list: Vec<Value> = apps
        .iter()
        .map(|a| json!({"p": a.app, "l": a.label, "i": a.icon, "t": a.installed_at, "sys": a.preinstalled}))
        .collect();
    Value::Array(list).to_string()
}

pub fn block_attempt(app: &str, label: &str, reason: &str, tries: u32) -> String {
    json!({"packageName": app, "label": label, "reason": reason, "count": tries}).to_string()
}

/// A website a browser on the PC looked up, and how often since the last report.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Site {
    pub host: String,
    pub browser: String,
    pub times: u32,
    /// When it was last looked up (ms).
    pub last_at: i64,
}

/// The recent sites, each tagged with its concern (proxy/anonymizer) when it has one,
/// so the phone can mark it without classifying names itself.
pub fn sites(recent: &[Site]) -> String {
    let list: Vec<Value> = recent
        .iter()
        .map(|s| {
            let mut o = json!({"h": s.host, "b": s.browser, "n": s.times, "t": s.last_at});
            if let Some(c) = crate::sites::concern(&s.host) {
                o["c"] = c.word().into();
            }
            o
        })
        .collect();
    Value::Array(list).to_string()
}

/// Host and browser of one flagged look-up, sealed on its own so the server (which
/// sees only the concern word) cannot read which site it was.
pub fn site_alarm(host: &str, browser: &str) -> String {
    json!({"h": host, "b": browser}).to_string()
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn a_rule_as_the_parent_seals_it() {
        let v = json!({"p": "win.game", "l": "Game", "dl": 30, "b": false, "w": 60, "sb": true,
            "sch": [{"s": 1320, "e": 420, "d": [1, 2]}], "nf": false, "ph": 1});
        let rule = app_rule(&v, 7);
        assert_eq!(
            (rule.app.as_str(), rule.daily_limit_minutes, rule.updated_at),
            ("win.game", Some(30), 7)
        );
        assert_eq!(rule.schedule[0].days, [1, 2].into());
        assert!(rule.schedule_blocks && rule.watched());
        assert_eq!(app_rule(&json!({"dl": -1}), 0).daily_limit_minutes, None);
    }

    #[test]
    fn missing_fields_fall_back_as_on_the_phones() {
        assert_eq!(focus(&json!({})), Focus::default());
        let f = focus(&json!({"bedtime": {"enabled": true, "startMinute": 1260, "days": []}, "closedUntilMillis": 9}));
        assert!(f.bedtime.enabled);
        assert_eq!((f.bedtime.end, f.bedtime.days.len(), f.closed_until), (420, 7, 9));
    }

    #[test]
    fn a_lock_this_version_does_not_know_is_kept_but_closes_nothing() {
        let l = lock("x", &json!({"kind": "APP_NEW_THING", "packageName": "win.game"}), 5);
        assert_eq!(l.kind, LockKind::Other("APP_NEW_THING".into()));
        assert!(crate::locks::apply_to_rules(vec![], &[l]).is_empty());
    }

    #[test]
    fn a_sites_report_tags_the_concerning_ones() {
        let recent = [
            Site {
                host: "youtube.com".into(),
                browser: "Chrome".into(),
                times: 9,
                last_at: 5,
            },
            Site {
                host: "proxy.orb".into(),
                browser: "Edge".into(),
                times: 1,
                last_at: 7,
            },
        ];
        let v: Value = serde_json::from_str(&sites(&recent)).unwrap();
        assert_eq!(v[0]["h"], "youtube.com");
        assert_eq!(v[0]["b"], "Chrome");
        assert_eq!(v[0]["n"], 9);
        assert!(v[0].get("c").is_none(), "an ordinary site carries no concern tag");
        assert_eq!(v[1]["c"], "proxy");
        let alarm: Value = serde_json::from_str(&site_alarm("proxy.orb", "Edge")).unwrap();
        assert_eq!(
            (alarm["h"].as_str(), alarm["b"].as_str()),
            (Some("proxy.orb"), Some("Edge"))
        );
    }

    #[test]
    fn the_rule_id_hides_the_name() {
        assert_eq!(
            rule_doc_id("abc"),
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
        );
    }
}
