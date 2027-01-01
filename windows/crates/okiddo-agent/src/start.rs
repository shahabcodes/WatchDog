//! Signs this PC in and sets everything going.

use crate::agent::{Agent, Ears, Outlets, watches};
use crate::brain::Desktop;
use crate::desk::Desk;
use crate::door::{Shown, keep_open};
use crate::keys::Book;
use crate::known::{Known, lock};
use crate::uploads::{Job, Uploads, keys_of};
use okiddo_link::auth::{Auth, Session};
use okiddo_link::functions::Functions;
use okiddo_link::listen::follow;
use okiddo_link::store::{Put, Store};
use okiddo_link::{Config, LinkError};
use okiddo_windows::power::{self, Power};
use okiddo_windows::program::as_the_child;
use okiddo_windows::vault;
use serde_json::{Map, Value, json};
use std::path::{Path, PathBuf};
use std::sync::{Arc, Mutex};
use std::time::Duration;
use tokio::sync::{broadcast, mpsc, watch};

const LOOK_FOR_APPS: Duration = Duration::from_secs(6 * 60 * 60);
/// Icons of programs seen since then.
const DRAW_ICONS: Duration = Duration::from_secs(60);
const TIME_FROM: &str = "https://www.gstatic.com/generate_204";
const TIME_EVERY: Duration = Duration::from_secs(6 * 60 * 60);
const TIME_AGAIN: Duration = Duration::from_secs(60);

pub struct Child {
    pub uid: String,
    pub store: Store,
    pub functions: Functions,
    folder: PathBuf,
}

fn other(e: impl std::fmt::Display) -> LinkError {
    LinkError::Other(e.to_string())
}

/// The account kept in [folder], or a new one for a PC that has none. A file that is there but
/// doesn't open is an error, never a fresh start: that would be a way out of supervision.
pub async fn sign_in(config: &Config, folder: &Path) -> Result<Child, LinkError> {
    let file = folder.join("account.bin");
    let http = config.http()?;
    let auth = match vault::load(&file).map_err(other)? {
        Some(kept) => {
            let v: Value = serde_json::from_slice(&kept).map_err(other)?;
            let text = |k: &str| {
                v[k].as_str()
                    .map(str::to_string)
                    .ok_or_else(|| other("the kept account is damaged"))
            };
            Auth::resume(
                config.clone(),
                http.clone(),
                Session {
                    uid: text("uid")?,
                    refresh_token: text("token")?,
                },
            )
        }
        None => {
            let auth = Auth::sign_up(config.clone(), http.clone()).await?;
            let s = auth.session();
            let kept = json!({"uid": s.uid, "token": s.refresh_token}).to_string();
            // Twice, so that there is a spare: this one is never written again.
            vault::save(&file, kept.as_bytes()).map_err(other)?;
            vault::save(&file, kept.as_bytes()).map_err(other)?;
            auth
        }
    };
    let auth = Arc::new(auth);
    let store = Store::new(config.clone(), auth.clone())?;
    let uid = auth.uid().to_string();
    let functions = Functions::new(config.clone(), http, auth);
    let child = Child {
        uid,
        store,
        functions,
        folder: folder.into(),
    };
    child.make_document().await?;
    Ok(child)
}

impl Child {
    async fn make_document(&self) -> Result<(), LinkError> {
        let made = self.folder.join("made");
        let path = format!("children/{}", self.uid);
        if !made.exists() {
            if self.store.get(&path).await?.is_none() {
                let doc = Map::from_iter([
                    ("role".to_string(), json!("CHILD")),
                    ("profile".to_string(), json!({"name": ""})),
                    ("linkedParents".to_string(), json!([])),
                ]);
                self.store.put(&path, &doc, Put::Replace).await?;
            }
            std::fs::write(made, "").map_err(other)?;
        }
        Ok(())
    }

    /// The programs seen so far.
    pub fn known(&self) -> Result<Arc<Mutex<Known>>, LinkError> {
        let kept = vault::load(&self.folder.join("apps.bin")).map_err(other)?;
        let known: Known = kept.and_then(|k| serde_json::from_slice(&k).ok()).unwrap_or_default();
        let now = std::time::SystemTime::now().duration_since(std::time::UNIX_EPOCH);
        Ok(Arc::new(Mutex::new(
            known.started(now.map_or(0, |d| d.as_millis() as i64)),
        )))
    }

    /// Runs until [front] closes, with the window let in at [pipe].
    pub fn run<D: Desktop + Send + 'static>(
        self,
        desktop: D,
        known: Arc<Mutex<Known>>,
        news: broadcast::Sender<Value>,
        front: mpsc::Receiver<()>,
        pipe: String,
    ) -> Result<impl Future<Output = ()> + use<D>, LinkError> {
        let book_file = self.folder.join("keys.bin");
        let book: Book = match vault::load(&book_file).map_err(other)? {
            Some(kept) => serde_json::from_slice(&kept).map_err(other)?,
            None => Book::new().map_err(other)?,
        };
        let (keys_out, keys) = watch::channel(keys_of(&book).ok_or_else(|| other("the kept keys are damaged"))?);
        let (jobs, job_list) = mpsc::unbounded_channel();
        let (time_out, time) = mpsc::channel(1);
        tokio::spawn(ask_time(time_out));
        let server = follow(self.store.clone(), watches(&self.uid));
        tokio::spawn(Uploads::new(self.store.clone(), self.uid.clone(), book, book_file, keys_out).run(job_list));
        listen_for_off(jobs.clone());
        // Follow the sites browsers look up (and flag a proxy), from the DNS-Client trace.
        crate::sites::watch(jobs.clone());
        let (state_out, state) = watch::channel(Value::Null);
        let (icons_out, icons) = watch::channel(lock(&known).icons());
        let out = Outlets {
            jobs: jobs.clone(),
            state: state_out,
            icons: icons_out,
        };
        let agent = Agent::open(&self.uid, self.folder.join("agent.bin"), desktop, known, out).map_err(other)?;
        let desk = Desk {
            child: self.uid,
            store: self.store,
            functions: self.functions,
            keys: keys.clone(),
            jobs,
        };
        tokio::spawn(keep_open(pipe, Shown { state, icons, news }, Arc::new(desk)));
        Ok(agent.run(Ears {
            server,
            front,
            time,
            keys,
        }))
    }
}

/// The parents aren't told "no contact" about a PC that was only switched off.
fn listen_for_off(jobs: mpsc::UnboundedSender<Job>) {
    power::listen(move |what| {
        let (heard, hear) = std::sync::mpsc::channel();
        match what {
            Power::Off(within) => {
                if jobs.send(Job::Off(heard)).is_ok() {
                    // Without a connection there is no answer, and it ends all the same.
                    let _ = hear.recv_timeout(within);
                }
            }
            Power::Back => drop(jobs.send(Job::Back)),
        }
    });
}

/// Looks for programs now and then, on a thread that gives way to everything else.
pub fn look_for_apps(known: Arc<Mutex<Known>>, menus: Vec<PathBuf>) {
    std::thread::spawn(move || {
        // Shortcuts and icons may be the child's own work, so they are read with the child's rights.
        as_the_child();
        loop {
            Known::scan(&known, &menus);
            let scanned = std::time::Instant::now();
            while scanned.elapsed() < LOOK_FOR_APPS {
                std::thread::sleep(DRAW_ICONS);
                Known::draw(&known);
            }
        }
    });
}

/// The true time, from any web server's answer: nothing about the child is sent.
async fn ask_time(out: mpsc::Sender<i64>) {
    let Ok(http) = reqwest::Client::builder().timeout(Duration::from_secs(10)).build() else {
        return;
    };
    loop {
        let answer = http.head(TIME_FROM).send().await.ok();
        let date = answer
            .as_ref()
            .and_then(|a| a.headers().get("date"))
            .and_then(|d| d.to_str().ok());
        let time = date
            .and_then(|d| chrono::DateTime::parse_from_rfc2822(d).ok())
            .map(|d| d.timestamp_millis());
        let wait = if time.is_some() { TIME_EVERY } else { TIME_AGAIN };
        if let Some(time) = time
            && out.send(time).await.is_err()
        {
            return;
        }
        tokio::select! {
            () = tokio::time::sleep(wait) => {}
            () = out.closed() => return,
        }
    }
}
