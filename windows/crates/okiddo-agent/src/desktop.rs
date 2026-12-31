//! The real desktop.

use crate::brain::{Camera, Desktop, Notice, Seen};
use crate::known::{Known, lock};
use okiddo_core::closing::Step;
use okiddo_windows::front;
use okiddo_windows::program::{Program, file_mark};
use okiddo_windows::screen;
use std::collections::HashMap;
use std::sync::{Arc, Mutex};

/// Programs seen lately are remembered up to this many, so their names aren't read again.
const REMEMBER: usize = 64;

pub struct Windows<F> {
    seen: Mutex<HashMap<(u32, isize), (Program, Seen)>>,
    known: Arc<Mutex<Known>>,
    tell: F,
}

impl<F: Fn(Notice)> Windows<F> {
    pub fn new(known: Arc<Mutex<Known>>, tell: F) -> Self {
        Self {
            seen: Mutex::new(HashMap::new()),
            known,
            tell,
        }
    }

    fn program(&self, app: &Seen) -> Option<Program> {
        self.seen
            .lock()
            .ok()?
            .get(&(app.pid, app.window))
            .map(|(p, _)| p.clone())
    }
}

impl<F: Fn(Notice)> Desktop for Windows<F> {
    fn front(&self) -> Option<Seen> {
        let p = front::now()?;
        let mut all = self.seen.lock().ok()?;
        let key = (p.pid, p.window);
        if let Some((known, seen)) = all.get(&key)
            && known.path == p.path
        {
            return Some(seen.clone());
        }
        // Okiddo's own windows are never closed.
        let ours =
            std::env::current_exe().is_ok_and(|me| me.parent() == p.path.parent() && p.app().starts_with("win.okiddo"));
        let (essential, label) = (ours || p.essential(), p.label());
        let app = if essential {
            p.app()
        } else {
            let mark = file_mark(&p.path);
            lock(&self.known).name(&p.path, &label, mark)
        };
        let seen = Seen {
            app,
            label,
            essential,
            pid: p.pid,
            window: p.window,
        };
        if all.len() >= REMEMBER {
            all.retain(|_, (p, _)| p.open());
        }
        all.insert(key, (p, seen.clone()));
        Some(seen)
    }

    fn open(&self, app: &Seen) -> bool {
        self.program(app).is_some_and(|p| p.open())
    }

    fn act(&self, app: &Seen, step: Step) {
        let Some(p) = self.program(app) else { return };
        match step {
            Step::Ask => p.ask_to_close(),
            Step::PutAway => p.put_away(),
            Step::End => drop(p.end()),
            Step::Wait => {}
        }
    }

    fn camera(&self) -> Camera {
        screen::grab
    }

    fn tell(&self, notice: Notice) {
        (self.tell)(notice);
    }
}
