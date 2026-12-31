//! One app's rule (`AppRule.kt`, `RuleEvaluator.kt`).

use crate::moment::{Days, MINUTES_PER_DAY, Moment, every_day};

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct TimeWindow {
    /// Inclusive, 0 to 1439.
    pub start: u32,
    /// Exclusive, 1 to 1440. Before [start] it runs past midnight.
    pub end: u32,
    pub days: Days,
}

impl Default for TimeWindow {
    fn default() -> Self {
        Self {
            start: 0,
            end: MINUTES_PER_DAY,
            days: every_day(),
        }
    }
}

impl TimeWindow {
    /// The part after midnight belongs to the day the window started on.
    pub fn contains(&self, now: &Moment) -> bool {
        let today = self.days.contains(&now.weekday);
        if self.start == self.end {
            return false;
        }
        if self.start < self.end {
            return today && (self.start..self.end).contains(&now.minute);
        }
        let yesterday = if now.weekday == 1 { 7 } else { now.weekday - 1 };
        (today && now.minute >= self.start) || (self.days.contains(&yesterday) && now.minute < self.end)
    }
}

#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct AppRule {
    pub app: String,
    pub label: String,
    pub daily_limit_minutes: Option<u32>,
    pub schedule: Vec<TimeWindow>,
    /// The schedule is blocked hours, not allowed hours.
    pub schedule_blocks: bool,
    pub blocked: bool,
    pub updated_at: i64,
    /// A screenshot at a random moment in every this many seconds of use; 0 is none.
    pub watch_every_seconds: u32,
    /// Hours added on the child's own devices; never sent back.
    pub locked_hours: Vec<TimeWindow>,
    pub locked_allowed_hours: Vec<TimeWindow>,
}

impl AppRule {
    pub fn watched(&self) -> bool {
        !self.blocked && self.watch_every_seconds > 0
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum RuleBlock {
    Blocked,
    /// Inside blocked hours.
    BlockedHours,
    /// Outside allowed hours.
    OutsideHours,
    Limit,
}

/// Why [rule] closes the app now, or None when it may be open.
pub fn evaluate(rule: &AppRule, used_minutes: u32, now: &Moment) -> Option<RuleBlock> {
    if rule.blocked {
        return Some(RuleBlock::Blocked);
    }
    hours(rule, now).or_else(|| {
        rule.daily_limit_minutes
            .filter(|&limit| used_minutes >= limit)
            .map(|_| RuleBlock::Limit)
    })
}

fn hours(rule: &AppRule, now: &Moment) -> Option<RuleBlock> {
    let inside = |w: &TimeWindow| w.contains(now);
    if rule.locked_hours.iter().any(inside) {
        Some(RuleBlock::BlockedHours)
    } else if !rule.locked_allowed_hours.iter().all(inside) {
        Some(RuleBlock::OutsideHours)
    } else if rule.schedule.is_empty() {
        None
    } else if rule.schedule_blocks {
        rule.schedule.iter().any(inside).then_some(RuleBlock::BlockedHours)
    } else {
        (!rule.schedule.iter().any(inside)).then_some(RuleBlock::OutsideHours)
    }
}

#[cfg(test)]
pub(crate) mod tests {
    use super::*;
    use chrono::NaiveDate;

    /// [weekday] 1 to 7 at [minute]; 4 January 2027 is a Monday.
    pub fn on(weekday: u8, minute: u32) -> Moment {
        let date = NaiveDate::from_ymd_opt(2027, 1, 3 + u32::from(weekday)).unwrap();
        Moment {
            millis: 1_000_000,
            date,
            minute,
            weekday,
        }
    }

    fn window(start: u32, end: u32, days: &[u8]) -> TimeWindow {
        TimeWindow {
            start,
            end,
            days: days.iter().copied().collect(),
        }
    }

    #[test]
    fn an_overnight_window_belongs_to_the_day_it_started() {
        let friday_night = window(22 * 60, 7 * 60, &[5]);
        assert!(friday_night.contains(&on(5, 23 * 60)));
        assert!(friday_night.contains(&on(6, 6 * 60)));
        assert!(!friday_night.contains(&on(5, 6 * 60)));
        assert!(!friday_night.contains(&on(6, 23 * 60)));
        let sunday_night = window(22 * 60, 7 * 60, &[7]);
        assert!(sunday_night.contains(&on(1, 60)));
        assert!(!window(60, 60, &[1]).contains(&on(1, 60)));
    }

    #[test]
    fn a_block_beats_everything_and_the_limit_is_reached_at_the_minute() {
        let mut rule = AppRule {
            daily_limit_minutes: Some(30),
            ..Default::default()
        };
        assert_eq!(evaluate(&rule, 29, &on(1, 600)), None);
        assert_eq!(evaluate(&rule, 30, &on(1, 600)), Some(RuleBlock::Limit));
        rule.blocked = true;
        assert_eq!(evaluate(&rule, 0, &on(1, 600)), Some(RuleBlock::Blocked));
        assert_eq!(
            evaluate(
                &AppRule {
                    daily_limit_minutes: Some(0),
                    ..Default::default()
                },
                0,
                &on(1, 1)
            ),
            Some(RuleBlock::Limit)
        );
    }

    #[test]
    fn hours_can_allow_or_block() {
        let mut rule = AppRule {
            schedule: vec![window(600, 700, &[1])],
            ..Default::default()
        };
        assert_eq!(evaluate(&rule, 0, &on(1, 650)), None);
        assert_eq!(evaluate(&rule, 0, &on(1, 700)), Some(RuleBlock::OutsideHours));
        rule.schedule_blocks = true;
        assert_eq!(evaluate(&rule, 0, &on(1, 650)), Some(RuleBlock::BlockedHours));
        assert_eq!(evaluate(&rule, 0, &on(2, 650)), None);
    }

    #[test]
    fn every_allowed_hours_lock_must_hold() {
        let rule = AppRule {
            locked_allowed_hours: vec![window(600, 720, &[1]), window(660, 800, &[1])],
            ..Default::default()
        };
        assert_eq!(evaluate(&rule, 0, &on(1, 700)), None);
        assert_eq!(evaluate(&rule, 0, &on(1, 610)), Some(RuleBlock::OutsideHours));
    }
}
