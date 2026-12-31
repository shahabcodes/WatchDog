//! The keeper with real programs in place of ours: what is ended comes back, and nothing is left
//! behind when the child signs out or the service stops.
#![allow(clippy::unwrap_used)]

use okiddo_guard::account::Together;
use okiddo_guard::keeper::{Host, Part, keep};
use std::io;
use std::os::windows::io::{AsRawHandle, OwnedHandle};
use std::process::{Command, Stdio};
use std::sync::atomic::{AtomicU32, Ordering};
use std::sync::{Arc, Mutex};
use std::time::{Duration, Instant};
use windows::Win32::Foundation::HANDLE;
use windows::Win32::System::Threading::{CreateEventW, GetProcessId, SetEvent, WaitForSingleObject};

/// What, for which session, its number, and when.
type Started = (Part, u32, u32, Instant);

#[derive(Clone, Default)]
struct Pretend {
    /// 0 is signed out.
    session: Arc<AtomicU32>,
    started: Arc<Mutex<Vec<Started>>>,
}

impl Host for Pretend {
    fn session(&self) -> Option<u32> {
        Some(self.session.load(Ordering::SeqCst)).filter(|s| *s > 0)
    }

    fn start(&self, part: Part, session: u32) -> io::Result<OwnedHandle> {
        let child = waiting();
        let handle = OwnedHandle::from(child);
        let pid = unsafe { GetProcessId(HANDLE(handle.as_raw_handle())) };
        self.started.lock().unwrap().push((part, session, pid, Instant::now()));
        Ok(handle)
    }
}

/// A program that does nothing for a minute.
fn waiting() -> std::process::Child {
    Command::new("ping")
        .args(["-n", "60", "127.0.0.1"])
        .stdout(Stdio::null())
        .spawn()
        .unwrap()
}

fn until(what: &str, good: impl Fn() -> bool) {
    let start = Instant::now();
    while !good() {
        assert!(start.elapsed() < Duration::from_secs(15), "waited too long: {what}");
        std::thread::sleep(Duration::from_millis(5));
    }
}

fn runs(pid: u32) -> bool {
    okiddo_windows::program::path_of(pid).is_some_and(|p| p.to_string_lossy().to_lowercase().contains("ping"))
}

fn end(pid: u32) {
    let _ = Command::new("taskkill")
        .args(["/f", "/pid", &pid.to_string()])
        .stdout(Stdio::null())
        .status()
        .unwrap();
}

#[test]
fn what_is_ended_comes_back_until_the_child_signs_out() {
    let event = || unsafe { CreateEventW(None, false, false, None) }.unwrap().0 as isize;
    let (stop, wake) = (event(), event());
    let set = |e: isize| unsafe { SetEvent(HANDLE(e as *mut _)) }.unwrap();
    let pc = Pretend::default();
    let mut host = pc.clone();
    let keeper = std::thread::spawn(move || keep(&mut host, HANDLE(stop as *mut _), HANDLE(wake as *mut _)));
    std::thread::sleep(Duration::from_millis(200));
    assert!(pc.started.lock().unwrap().is_empty(), "nobody was signed in");

    pc.session.store(3, Ordering::SeqCst);
    set(wake);
    until("both started", || pc.started.lock().unwrap().len() == 2);
    let (part, session, agent, _) = pc.started.lock().unwrap()[0];
    assert_eq!((part, session), (Part::Agent, 3));

    let ended = Instant::now();
    end(agent);
    until("the agent came back", || pc.started.lock().unwrap().len() == 3);
    let (part, _, again, at) = pc.started.lock().unwrap()[2];
    println!("back {:?} after it was ended", at - ended);
    assert_eq!(part, Part::Agent);
    end(again);
    until("it came back again", || pc.started.lock().unwrap().len() == 4);

    let all = |from: usize| {
        pc.started.lock().unwrap()[from..]
            .iter()
            .map(|s| s.2)
            .collect::<Vec<_>>()
    };
    pc.session.store(0, Ordering::SeqCst);
    set(wake);
    until("nothing runs for nobody", || !all(0).into_iter().any(runs));
    pc.session.store(4, Ordering::SeqCst);
    set(wake);
    until("both started for the new session", || {
        pc.started.lock().unwrap().len() == 6
    });
    set(stop);
    keeper.join().unwrap();
    assert!(!all(0).into_iter().any(runs), "something was left running");
}

#[test]
fn programs_end_with_the_one_that_keeps_them() {
    let together = Together::new().unwrap();
    let mut child = waiting();
    let same = handle_of(&child);
    together.add(&same);
    assert!(child.try_wait().unwrap().is_none());
    drop(together);
    let ended = unsafe { WaitForSingleObject(HANDLE(child.as_raw_handle()), 5000) };
    assert_eq!(ended.0, 0, "it outlived its keeper");
    child.wait().unwrap();
}

fn handle_of(child: &std::process::Child) -> OwnedHandle {
    use std::os::windows::io::AsHandle;
    child.as_handle().try_clone_to_owned().unwrap()
}
