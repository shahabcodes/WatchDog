//! Keeps the two programs running while the child is signed in. It sleeps until one of them stops,
//! someone signs in or out, or Windows stops the service: it costs nothing in between.

use std::io;
use std::os::windows::io::{AsRawHandle, OwnedHandle};
use std::time::{Duration, Instant};
use windows::Win32::Foundation::{HANDLE, WAIT_OBJECT_0};
use windows::Win32::System::Threading::{INFINITE, TerminateProcess, WaitForMultipleObjects};

/// One that ran this long is started again at once.
const STEADY: Duration = Duration::from_secs(60);
const FIRST_WAIT: Duration = Duration::from_millis(250);
/// The rules must be back soon, however often the program stops.
const LONGEST_WAIT: Duration = Duration::from_secs(10);
/// Also looks this often, in case Windows didn't say that someone signed in.
const LOOK_AGAIN: Duration = Duration::from_secs(60);

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum Part {
    /// Keeps the rules.
    Agent,
    /// What the child sees.
    Window,
}

pub trait Host {
    /// Where the child is signed in, if they are.
    fn session(&self) -> Option<u32>;
    fn start(&self, part: Part, session: u32) -> io::Result<OwnedHandle>;
    /// Called on every look; says when it wants the next one.
    fn chores(&mut self, _session: Option<u32>) -> Duration {
        LOOK_AGAIN
    }
}

struct Slot {
    part: Part,
    program: Option<OwnedHandle>,
    started: Instant,
    due: Instant,
    wait: Duration,
}

fn raw(h: &OwnedHandle) -> HANDLE {
    HANDLE(h.as_raw_handle())
}

fn wait_for(all: &[HANDLE], limit: u32) -> Option<usize> {
    let woke = unsafe { WaitForMultipleObjects(all, false, limit) };
    let at = woke.0.wrapping_sub(WAIT_OBJECT_0.0) as usize;
    (at < all.len()).then_some(at)
}

impl Slot {
    fn new(part: Part) -> Self {
        let now = Instant::now();
        Self {
            part,
            program: None,
            started: now,
            due: now,
            wait: FIRST_WAIT,
        }
    }

    fn end(&mut self) {
        if let Some(p) = self.program.take() {
            let _ = unsafe { TerminateProcess(raw(&p), 0) };
            wait_for(&[raw(&p)], 5000);
        }
        *self = Self::new(self.part);
    }

    fn look(&mut self, host: &impl Host, session: u32) {
        if self.program.as_ref().is_some_and(|p| wait_for(&[raw(p)], 0).is_some()) {
            self.program = None;
            if self.started.elapsed() >= STEADY {
                self.wait = FIRST_WAIT;
            }
            self.put_off();
        }
        if self.program.is_none() && Instant::now() >= self.due {
            self.started = Instant::now();
            match host.start(self.part, session) {
                Ok(p) => self.program = Some(p),
                Err(_) => self.put_off(),
            }
        }
    }

    fn put_off(&mut self) {
        self.due = Instant::now() + self.wait;
        self.wait = (self.wait * 2).min(LONGEST_WAIT);
    }
}

/// Runs until [stop] is set. [wake] says that someone signed in or out.
pub fn keep(host: &mut impl Host, stop: HANDLE, wake: HANDLE) {
    let mut slots = [Slot::new(Part::Agent), Slot::new(Part::Window)];
    let mut at = None;
    loop {
        let session = host.session();
        if session != at {
            slots.iter_mut().for_each(Slot::end);
            at = session;
        }
        if let Some(session) = session {
            slots.iter_mut().for_each(|s| s.look(host, session));
        }
        let mut next = host.chores(session).min(LOOK_AGAIN);
        let mut all = vec![stop, wake];
        for s in &slots {
            match &s.program {
                Some(p) => all.push(raw(p)),
                None if session.is_some() => next = next.min(s.due.saturating_duration_since(Instant::now())),
                None => {}
            }
        }
        // A millisecond more, so that it is due when it wakes.
        let limit = u32::try_from(next.as_millis() + 1).unwrap_or(INFINITE);
        if wait_for(&all, limit) == Some(0) {
            break;
        }
    }
    slots.iter_mut().for_each(Slot::end);
}
