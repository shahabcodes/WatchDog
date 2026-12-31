//! What happens on the desktop: counts the app in front, warns, and closes what may not be open.

use crate::watching::Watching;
use okiddo_core::closing::{Closing, Step};
use okiddo_core::decide::{Inputs, Reason};
use okiddo_core::moment::Moment;
use okiddo_core::tally::{Tally, warning};
use okiddo_windows::screen::Shot;
use serde_json::{Value, json};
use std::collections::HashMap;

/// A program with a window on the desktop.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Seen {
    pub app: String,
    pub label: String,
    /// A part of Windows, or Okiddo: never closed or counted.
    pub essential: bool,
    pub pid: u32,
    pub window: isize,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum Notice {
    TimeLeft {
        label: String,
        minutes: u32,
    },
    Closed {
        app: String,
        label: String,
        reason: Reason,
    },
    /// A parent can see pictures of this app.
    Watched {
        label: String,
    },
    /// Something a parent did, as [crate::news] tells it.
    News(Value),
}

impl Notice {
    pub fn to_json(&self) -> Value {
        match self {
            Self::TimeLeft { label, minutes } => json!({"kind": "left", "label": label, "minutes": minutes}),
            Self::Closed { app, label, reason } => {
                json!({"kind": "closed", "app": app, "label": label, "reason": reason.name()})
            }
            Self::Watched { label } => json!({"kind": "watched", "label": label}),
            Self::News(v) => v.clone(),
        }
    }
}

/// The desktop, so the tests can use a made-up one.
pub trait Desktop {
    fn front(&self) -> Option<Seen>;
    fn open(&self, app: &Seen) -> bool;
    fn act(&self, app: &Seen, step: Step);
    fn tell(&self, notice: Notice);
    /// Pictures a window, or the whole screen: at most so wide, at most so many bytes.
    fn camera(&self) -> Camera;
}

pub type Camera = fn(Option<isize>, i32, usize) -> Option<Shot>;

/// A try at a closed app, for the parents' alert.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Attempt {
    pub app: String,
    pub label: String,
    pub reason: &'static str,
    pub tries: u32,
    pub at: i64,
}

const MINUTE: u64 = 60_000;
/// The parents hear about one app at most this often; tries in between are counted into the next.
const ATTEMPT_EVERY: i64 = 10 * 60_000;
const WHILE_CLOSING: u64 = 500;
/// With no window in front, the child may be on a desktop that says nothing by itself.
const WHILE_NOTHING: u64 = 5_000;

#[derive(Default)]
pub struct Brain {
    pub inputs: Inputs,
    pub tally: Tally,
    closing: HashMap<(u32, isize), (Seen, Closing)>,
    /// Time left when last looked, by app, for the warnings.
    left: HashMap<String, u64>,
    attempts: HashMap<String, (i64, u32)>,
    pub watching: Watching,
}

/// A new app is pictured this often until a parent decides, as on the phones.
const NEW_APP_EVERY: u32 = 60;

pub struct Checked {
    pub attempts: Vec<Attempt>,
    /// Look again after this many milliseconds, if nothing happens before.
    pub again_in: u64,
    /// Picture the screen now: this watched app is in front.
    pub shoot: Option<Seen>,
}

impl Brain {
    pub fn with(tally: Tally) -> Self {
        Self {
            tally,
            ..Self::default()
        }
    }

    /// [running] is how long the PC has been awake; [now] is trusted time in the child's zone.
    pub fn check(&mut self, desktop: &impl Desktop, now: &Moment, running: u64) -> Checked {
        let shown = desktop.front();
        let nothing = shown.is_none();
        let front = shown.filter(|p| !p.essential);
        self.tally
            .front(front.as_ref().map(|p| p.app.as_str()), &now.day_key(), running);
        // Rules by the clock change on the minute.
        let mut again_in = MINUTE - (now.millis.rem_euclid(MINUTE as i64) as u64);
        if nothing {
            again_in = again_in.min(WHILE_NOTHING);
        }
        let mut attempts = Vec::new();
        let mut closed = false;
        if let Some(p) = &front {
            let used = self.tally.minutes(&p.app);
            if let Some(reason) = self.inputs.decide(&p.app, false, used, now) {
                closed = true;
                attempts.extend(self.close(desktop, p, reason, now.millis, running));
            } else if let Some(left) = self.time_left(p, now) {
                if let Some(minutes) = self.warn(&p.app, left) {
                    desktop.tell(Notice::TimeLeft {
                        label: p.label.clone(),
                        minutes,
                    });
                }
                again_in = again_in.min(left.max(1));
            }
        }
        self.carry_on_closing(desktop, front.as_ref(), now, running);
        let watched = front
            .as_ref()
            .filter(|_| !closed)
            .map(|p| (p.app.as_str(), self.pictured_every(&p.app)));
        let watch = self
            .watching
            .look(watched.filter(|(_, every)| *every > 0), &now.day_key(), running);
        if let (true, Some(p)) = (watch.tell, &front) {
            desktop.tell(Notice::Watched { label: p.label.clone() });
        }
        again_in = again_in.min(watch.again_in.unwrap_or(u64::MAX)).max(1);
        if !self.closing.is_empty() {
            again_in = again_in.min(WHILE_CLOSING);
        }
        Checked {
            attempts,
            again_in,
            shoot: front.filter(|_| watch.shoot),
        }
    }

    /// Seconds between pictures of [app]; 0 when it isn't watched.
    pub fn pictured_every(&self, app: &str) -> u32 {
        let i = &self.inputs;
        match i.rules.get(app) {
            _ if !i.supervised => 0,
            Some(rule) => {
                if rule.watched() {
                    rule.watch_every_seconds
                } else {
                    0
                }
            }
            None => {
                if i.watch_new_apps && i.pending.contains(app) {
                    NEW_APP_EVERY
                } else {
                    0
                }
            }
        }
    }

    /// Milliseconds before [p] closes by its daily limit. Extra time given outlasts the limit.
    fn time_left(&self, p: &Seen, now: &Moment) -> Option<u64> {
        let rule = self.inputs.rules.get(&p.app)?;
        let limit = self.tally.left(&p.app, rule.daily_limit_minutes?);
        let extra = self.inputs.grants.app_until(&p.app, now.millis, rule.updated_at);
        Some(limit.max(extra.map_or(0, |until| (until - now.millis).max(0) as u64)))
    }

    fn warn(&mut self, app: &str, left: u64) -> Option<u32> {
        // The first look is not a moment that passed, but the child should know if little is left.
        let before = self.left.insert(app.into(), left).unwrap_or(left.saturating_add(1));
        warning(before, left)
    }

    fn close(&mut self, desktop: &impl Desktop, p: &Seen, reason: Reason, now: i64, running: u64) -> Option<Attempt> {
        let key = (p.pid, p.window);
        if self.closing.contains_key(&key) {
            return None;
        }
        let (closing, step) = Closing::start(running);
        self.closing.insert(key, (p.clone(), closing));
        desktop.act(p, step);
        desktop.tell(Notice::Closed {
            app: p.app.clone(),
            label: p.label.clone(),
            reason,
        });
        let (sent, tries) = self.attempts.entry(p.app.clone()).or_insert((i64::MIN / 2, 0));
        *tries += 1;
        if now - *sent < ATTEMPT_EVERY {
            return None;
        }
        *sent = now;
        let tries = std::mem::take(tries);
        Some(Attempt {
            app: p.app.clone(),
            label: p.label.clone(),
            reason: reason.wire(),
            tries,
            at: now,
        })
    }

    fn carry_on_closing(&mut self, desktop: &impl Desktop, front: Option<&Seen>, now: &Moment, running: u64) {
        let (inputs, tally) = (&self.inputs, &self.tally);
        self.closing.retain(|_, (p, closing)| {
            // Gone, or a parent gave time meanwhile.
            if !desktop.open(p) || inputs.decide(&p.app, false, tally.minutes(&p.app), now).is_none() {
                return false;
            }
            let in_front = front.is_some_and(|f| (f.pid, f.window) == (p.pid, p.window));
            match closing.next(running, in_front) {
                Step::Wait | Step::Ask => {}
                step => desktop.act(p, step),
            }
            true
        });
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use okiddo_core::rules::AppRule;
    use std::cell::RefCell;

    #[derive(Default)]
    struct Made {
        front: RefCell<Option<Seen>>,
        steps: RefCell<Vec<Step>>,
        told: RefCell<Vec<Notice>>,
    }

    impl Desktop for Made {
        fn front(&self) -> Option<Seen> {
            self.front.borrow().clone()
        }
        fn open(&self, _: &Seen) -> bool {
            self.front.borrow().is_some()
        }
        fn act(&self, _: &Seen, step: Step) {
            self.steps.borrow_mut().push(step);
        }
        fn camera(&self) -> Camera {
            |_, _, _| None
        }
        fn tell(&self, notice: Notice) {
            self.told.borrow_mut().push(notice);
        }
    }

    fn game() -> Seen {
        Seen {
            app: "win.game".into(),
            label: "Game".into(),
            essential: false,
            pid: 1,
            window: 2,
        }
    }

    const START: i64 = 1_798_747_200_000;

    fn at(ms: u64) -> Moment {
        Moment::at(START + ms as i64, "UTC".parse().unwrap())
    }

    fn limited(minutes: u32) -> Brain {
        let rule = AppRule {
            app: "win.game".into(),
            daily_limit_minutes: Some(minutes),
            ..Default::default()
        };
        let mut brain = Brain::default();
        brain.inputs.supervised = true;
        brain.inputs.rules.insert(rule.app.clone(), rule);
        brain
    }

    /// Runs as the agent does: looks, then sleeps as long as it was told.
    fn run(brain: &mut Brain, desktop: &Made, from: u64, to: u64) -> (Vec<Attempt>, u32) {
        let (mut t, mut looks, mut attempts) = (from, 0, vec![]);
        while t <= to {
            let c = brain.check(desktop, &at(t), t);
            attempts.extend(c.attempts);
            t += c.again_in;
            looks += 1;
        }
        (attempts, looks)
    }

    #[test]
    fn it_warns_then_closes_when_the_time_is_up() {
        let (mut brain, desktop) = (limited(20), Made::default());
        *desktop.front.borrow_mut() = Some(game());
        let (attempts, looks) = run(&mut brain, &desktop, 0, 20 * MINUTE - 1);
        assert!(attempts.is_empty() && desktop.steps.borrow().is_empty());
        assert!(looks <= 21, "it looked {looks} times in 20 minutes");
        let left = |m| Notice::TimeLeft {
            label: "Game".into(),
            minutes: m,
        };
        assert_eq!(*desktop.told.borrow(), [left(15), left(5), left(1)]);
        let (attempts, _) = run(&mut brain, &desktop, 20 * MINUTE, 20 * MINUTE + 31_000);
        assert_eq!((attempts.len(), attempts[0].reason, attempts[0].tries), (1, "LIMIT", 1));
        let steps = desktop.steps.borrow();
        assert_eq!((steps[0], *steps.last().unwrap()), (Step::Ask, Step::End));
    }

    #[test]
    fn tries_in_between_are_counted_into_the_next_alert() {
        let (mut brain, desktop) = (limited(0), Made::default());
        let mut told = vec![];
        for i in 0..4 {
            let t = i * 4 * MINUTE;
            *desktop.front.borrow_mut() = Some(Seen {
                pid: i as u32,
                ..game()
            });
            told.extend(brain.check(&desktop, &at(t), t).attempts);
            *desktop.front.borrow_mut() = None;
            brain.check(&desktop, &at(t + 1), t + 1);
        }
        assert_eq!(told.iter().map(|a| a.tries).collect::<Vec<_>>(), [1, 3]);
    }

    #[test]
    fn time_given_while_it_closes_stops_the_closing() {
        let (mut brain, desktop) = (limited(0), Made::default());
        *desktop.front.borrow_mut() = Some(game());
        brain.check(&desktop, &at(0), 0);
        brain.inputs.rules.clear();
        run(&mut brain, &desktop, 500, 60_000);
        assert_eq!(*desktop.steps.borrow(), [Step::Ask]);
    }
}
