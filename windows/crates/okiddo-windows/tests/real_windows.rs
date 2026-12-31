//! On the real desktop, touching only the test's own window. Run with
//! `cargo test -p okiddo-windows --test real_windows -- --ignored --test-threads=1`.
#![allow(clippy::unwrap_used)]

use okiddo_core::closing::{Closing, Step};
use okiddo_windows::front::{self, Watcher};
use okiddo_windows::program::{Program, running_millis};
use std::process::{Child, Command};
use std::sync::mpsc::channel;
use std::time::{Duration, Instant};

fn open(kind: &str) -> (Watcher, Child, Program, Duration) {
    let (out, changed) = channel();
    let watcher = Watcher::start(move || out.send(()).unwrap_or(())).unwrap();
    let mut exe = std::env::current_exe().unwrap();
    while !exe.join("examples").is_dir() {
        assert!(exe.pop(), "build the examples first");
    }
    let start = Instant::now();
    let child = Command::new(exe.join("examples/sample_app.exe"))
        .arg(kind)
        .spawn()
        .unwrap();
    while start.elapsed() < Duration::from_secs(10) {
        let _ = changed.recv_timeout(Duration::from_secs(1));
        if let Some(p) = front::now().filter(|p| p.pid == child.id()) {
            return (watcher, child, p, start.elapsed());
        }
    }
    let mut child = child;
    let _ = child.kill();
    panic!("the test window did not come to the front (is the screen locked?)");
}

#[test]
#[ignore = "needs a desktop"]
fn a_window_is_noticed_and_closed_politely() {
    let (_watcher, mut child, program, noticed) = open("polite");
    println!("noticed {noticed:?} after starting");
    assert_eq!(program.app(), "win.sample_app");
    assert!(!program.essential());
    let start = Instant::now();
    program.ask_to_close();
    assert!(child.wait().unwrap().success());
    println!("closed in {:?}", start.elapsed());
    assert!(!program.running());
}

#[test]
#[ignore = "needs a desktop"]
fn one_that_refuses_is_put_away_then_ended() {
    let (_watcher, mut child, program, _) = open("stubborn");
    let (mut closing, first) = Closing::start(running_millis());
    assert_eq!(first, Step::Ask);
    program.ask_to_close();
    let start = Instant::now();
    let mut away = None;
    while child.try_wait().unwrap().is_none() {
        assert!(start.elapsed() < Duration::from_secs(40), "it was never ended");
        let in_front = front::now().is_some_and(|p| p.pid == program.pid);
        match closing.next(running_millis(), in_front) {
            Step::PutAway => {
                program.put_away();
                away.get_or_insert(start.elapsed());
            }
            Step::End => assert!(program.end()),
            _ => {}
        }
        std::thread::sleep(Duration::from_millis(200));
    }
    println!("put away after {:?}, ended after {:?}", away.unwrap(), start.elapsed());
}

/// For two seconds at most the screen shows an empty desktop.
#[test]
#[ignore = "needs a desktop"]
fn a_second_desktop_is_left_again() {
    use windows::Win32::System::StationsAndDesktops::{
        CloseDesktop, CreateDesktopW, DESKTOP_CONTROL_FLAGS, DESKTOP_CREATEWINDOW, DESKTOP_SWITCHDESKTOP, SwitchDesktop,
    };
    assert!(!front::back_to_the_desktop(), "already on another desktop");
    let (out, changed) = channel();
    let _watcher = Watcher::start(move || out.send(()).unwrap_or(())).unwrap();
    let name = windows::core::w!("OkiddoHidden");
    let rights = DESKTOP_SWITCHDESKTOP.0 | DESKTOP_CREATEWINDOW.0;
    let other = unsafe { CreateDesktopW(name, None, None, DESKTOP_CONTROL_FLAGS(0), rights, None) }.unwrap();
    unsafe { SwitchDesktop(other) }.unwrap();
    let start = Instant::now();
    let heard = changed.recv_timeout(Duration::from_secs(2)).is_ok();
    println!("Windows said so: {heard}, after {:?}", start.elapsed());
    assert!(front::back_to_the_desktop());
    assert!(!front::back_to_the_desktop());
    let _ = unsafe { CloseDesktop(other) };
}
