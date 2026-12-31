//! How an app that may not be open is closed: asked first, so it can save, then put away, and
//! only ended when it refuses.

const PUT_AWAY_AFTER: u64 = 5_000;
const END_AFTER: u64 = 30_000;

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum Step {
    /// As if the child pressed the X.
    Ask,
    /// Out of sight, still running.
    PutAway,
    End,
    /// Nothing more for now.
    Wait,
}

/// One program being closed.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct Closing {
    asked_at: u64,
    put_away: bool,
}

impl Closing {
    /// The first step is always [Step::Ask].
    pub fn start(running: u64) -> (Self, Step) {
        (
            Self {
                asked_at: running,
                put_away: false,
            },
            Step::Ask,
        )
    }

    /// The program is still there at [running]; [in_front] when the child can use it.
    pub fn next(&mut self, running: u64, in_front: bool) -> Step {
        let waited = running.saturating_sub(self.asked_at);
        if waited >= END_AFTER {
            Step::End
        } else if waited >= PUT_AWAY_AFTER && (in_front || !self.put_away) {
            self.put_away = true;
            Step::PutAway
        } else {
            Step::Wait
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn it_is_asked_then_put_away_then_ended() {
        let (mut c, first) = Closing::start(1_000);
        assert_eq!(first, Step::Ask);
        assert_eq!(c.next(2_000, true), Step::Wait);
        assert_eq!(c.next(6_000, true), Step::PutAway);
        assert_eq!(c.next(7_000, false), Step::Wait);
        assert_eq!(c.next(8_000, true), Step::PutAway);
        assert_eq!(c.next(31_000, false), Step::End);
    }
}
