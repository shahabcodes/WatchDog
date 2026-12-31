//! Today's time in each app. Only the app in front counts, as on the phones.

use std::collections::BTreeMap;

const MINUTE: u64 = 60_000;
const DAYS_BEFORE: usize = 6;

/// Kept on disk, so restarting the PC gives no time back.
#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct Tally {
    day: String,
    millis: BTreeMap<String, u64>,
    front: Option<(String, u64)>,
    /// The minutes of the days before, the last six.
    pub before: BTreeMap<String, u32>,
}

impl Tally {
    pub fn restore(day: &str, millis: BTreeMap<String, u64>) -> Self {
        Self {
            day: day.into(),
            millis,
            front: None,
            before: BTreeMap::new(),
        }
    }

    /// [app] is in front from [running] on; None is no app, or a locked screen. [running] is
    /// milliseconds the PC has been awake, which neither the clock nor sleep can change.
    pub fn front(&mut self, app: Option<&str>, day: &str, running: u64) {
        self.settle(day, running);
        self.front = app.map(|a| (a.to_string(), running));
    }

    /// Counts the app in front up to now. A new day starts from nothing. The dates only go
    /// forward, so a clock set back can't bring an earlier day's time again.
    pub fn settle(&mut self, day: &str, running: u64) {
        let span = self.front.as_mut().map(|(app, since)| {
            let ran = running.saturating_sub(*since);
            *since = running;
            (app.clone(), ran)
        });
        if day > self.day.as_str() {
            if !self.day.is_empty() {
                self.before
                    .insert(std::mem::take(&mut self.day), self.report().values().sum());
                while self.before.len() > DAYS_BEFORE {
                    self.before.pop_first();
                }
            }
            self.day = day.into();
            self.millis.clear();
        }
        if let Some((app, ran)) = span.filter(|(_, ran)| *ran > 0) {
            *self.millis.entry(app).or_default() += ran;
        }
    }

    pub fn day(&self) -> &str {
        &self.day
    }

    pub fn millis(&self) -> &BTreeMap<String, u64> {
        &self.millis
    }

    pub fn minutes(&self, app: &str) -> u32 {
        self.millis.get(app).map_or(0, |m| (m / MINUTE) as u32)
    }

    /// What the parents see: whole minutes, only apps with any.
    pub fn report(&self) -> BTreeMap<String, u32> {
        let whole = self.millis.iter().map(|(a, m)| (a.clone(), (m / MINUTE) as u32));
        whole.filter(|(_, m)| *m > 0).collect()
    }

    /// Milliseconds of use left in [app] before [limit] minutes.
    pub fn left(&self, app: &str, limit: u32) -> u64 {
        (u64::from(limit) * MINUTE).saturating_sub(self.millis.get(app).copied().unwrap_or(0))
    }
}

/// The child is told this many minutes before the time is up.
pub const WARN_AT: [u32; 3] = [15, 5, 1];

/// Which warning is due, going from [before] to [now] milliseconds left. One at a time, so a
/// PC that was busy doesn't show three at once.
pub fn warning(before: u64, now: u64) -> Option<u32> {
    WARN_AT.into_iter().rev().find(|&m| {
        let at = u64::from(m) * MINUTE;
        now <= at && before > at
    })
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn only_the_app_in_front_counts() {
        let mut t = Tally::default();
        t.front(Some("a"), "2027-01-04", 1_000);
        t.front(Some("b"), "2027-01-04", 61_000);
        t.front(None, "2027-01-04", 91_000);
        t.settle("2027-01-04", 900_000);
        assert_eq!(t.report(), BTreeMap::from([("a".into(), 1)]));
        assert_eq!(t.millis()["b"], 30_000);
        assert_eq!(t.left("a", 2), 60_000);
    }

    #[test]
    fn a_new_day_starts_from_nothing_and_an_old_one_never_returns() {
        let mut t = Tally::default();
        t.front(Some("a"), "2027-01-04", 0);
        t.settle("2027-01-04", 600_000);
        assert_eq!(t.minutes("a"), 10);
        t.settle("2027-01-03", 660_000);
        assert_eq!((t.day(), t.minutes("a")), ("2027-01-04", 11));
        t.settle("2027-01-05", 720_000);
        assert_eq!((t.day(), t.minutes("a")), ("2027-01-05", 1));
        assert_eq!(t.before, BTreeMap::from([("2027-01-04".into(), 11)]));
    }

    #[test]
    fn a_restart_keeps_the_time() {
        let mut t = Tally::restore("2027-01-04", BTreeMap::from([("a".into(), 120_000)]));
        t.front(Some("a"), "2027-01-04", 5);
        t.settle("2027-01-04", 60_005);
        assert_eq!(t.minutes("a"), 3);
    }

    #[test]
    fn each_warning_comes_once() {
        let m = |n: u64| n * MINUTE;
        assert_eq!(warning(m(16), m(15)), Some(15));
        assert_eq!(warning(m(15), m(14)), None);
        assert_eq!(warning(m(20), m(4)), Some(5));
        assert_eq!(warning(m(2), 10), Some(1));
        assert_eq!(warning(10, 0), None);
    }
}
