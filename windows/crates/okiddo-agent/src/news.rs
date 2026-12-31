//! What a parent just did, for the child to hear about (`RuleChanges.kt`, `AskNews.kt`).

use okiddo_core::decide::Inputs;
use okiddo_core::rules::AppRule;
use okiddo_link::store::Doc;
use serde_json::{Value, json};
use std::collections::BTreeSet;

fn rest(r: &AppRule) -> impl PartialEq + use<> {
    (r.schedule.clone(), r.schedule_blocks, r.watch_every_seconds)
}

fn restricts(r: &&AppRule) -> bool {
    r.blocked || r.daily_limit_minutes.is_some() || rest(r) != rest(&AppRule::default())
}

fn change(before: Option<&AppRule>, after: Option<&AppRule>) -> Option<(&'static str, u32)> {
    let limit = |r: &AppRule| r.daily_limit_minutes;
    match (before.filter(restricts), after.filter(restricts)) {
        (None, None) => None,
        (Some(b), None) => Some((if b.blocked { "unblocked" } else { "removed" }, 0)),
        (None, Some(a)) if a.blocked => Some(("blocked", 0)),
        (None, Some(a)) => match limit(a) {
            Some(m) if rest(a) == rest(&AppRule::default()) => Some(("limit", m)),
            _ => Some(("rule", 0)),
        },
        (Some(b), Some(a)) if b.blocked != a.blocked => Some((if a.blocked { "blocked" } else { "unblocked" }, 0)),
        (Some(b), Some(a)) if limit(b) != limit(a) => Some(limit(a).map_or(("no_limit", 0), |m| ("limit", m))),
        (Some(b), Some(a)) => (rest(b) != rest(a)).then_some(("changed", 0)),
    }
}

/// The differences a parent made between two readings of the rules.
pub fn of_rules(old: &Inputs, new: &Inputs, now: i64) -> Vec<Value> {
    let mut out = Vec::new();
    if old.supervised && !new.supervised {
        return out;
    }
    let (was, is) = (old.focus.closed_until, new.focus.closed_until);
    if was != is && is > now {
        out.push(json!({"kind": "close_apps", "until": is}));
    } else if was != is && was > now {
        out.push(json!({"kind": "apps_back"}));
    }
    let apps: BTreeSet<&String> = old
        .rules
        .keys()
        .chain(new.rules.keys())
        .filter(|a| a.starts_with("win."))
        .collect();
    for app in apps {
        let (before, after) = (old.rules.get(app), new.rules.get(app));
        if let Some((what, minutes)) = change(before, after) {
            let label = after.or(before).map(|r| r.label.clone()).unwrap_or_default();
            out.push(json!({"kind": "rule", "what": what, "app": app, "label": label, "minutes": minutes}));
        }
    }
    if (&old.focus.bedtime, &old.focus.school) != (&new.focus.bedtime, &new.focus.school) {
        out.push(json!({"kind": "rest_times"}));
    }
    out
}

/// Asks that got their answer, and time given without being asked.
pub fn of_asks(old: &[Doc], new: &[Doc]) -> Vec<Value> {
    let status = |d: &Doc| d.fields["status"].as_str().unwrap_or_default().to_string();
    let answered = new.iter().filter(|d| status(d) != "PENDING");
    let fresh = answered.filter(|d| old.iter().find(|o| o.id == d.id).is_none_or(|o| status(o) == "PENDING"));
    fresh
        .map(|d| {
            let f = &d.fields;
            let asked = old.iter().any(|o| o.id == d.id);
            json!({
                "kind": "answer", "yes": status(d) == "APPROVED", "asked": asked, "ask": f["kind"],
                "app": f["appPackage"], "label": f["appLabel"], "minutes": f["minutes"],
            })
        })
        .collect()
}

#[cfg(test)]
mod tests {
    use super::*;

    fn with(limit: Option<u32>, blocked: bool) -> Inputs {
        let rule = AppRule {
            app: "win.a".into(),
            daily_limit_minutes: limit,
            blocked,
            ..Default::default()
        };
        Inputs {
            supervised: true,
            rules: [("win.a".to_string(), rule)].into(),
            ..Default::default()
        }
    }

    #[test]
    fn it_says_what_changed_and_nothing_else() {
        let what = |a: &Inputs, b: &Inputs| of_rules(a, b, 0).iter().map(|v| v["what"].clone()).collect::<Vec<_>>();
        assert_eq!(what(&with(None, false), &with(Some(30), false)), ["limit"]);
        assert_eq!(what(&with(Some(30), false), &with(None, false)), ["removed"]);
        assert_eq!(what(&with(None, true), &with(Some(5), false)), ["unblocked"]);
        assert!(what(&with(None, true), &with(None, true)).is_empty());
    }

    #[test]
    fn an_answer_is_told_once() {
        let ask = |s: &str| Doc {
            id: "1".into(),
            fields: json!({"status": s, "kind": "MORE_TIME", "minutes": 15}),
        };
        assert_eq!(of_asks(&[ask("PENDING")], &[ask("APPROVED")])[0]["yes"], true);
        assert!(of_asks(&[ask("APPROVED")], &[ask("APPROVED")]).is_empty());
        assert!(of_asks(&[], &[ask("PENDING")]).is_empty());
    }
}
