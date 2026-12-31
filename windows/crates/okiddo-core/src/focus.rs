//! Bedtime, school, quiet times and a parent's "Close apps" (`FocusSettings.kt`).

use crate::moment::{Days, Moment, every_day, weekdays};
use std::collections::BTreeSet;

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct FocusWindow {
    pub enabled: bool,
    pub start: u32,
    pub end: u32,
    pub days: Days,
    /// Apps that stay open while it is on.
    pub allowed: BTreeSet<String>,
    /// From midnight to midnight, which [start] and [end] alone can't say.
    pub all_day: bool,
}

impl FocusWindow {
    pub fn new(start: u32, end: u32, days: Days) -> Self {
        Self {
            enabled: false,
            start,
            end,
            days,
            allowed: BTreeSet::new(),
            all_day: false,
        }
    }

    /// As on the phones, the days count for the part after midnight too.
    pub fn active(&self, now: &Moment) -> bool {
        if !self.enabled || !self.days.contains(&now.weekday) {
            return false;
        }
        if self.all_day {
            true
        } else if self.start <= self.end {
            (self.start..self.end).contains(&now.minute)
        } else {
            now.minute >= self.start || now.minute < self.end
        }
    }
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Focus {
    pub bedtime: FocusWindow,
    pub school: FocusWindow,
    /// Added on the child's own devices.
    pub quiet_times: Vec<FocusWindow>,
    pub school_times: Vec<FocusWindow>,
    /// A parent closed every app until this time; 0 is not closed.
    pub closed_until: i64,
    pub closed_since: i64,
}

impl Default for Focus {
    fn default() -> Self {
        Self {
            bedtime: FocusWindow::new(21 * 60, 7 * 60, every_day()),
            school: FocusWindow::new(8 * 60, 15 * 60, weekdays()),
            quiet_times: Vec::new(),
            school_times: Vec::new(),
            closed_until: 0,
            closed_since: 0,
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum FocusKind {
    /// A parent's "Close apps".
    Closed,
    Bedtime,
    School,
    Quiet,
}

impl Focus {
    pub fn closed_at(&self, millis: i64) -> bool {
        self.closed_until > millis
    }

    /// What keeps apps closed now, in the order the phones look.
    pub fn active(&self, now: &Moment) -> Option<FocusKind> {
        if self.closed_at(now.millis) {
            Some(FocusKind::Closed)
        } else if self.bedtime.active(now) {
            Some(FocusKind::Bedtime)
        } else if self.school.active(now) || self.school_times.iter().any(|w| w.active(now)) {
            Some(FocusKind::School)
        } else if self.quiet_times.iter().any(|w| w.active(now)) {
            Some(FocusKind::Quiet)
        } else {
            None
        }
    }

    /// Whether a parent keeps [app] open in the window that is on. Nothing is kept open by "Close apps".
    pub fn allows(&self, app: &str, now: &Moment) -> bool {
        !self.closed_at(now.millis)
            && [&self.bedtime, &self.school]
                .iter()
                .any(|w| w.active(now) && w.allowed.contains(app))
    }
}
