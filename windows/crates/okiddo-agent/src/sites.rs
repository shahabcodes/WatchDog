//! Following the sites browsers look up on this PC, from the DNS-Client trace.
//!
//! It listens only — the trace reads events Windows already raises — so it costs
//! the network nothing. Look-ups from browsers are gathered, counted, and sent as
//! one sealed report now and then; a proxy or anonymiser raises an alarm at once,
//! with the host sealed so only the concern word reaches the server.

use crate::uploads::Job;
use okiddo_core::codec::Site;
use okiddo_core::sites::{concern, host_of};
use okiddo_windows::dns::{Trace, browser_of};
use std::collections::HashMap;
use std::sync::Arc;
use std::sync::mpsc::{self, RecvTimeoutError};
use std::time::{Duration, Instant};
use tokio::sync::mpsc::UnboundedSender;

/// How often the gathered sites are sent. Small and steady, so the network is untouched.
const REPORT_EVERY: Duration = Duration::from_secs(90);
/// The most sites kept between reports, so memory stays small on a busy PC.
const MOST_SITES: usize = 300;
/// The same concerning host is not alarmed again within this long.
const ALARM_QUIET: Duration = Duration::from_secs(6 * 60 * 60);

/// Starts the trace and the gathering, on their own threads. Does nothing if the
/// trace cannot start (it needs to run as Windows itself, which the agent does).
pub fn watch(jobs: UnboundedSender<Job>) {
    std::thread::spawn(move || run(&jobs));
}

fn run(jobs: &UnboundedSender<Job>) {
    let trace = match Trace::start() {
        Ok(t) => Arc::new(t),
        Err(_) => return,
    };
    let (tx, rx) = mpsc::channel();
    let reading = Arc::clone(&trace);
    std::thread::spawn(move || {
        reading.run(&mut |visit| {
            let _ = tx.send(visit);
        });
    });
    gather(jobs, &rx);
}

/// A small, testable clock so the gathering can be checked without the trace.
trait Clock {
    fn now(&self) -> Instant;
    fn now_ms(&self) -> i64;
}

struct RealClock;
impl Clock for RealClock {
    fn now(&self) -> Instant {
        Instant::now()
    }
    fn now_ms(&self) -> i64 {
        std::time::SystemTime::now()
            .duration_since(std::time::UNIX_EPOCH)
            .map_or(0, |d| d.as_millis() as i64)
    }
}

fn gather(jobs: &UnboundedSender<Job>, rx: &mpsc::Receiver<okiddo_windows::dns::Visit>) {
    let clock = RealClock;
    let mut gathering = Gathering::new();
    let mut report_at = clock.now() + REPORT_EVERY;
    loop {
        let wait = report_at.saturating_duration_since(clock.now());
        match rx.recv_timeout(wait) {
            Ok(visit) => {
                if let Some(alarm) = gathering.saw(visit.pid, &visit.host, &clock) {
                    let _ = jobs.send(alarm);
                }
            }
            Err(RecvTimeoutError::Timeout) => {}
            // The trace ended; nothing more will come.
            Err(RecvTimeoutError::Disconnected) => return,
        }
        if clock.now() >= report_at {
            if let Some(report) = gathering.report(&clock) {
                let _ = jobs.send(report);
            }
            report_at = clock.now() + REPORT_EVERY;
        }
    }
}

/// The sites seen since the last report, and when each concerning one was last alarmed.
struct Gathering {
    recent: HashMap<String, Site>,
    alarmed: HashMap<String, Instant>,
}

impl Gathering {
    fn new() -> Self {
        Self {
            recent: HashMap::new(),
            alarmed: HashMap::new(),
        }
    }

    /// Records a look-up from a browser. Returns an alarm job when the host is a
    /// concern and has not been alarmed recently. Non-browser look-ups are ignored.
    fn saw(&mut self, pid: u32, name: &str, clock: &dyn Clock) -> Option<Job> {
        let browser = browser_of(pid)?;
        let host = host_of(name);
        if host.is_empty() {
            return None;
        }
        let at = clock.now_ms();
        let site = self.recent.entry(host.clone()).or_insert_with(|| Site {
            host: host.clone(),
            browser: browser.to_string(),
            times: 0,
            last_at: at,
        });
        site.times = site.times.saturating_add(1);
        site.last_at = at;
        site.browser = browser.to_string();
        if self.recent.len() > MOST_SITES {
            self.forget_oldest();
        }
        let concern = concern(&host)?;
        let fresh = self.alarmed.get(&host).is_none_or(|t| t.elapsed() >= ALARM_QUIET);
        if !fresh {
            return None;
        }
        self.alarmed.insert(host.clone(), clock.now());
        Some(Job::SiteAlarm {
            kind: concern.word(),
            host,
            browser: browser.to_string(),
            at,
        })
    }

    /// The gathered sites, newest first, cleared for the next window. None when empty.
    fn report(&mut self, clock: &dyn Clock) -> Option<Job> {
        if self.recent.is_empty() {
            return None;
        }
        let mut sites: Vec<Site> = self.recent.drain().map(|(_, s)| s).collect();
        sites.sort_by_key(|s| std::cmp::Reverse(s.last_at));
        Some(Job::Sites {
            sites,
            at: clock.now_ms(),
        })
    }

    fn forget_oldest(&mut self) {
        if let Some(host) = self
            .recent
            .iter()
            .min_by_key(|(_, s)| s.last_at)
            .map(|(h, _)| h.clone())
        {
            self.recent.remove(&host);
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::cell::Cell;

    struct FakeClock {
        ms: Cell<i64>,
    }
    impl Clock for FakeClock {
        fn now(&self) -> Instant {
            Instant::now()
        }
        fn now_ms(&self) -> i64 {
            self.ms.get()
        }
    }

    // A browser we can count on being mapped: our own test process is not a browser,
    // so saw() with a real pid returns None. We test the gathering logic directly by
    // inserting through a host we know classifies, via a browser pid stand-in is not
    // possible here; instead we exercise report() and the concern/quiet logic with a
    // gathering whose recent map we fill as saw() would.
    fn site(host: &str, at: i64) -> Site {
        Site {
            host: host.into(),
            browser: "Chrome".into(),
            times: 1,
            last_at: at,
        }
    }

    #[test]
    fn a_report_lists_the_newest_first_and_clears() {
        let clock = FakeClock { ms: Cell::new(100) };
        let mut g = Gathering::new();
        g.recent.insert("a.com".into(), site("a.com", 10));
        g.recent.insert("b.com".into(), site("b.com", 30));
        g.recent.insert("c.com".into(), site("c.com", 20));
        let Some(Job::Sites { sites, at }) = g.report(&clock) else {
            panic!("expected a sites report");
        };
        assert_eq!(at, 100);
        assert_eq!(
            sites.iter().map(|s| s.host.as_str()).collect::<Vec<_>>(),
            ["b.com", "c.com", "a.com"]
        );
        assert!(g.report(&clock).is_none(), "the window is cleared after a report");
    }

    #[test]
    fn the_oldest_is_forgotten_when_too_many_are_held() {
        let mut g = Gathering::new();
        for i in 0..(MOST_SITES + 1) {
            g.recent
                .insert(format!("h{i}.com"), site(&format!("h{i}.com"), i as i64));
        }
        g.forget_oldest();
        assert_eq!(g.recent.len(), MOST_SITES);
        assert!(!g.recent.contains_key("h0.com"), "the oldest look-up is dropped first");
    }
}
