//! When to picture the whole screen on a desktop or laptop: once in every interval (five minutes by
//! default) while the PC is in use. A parent turns it off or changes the interval from the parent app;
//! it is on by default. Unlike [crate::watching], this is not about one app — it is the device itself.

/// The default interval between device screenshots, in minutes, when a parent has set none.
pub const DEFAULT_EVERY_MINUTES: u64 = 5;

#[derive(Default)]
pub struct DeskShots {
    /// The next moment (PC-awake millis) a shot is due; None until the first look sets it.
    next: Option<u64>,
}

pub struct Now {
    /// Take a picture of the whole screen now.
    pub shoot: bool,
    /// Milliseconds until the next look, or None when the feature is off.
    pub again_in: Option<u64>,
}

impl DeskShots {
    /// [on] is whether a parent wants device screenshots; [every] is the interval in milliseconds;
    /// [in_use] is whether someone is at the PC right now; [running] is how long it has been awake.
    ///
    /// A tick falls every [every] milliseconds of awake time. At a tick a picture is taken only when
    /// the PC is in use, so an idle PC is never pictured; the schedule advances either way, so use
    /// that resumes after a quiet spell waits at most one interval for its first shot.
    pub fn look(&mut self, on: bool, every: u64, in_use: bool, running: u64) -> Now {
        if !on {
            self.next = None;
            return Now {
                shoot: false,
                again_in: None,
            };
        }
        let every = every.max(1);
        let next = *self.next.get_or_insert(running + every);
        if running < next {
            return Now {
                shoot: false,
                again_in: Some(next - running),
            };
        }
        // Skip past any ticks a long sleep stepped over, so it does not fire in a burst.
        let mut n = next;
        while n <= running {
            n += every;
        }
        self.next = Some(n);
        Now {
            shoot: in_use,
            again_in: Some(n - running),
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    const EVERY: u64 = 5 * 60_000;

    #[test]
    fn off_takes_nothing_and_asks_for_no_wake() {
        let mut d = DeskShots::default();
        let now = d.look(false, EVERY, true, 10 * EVERY);
        assert!(!now.shoot);
        assert_eq!(now.again_in, None);
    }

    #[test]
    fn about_one_shot_an_interval_while_in_use() {
        let (mut d, mut shots, mut t) = (DeskShots::default(), 0u32, 0u64);
        while t < 60 * 60_000 {
            let now = d.look(true, EVERY, true, t);
            shots += u32::from(now.shoot);
            t += now.again_in.unwrap();
        }
        // One per five-minute interval across an hour, give or take the first/last edge.
        assert!((11..=13).contains(&shots), "{shots}");
    }

    #[test]
    fn an_idle_pc_is_never_pictured_but_stays_on_schedule() {
        let mut d = DeskShots::default();
        // First tick is one interval in; nothing before it.
        assert!(!d.look(true, EVERY, true, 0).shoot);
        // Idle at the tick: no shot, but the schedule moved on.
        assert!(!d.look(true, EVERY, false, EVERY).shoot);
        // In use at the next tick: a shot.
        assert!(d.look(true, EVERY, true, 2 * EVERY).shoot);
    }

    #[test]
    fn a_long_sleep_does_not_fire_a_burst() {
        let mut d = DeskShots::default();
        d.look(true, EVERY, true, 0);
        // Jump an hour (the PC slept): at most one shot, and the next tick is in the future.
        let now = d.look(true, EVERY, true, 60 * 60_000);
        assert!(now.shoot);
        assert!(now.again_in.unwrap() > 0 && now.again_in.unwrap() <= EVERY);
    }
}
