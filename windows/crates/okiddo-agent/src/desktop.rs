//! The real desktop.

use crate::brain::{Camera, Desktop, Notice, Seen};
use crate::known::{Known, lock};
use okiddo_core::closing::Step;
use okiddo_windows::front;
use okiddo_windows::program::{FileMark, Program, file_mark};
use okiddo_windows::screen;
use std::collections::HashMap;
use std::sync::mpsc::channel;
use std::sync::{Arc, Mutex};
use std::time::Duration;

/// Programs seen lately are remembered up to this many, so their names aren't read again.
const REMEMBER: usize = 64;

/// Whoever made the program can keep its file from being read. The rules don't wait for that.
const READS_WITHIN: Duration = Duration::from_secs(3);

/// Whether it is a part of Windows, what it is called, and its file. One that can't be read is
/// known by its file name, and counts as new.
fn read(p: &Program) -> (bool, String, Option<FileMark>) {
    let (out, answer) = channel();
    let asked = p.clone();
    let reads = move || drop(out.send((asked.essential(), asked.label(), file_mark(&asked.path))));
    let _ = std::thread::Builder::new().name("read".into()).spawn(reads);
    answer.recv_timeout(READS_WITHIN).unwrap_or_else(|_| {
        let name = p.path.file_stem().unwrap_or_default().to_string_lossy();
        (false, name.into(), None)
    })
}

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
        front::back_to_the_desktop();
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
        let (essential, label, mark) = read(&p);
        let essential = ours || essential;
        let app = if essential {
            p.app()
        } else {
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
