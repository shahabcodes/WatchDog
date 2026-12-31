//! When to picture a watched app: once at a random moment in every interval of use
//! (`WatchSchedule.kt`). The child is told when it starts.

use std::collections::HashMap;

const MIN_GAP: u64 = 5_000;
const TELL_EVERY: u64 = 10 * 60_000;
/// At most this many a day from one PC.
const A_DAY: u32 = 500;

#[derive(Default)]
pub struct Watching {
    visit: Option<Visit>,
    told: HashMap<String, u64>,
    pub day: String,
    pub count: u32,
}

struct Visit {
    app: String,
    slot: u64,
    shot_at: u64,
}

pub struct Now {
    pub shoot: bool,
    pub tell: bool,
    /// Milliseconds to the next shot.
    pub again_in: Option<u64>,
}

fn random(below: u64) -> u64 {
    let mut bytes = [0u8; 8];
    // Without random numbers it is simply the start of the interval.
    let _ = getrandom::fill(&mut bytes);
    u64::from_le_bytes(bytes) % below.max(1)
}

impl Watching {
    /// [watched] is the app in front and its interval in seconds, if it is watched.
    pub fn look(&mut self, watched: Option<(&str, u32)>, day: &str, running: u64) -> Now {
        let Some((app, every)) = watched else {
            self.visit = None;
            return Now {
                shoot: false,
                tell: false,
                again_in: None,
            };
        };
        let every = u64::from(every) * 1_000;
        if self.day != day {
            (self.day, self.count) = (day.into(), 0);
        }
        let mut tell = false;
        if self.visit.as_ref().is_none_or(|v| v.app != app) {
            self.visit = Some(Visit {
                app: app.into(),
                slot: running,
                shot_at: running + random(every),
            });
            tell = self.told.get(app).is_none_or(|at| running - at >= TELL_EVERY);
            if tell {
                self.told.insert(app.into(), running);
            }
        }
        let Some(v) = &mut self.visit else {
            return Now {
                shoot: false,
                tell,
                again_in: None,
            };
        };
        let due = running >= v.shot_at;
        if due {
            v.slot += every;
            if v.slot + every <= running {
                v.slot = running;
            }
            v.shot_at = (v.slot + random(every)).max(running + MIN_GAP);
        }
        let shoot = due && self.count < A_DAY;
        self.count += u32::from(shoot);
        Now {
            shoot,
            tell,
            again_in: Some(v.shot_at - running),
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn about_one_shot_in_every_interval() {
        let (mut w, mut shots, mut told, mut t) = (Watching::default(), 0, 0, 0);
        while t < 60 * 60_000 {
            let now = w.look(Some(("a", 60)), "d", t);
            shots += u32::from(now.shoot);
            told += u32::from(now.tell);
            t += now.again_in.unwrap();
        }
        assert!((58..=61).contains(&shots), "{shots}");
        assert_eq!(told, 1);
    }

    #[test]
    fn an_app_that_is_not_watched_is_never_pictured() {
        let mut w = Watching::default();
        assert!(!w.look(None, "d", 5).shoot);
        w.count = A_DAY;
        w.day = "d".into();
        for t in 0..200 {
            assert!(!w.look(Some(("a", 1)), "d", t * 1_000).shoot);
        }
    }
}
