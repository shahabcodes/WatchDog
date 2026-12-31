//! Restrictions added on one of the child's own devices (`ChildLock.kt`). They only make things
//! stricter, and only a parent can remove one.

use crate::focus::{Focus, FocusWindow};
use crate::moment::MINUTES_PER_DAY;
use crate::rules::{AppRule, TimeWindow};
use std::collections::BTreeMap;

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum LockKind {
    AppBlock,
    AppLimit(u32),
    AppHours(TimeWindow),
    AppAllowedHours(TimeWindow),
    AppSupervise(u32),
    /// `true` is shown as School.
    QuietTime(TimeWindow, bool),
    /// Something a PC doesn't have, such as a floating player. Kept so it can be listed.
    Other(String),
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Lock {
    pub id: String,
    pub kind: LockKind,
    pub app: String,
    pub label: String,
    pub created_at: i64,
}

pub fn apply_to_rules(rules: Vec<AppRule>, locks: &[Lock]) -> BTreeMap<String, AppRule> {
    let mut by_app: BTreeMap<String, AppRule> = rules.into_iter().map(|r| (r.app.clone(), r)).collect();
    for lock in locks.iter().filter(|l| !l.app.trim().is_empty()) {
        if matches!(lock.kind, LockKind::QuietTime(..) | LockKind::Other(_)) {
            continue;
        }
        let rule = by_app.entry(lock.app.clone()).or_insert_with(|| AppRule {
            app: lock.app.clone(),
            ..Default::default()
        });
        if rule.label.trim().is_empty() {
            rule.label.clone_from(&lock.label);
        }
        match &lock.kind {
            LockKind::AppBlock => rule.blocked = true,
            LockKind::AppLimit(m) if *m > 0 => {
                rule.daily_limit_minutes = Some(rule.daily_limit_minutes.map_or(*m, |old| old.min(*m)));
            }
            LockKind::AppHours(w) => rule.locked_hours.push(w.clone()),
            LockKind::AppAllowedHours(w) => rule.locked_allowed_hours.push(w.clone()),
            LockKind::AppSupervise(s) if *s > 0 => {
                rule.watch_every_seconds = if rule.watch_every_seconds > 0 {
                    rule.watch_every_seconds.min(*s)
                } else {
                    *s
                };
            }
            _ => {}
        }
        // A new restriction ends extra time given before it, as a parent's change does.
        rule.updated_at = rule.updated_at.max(lock.created_at);
    }
    by_app
}

pub fn apply_to_focus(mut focus: Focus, locks: &[Lock]) -> Focus {
    for lock in locks {
        if let LockKind::QuietTime(window, school) = &lock.kind {
            let times = if *school {
                &mut focus.school_times
            } else {
                &mut focus.quiet_times
            };
            times.push(FocusWindow {
                enabled: true,
                start: window.start,
                end: window.end % MINUTES_PER_DAY,
                days: window.days.clone(),
                allowed: Default::default(),
                all_day: window.start == 0 && window.end == MINUTES_PER_DAY,
            });
        }
    }
    focus
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::focus::FocusKind;
    use crate::rules::tests::on;

    fn lock(kind: LockKind, app: &str) -> Lock {
        Lock {
            id: "1".into(),
            kind,
            app: app.into(),
            label: "Game".into(),
            created_at: 50,
        }
    }

    #[test]
    fn the_stricter_of_the_two_applies() {
        let rule = AppRule {
            app: "g".into(),
            daily_limit_minutes: Some(60),
            updated_at: 10,
            ..Default::default()
        };
        let out = apply_to_rules(
            vec![rule],
            &[lock(LockKind::AppLimit(30), "g"), lock(LockKind::AppLimit(90), "g")],
        );
        assert_eq!(out["g"].daily_limit_minutes, Some(30));
        assert_eq!(out["g"].updated_at, 50);
        assert!(apply_to_rules(vec![], &[lock(LockKind::AppBlock, "new")])["new"].blocked);
    }

    #[test]
    fn a_quiet_time_runs_beside_bedtime() {
        let window = TimeWindow {
            start: 600,
            end: 660,
            ..Default::default()
        };
        let focus = apply_to_focus(Focus::default(), &[lock(LockKind::QuietTime(window, false), "")]);
        assert_eq!(focus.active(&on(1, 630)), Some(FocusKind::Quiet));
        assert_eq!(focus.active(&on(1, 660)), None);
        let all_day = apply_to_focus(
            Focus::default(),
            &[lock(LockKind::QuietTime(TimeWindow::default(), true), "")],
        );
        assert_eq!(all_day.active(&on(1, 0)), Some(FocusKind::School));
    }
}
