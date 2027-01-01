//! Throwaway: start the DNS trace, resolve a few names, print what was seen.
use okiddo_windows::dns::{Trace, Visit};
use std::sync::{Arc, Mutex};

fn main() {
    let trace = match Trace::start() {
        Ok(t) => Arc::new(t),
        Err(e) => {
            println!("could not start the trace (needs to run elevated): {e}");
            return;
        }
    };
    let seen = Arc::new(Mutex::new(Vec::<Visit>::new()));
    let t2 = Arc::clone(&trace);
    let s2 = Arc::clone(&seen);
    let worker = std::thread::spawn(move || {
        t2.run(&mut |v| {
            if let Ok(mut seen) = s2.lock() {
                seen.push(v);
            }
        });
    });
    std::thread::sleep(std::time::Duration::from_millis(400));
    for host in ["example.com", "wikipedia.org", "thisproxy.orb", "freeproxy.world"] {
        let _ = std::net::ToSocketAddrs::to_socket_addrs(&(host, 443));
    }
    std::thread::sleep(std::time::Duration::from_millis(2500));
    trace.stop();
    let _ = worker.join();
    let seen = seen.lock().unwrap_or_else(std::sync::PoisonError::into_inner);
    println!("captured {} look-ups", seen.len());
    for v in seen.iter().take(40) {
        println!("  pid {:>6}  {}", v.pid, v.host);
    }
}
