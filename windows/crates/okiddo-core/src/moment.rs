//! A moment as the rules see it: the day and minute in the child's home time zone.

use chrono::{DateTime, Datelike, NaiveDate, Timelike, Utc};
use chrono_tz::Tz;
use std::collections::BTreeSet;

pub const MINUTES_PER_DAY: u32 = 24 * 60;

/// ISO day numbers, 1 = Monday to 7 = Sunday.
pub type Days = BTreeSet<u8>;

pub fn every_day() -> Days {
    (1..=7).collect()
}

pub fn weekdays() -> Days {
    (1..=5).collect()
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct Moment {
    pub millis: i64,
    pub date: NaiveDate,
    /// 0 to 1439.
    pub minute: u32,
    /// 1 = Monday to 7 = Sunday.
    pub weekday: u8,
}

impl Moment {
    pub fn at(millis: i64, zone: Tz) -> Self {
        let local = DateTime::<Utc>::from_timestamp_millis(millis)
            .unwrap_or_default()
            .with_timezone(&zone);
        Self {
            millis,
            date: local.date_naive(),
            minute: local.hour() * 60 + local.minute(),
            weekday: local.weekday().number_from_monday() as u8,
        }
    }

    /// The wall clock [minutes] from now, for looking ahead at set hours.
    pub fn later(&self, minutes: u32) -> Self {
        let total = self.minute + minutes;
        let days = total / MINUTES_PER_DAY;
        Self {
            millis: self.millis + i64::from(minutes) * 60_000,
            date: self.date + chrono::Days::new(days.into()),
            minute: total % MINUTES_PER_DAY,
            weekday: ((u32::from(self.weekday) - 1 + days) % 7) as u8 + 1,
        }
    }

    /// The name of the day's usage document.
    pub fn day_key(&self) -> String {
        self.date.format("%Y-%m-%d").to_string()
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn the_home_zone_decides_the_day() {
        // 31 December 2026, 20:00 UTC: already Friday in Kolkata.
        let millis = 1_798_747_200_000;
        let home = Moment::at(millis, chrono_tz::Asia::Kolkata);
        assert_eq!(
            (home.day_key().as_str(), home.minute, home.weekday),
            ("2027-01-01", 90, 5)
        );
        let utc = Moment::at(millis, chrono_tz::UTC);
        assert_eq!(
            (utc.day_key().as_str(), utc.minute, utc.weekday),
            ("2026-12-31", 1200, 4)
        );
    }
}
