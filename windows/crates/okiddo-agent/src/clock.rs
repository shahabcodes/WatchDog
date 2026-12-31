//! The time the rules go by (`TrustedClock.kt`): the server's, carried on by the PC's own count
//! since it started. Setting the Windows clock changes nothing.

const LOOKS_CHANGED: i64 = 5 * 60_000;
const ASK_AGAIN: i64 = 6 * 60 * 60_000;

#[derive(Debug, Clone, Copy, Default, PartialEq, Eq)]
pub struct Clock {
    /// (the server's time, the PC's count then)
    anchor: Option<(i64, i64)>,
    /// The latest time known to be true. Without the internet it is never earlier than this.
    floor: i64,
}

impl Clock {
    pub fn restore(floor: i64) -> Self {
        Self { anchor: None, floor }
    }

    pub fn heard(&mut self, server: i64, ticks: i64) {
        self.anchor = Some((server, ticks));
        self.floor = self.floor.max(server);
    }

    pub fn now(&mut self, windows: i64, ticks: i64) -> i64 {
        match self.anchor {
            Some((server, then)) => {
                let now = server + (ticks - then);
                self.floor = self.floor.max(now);
                now
            }
            None => windows.max(self.floor),
        }
    }

    pub fn floor(&self) -> i64 {
        self.floor
    }

    pub fn wants_time(&self, ticks: i64) -> bool {
        self.anchor.is_none_or(|(_, then)| ticks - then >= ASK_AGAIN)
    }

    /// False when someone set the Windows clock more than 5 minutes off.
    pub fn windows_ok(&self, windows: i64, ticks: i64) -> bool {
        self.anchor
            .is_none_or(|(server, then)| (windows - server - (ticks - then)).abs() <= LOOKS_CHANGED)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn setting_the_clock_back_gains_nothing() {
        let mut c = Clock::default();
        c.heard(10_000_000, 500);
        assert_eq!(c.now(1, 1_500), 10_001_000);
        assert!(!c.windows_ok(1, 1_500));
        let mut after_restart = Clock::restore(c.floor());
        assert_eq!(after_restart.now(1, 10), 10_001_000);
        assert_eq!(after_restart.now(20_000_000, 10), 20_000_000);
        assert!(after_restart.wants_time(10));
    }
}
