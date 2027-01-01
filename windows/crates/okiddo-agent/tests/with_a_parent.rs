//! A made-up parent and a made-up desktop against the local test server. Run with
//! `cargo test -p okiddo-agent --test with_a_parent -- --ignored`.
#![allow(clippy::unwrap_used)]

use okiddo_agent::agent::{Agent, Ears, Outlets, watches};
use okiddo_agent::brain::{Camera, Desktop, Notice, Seen};
use okiddo_agent::keys::Book;
use okiddo_agent::known::Known;
use okiddo_agent::sealed::{fields, seal_text, sealed_doc};
use okiddo_agent::uploads::{Uploads, keys_of};
use okiddo_core::closing::Step;
use okiddo_core::codec::rule_doc_id;
use okiddo_core::crypto::{Identity, Ring, b64, unb64};
use okiddo_link::Config;
use okiddo_link::auth::{Auth, Session};
use okiddo_link::functions::Functions;
use okiddo_link::listen::follow;
use okiddo_link::store::{Doc, Put, Store};
use serde_json::{Map, Value, json};
use std::path::{Path, PathBuf};
use std::sync::{Arc, Mutex};
use std::time::{Duration, Instant, SystemTime, UNIX_EPOCH};
use tokio::io::{AsyncBufReadExt, AsyncWriteExt};
use tokio::net::windows::named_pipe::{ClientOptions, NamedPipeClient};
use tokio::sync::{mpsc, watch};

const AUTH: &str = "http://127.0.0.1:19099/identitytoolkit.googleapis.com/v1";

fn object(v: Value) -> Map<String, Value> {
    v.as_object().cloned().unwrap()
}

fn now() -> i64 {
    SystemTime::now().duration_since(UNIX_EPOCH).unwrap().as_millis() as i64
}

#[derive(Clone, Default)]
struct Made {
    front: Arc<Mutex<Option<Seen>>>,
    steps: Arc<Mutex<Vec<(Step, Instant)>>>,
    told: Arc<Mutex<Vec<Value>>>,
}

impl Desktop for Made {
    fn front(&self) -> Option<Seen> {
        self.front.lock().unwrap().clone()
    }
    fn open(&self, _: &Seen) -> bool {
        self.front.lock().unwrap().is_some()
    }
    fn act(&self, _: &Seen, step: Step) {
        self.steps.lock().unwrap().push((step, Instant::now()));
    }
    fn tell(&self, notice: Notice) {
        self.told.lock().unwrap().push(notice.to_json());
    }
    fn camera(&self) -> Camera {
        |_, _, _| Some(okiddo_windows::screen::Shot::Jpeg(b"a picture".to_vec()))
    }
}

struct Parent {
    uid: String,
    identity: Identity,
    store: Store,
    functions: Functions,
}

async fn parent() -> Parent {
    let config = Config::local();
    let http = config.http().unwrap();
    let account = json!({
        "email": format!("pc-test-{}@example.test", Store::new_id().unwrap().to_lowercase()),
        "password": Store::new_id().unwrap(),
        "returnSecureToken": true,
    });
    let post = |call: &str, body: &Value| http.post(format!("{AUTH}/accounts:{call}?key=local")).json(body).send();
    let made: Value = post("signUp", &account).await.unwrap().json().await.unwrap();
    let uid = made["localId"].as_str().unwrap().to_string();
    let verify = http
        .post(format!("{AUTH}/projects/demo-okiddo/accounts:update"))
        .bearer_auth("owner");
    verify
        .json(&json!({"localId": uid, "emailVerified": true}))
        .send()
        .await
        .unwrap()
        .error_for_status()
        .unwrap();
    let signed: Value = post("signInWithPassword", &account)
        .await
        .unwrap()
        .json()
        .await
        .unwrap();
    let session = Session {
        uid: uid.clone(),
        refresh_token: signed["refreshToken"].as_str().unwrap().into(),
    };
    let auth = Arc::new(Auth::resume(config.clone(), http.clone(), session));
    let store = Store::new(config.clone(), auth.clone()).unwrap();
    let identity = Identity::new().unwrap();
    let key = json!({"e2ePublicKey": b64(identity.public()), "aad2": true});
    store
        .put(&format!("publicKeys/{uid}"), &object(key.clone()), Put::Replace)
        .await
        .unwrap();
    let mut device = object(key);
    device.insert("model".into(), "Test phone".into());
    device.insert("updatedAt".into(), now().into());
    store
        .put(&format!("publicKeys/{uid}/devices/phone1"), &device, Put::Replace)
        .await
        .unwrap();
    Parent {
        uid,
        identity,
        store,
        functions: Functions::new(config, http, auth),
    }
}

async fn until<T, F: Future<Output = Option<T>>>(what: &str, mut look: impl FnMut() -> F) -> T {
    let start = Instant::now();
    while start.elapsed() < Duration::from_secs(25) {
        if let Some(found) = look().await {
            return found;
        }
        tokio::time::sleep(Duration::from_millis(30)).await;
    }
    panic!("this did not happen: {what}");
}

struct Running {
    state: watch::Receiver<Value>,
    front: mpsc::Sender<()>,
    agent: tokio::task::JoinHandle<()>,
}

/// The whole agent, as the PC runs it. [store] is None without the internet.
fn start(child: &str, store: Option<Store>, folder: &Path, desktop: Made) -> Running {
    let book_file = folder.join("keys.bin");
    let book: Book = match okiddo_windows::vault::load(&book_file).unwrap() {
        Some(kept) => serde_json::from_slice(&kept).unwrap(),
        None => Book::new().unwrap(),
    };
    let (keys_out, keys) = watch::channel(keys_of(&book).unwrap());
    let (jobs, job_list) = mpsc::unbounded_channel();
    let (front, front_ears) = mpsc::channel(4);
    let (time_out, time) = mpsc::channel(1);
    let (silent, silent_ears) = mpsc::channel(1);
    let server = match store {
        Some(store) => {
            let events = follow(store.clone(), watches(child));
            tokio::spawn(Uploads::new(store, child.into(), book, book_file, keys_out).run(job_list));
            events
        }
        None => silent_ears,
    };
    let (state_out, state) = watch::channel(Value::Null);
    let out = Outlets {
        jobs,
        state: state_out,
        icons: watch::channel(Value::Null).0,
    };
    let known = Arc::new(Mutex::new(Known::default()));
    let agent = Agent::open(child, folder.join("agent.bin"), desktop, known, out).unwrap();
    let ears = Ears {
        server,
        front: front_ears,
        time,
        keys,
    };
    let agent = tokio::spawn(async move {
        let _keep = (time_out, silent);
        agent.run(ears).await;
    });
    Running { state, front, agent }
}

fn game() -> Seen {
    Seen {
        app: "win.game".into(),
        label: "Test Game".into(),
        essential: false,
        pid: 1,
        window: 1,
    }
}

/// The real program beside real windows: what it costs, and that it closes one. Build it first with
/// `cargo build --release -p okiddo-agent` and the sample window with
/// `cargo build -p okiddo-windows --example sample_app`.
/// Tells only the program [pid] that Windows is shutting down.
fn windows_shuts_down(pid: u32) -> bool {
    use windows::Win32::Foundation::{LPARAM, WPARAM};
    use windows::Win32::UI::WindowsAndMessaging::{
        FindWindowExW, GetWindowThreadProcessId, SendMessageW, WM_ENDSESSION,
    };
    let (mut at, mut owner) = (None, 0);
    while let Ok(window) = unsafe { FindWindowExW(None, at, windows::core::w!("OkiddoPower"), None) } {
        unsafe { GetWindowThreadProcessId(window, Some(&mut owner)) };
        if owner == pid {
            unsafe { SendMessageW(window, WM_ENDSESSION, Some(WPARAM(1)), Some(LPARAM(0))) };
            return true;
        }
        at = Some(window);
    }
    false
}

/// The real program, signed in with a parent of its own: it, the parent, and the keys they share.
struct Program {
    okiddo: std::process::Child,
    folder: std::path::PathBuf,
    target: std::path::PathBuf,
    child: String,
    store: Store,
    p: Parent,
    ring: Ring,
}

async fn the_real_program() -> Program {
    let folder = std::env::temp_dir().join(format!("okiddo-test-{}", Store::new_id().unwrap()));
    let child = okiddo_agent::start::sign_in(&Config::local(), &folder).await.unwrap();
    let store = child.store.clone();
    let p = parent().await;
    let code = child.functions.start_pairing().await.unwrap().code;
    p.functions.call("linkChild", json!({"code": code})).await.unwrap();
    child.functions.answer_parent(&p.uid, true).await.unwrap();
    let me = format!("children/{}", child.uid);

    let target = std::env::current_exe()
        .unwrap()
        .ancestors()
        .find(|f| f.ends_with("target"))
        .unwrap()
        .to_path_buf();
    let okiddo = std::process::Command::new(target.join("release/okiddo-agent.exe"))
        .arg(&folder)
        .arg(format!("\\\\.\\pipe\\okiddo-test-{}", child.uid))
        .spawn()
        .unwrap();
    until("the program checked in", || async {
        store
            .get(&me)
            .await
            .ok()
            .flatten()
            .filter(|d| d.fields["device"]["online"] == true)
    })
    .await;
    let wrap = p
        .store
        .get(&format!("{me}/e2eeKeys/{}/devices/phone1", p.uid))
        .await
        .unwrap()
        .unwrap();
    let child_key = p
        .store
        .get(&format!("publicKeys/{}", child.uid))
        .await
        .unwrap()
        .unwrap();
    let bytes = |d: &Doc, f: &str| unb64(d.fields[f].as_str().unwrap()).unwrap();
    let ring = p
        .identity
        .unwrap_from(&bytes(&child_key, "e2ePublicKey"), &bytes(&wrap, "wrapped"))
        .unwrap();
    let ring = Ring::decode(&ring).unwrap();
    Program {
        okiddo,
        folder,
        target,
        child: child.uid,
        store,
        p,
        ring,
    }
}

#[tokio::test(flavor = "multi_thread", worker_threads = 2)]
#[ignore = "needs the local test server"]
async fn it_says_that_it_is_a_computer_and_when_it_goes_off() {
    let Program {
        mut okiddo,
        folder,
        child,
        store,
        ring,
        ..
    } = the_real_program().await;
    let me = format!("children/{child}");
    let device = store.get(&me).await.unwrap().unwrap().fields["device"].clone();
    assert_eq!(
        (&device["guard"]["kind"], &device["guard"]["off"]),
        (&json!("computer"), &json!(false))
    );
    // Not started by the service: nothing keeps it here, and the parent is told so.
    assert_eq!(device["guard"]["admin"], false);
    let sealed = Doc {
        id: "perms".into(),
        fields: json!({"enc": true, "e": device["permsE"]}),
    };
    let facts = fields(&[*ring.newest()], &child, "device/perms", &sealed).unwrap();
    assert_eq!(facts["deviceKind"], "computer");
    assert!(facts["lastUsedMillis"].as_i64().unwrap() <= facts["reportedAtMillis"].as_i64().unwrap());
    // As Windows does when it shuts down: it waits for the answer, and the server knows by then.
    let asked = Instant::now();
    assert!(windows_shuts_down(okiddo.id()));
    let told = asked.elapsed();
    let guard = store.get(&me).await.unwrap().unwrap().fields["device"]["guard"].clone();
    println!("the server knew that this PC was going off after {told:?}");
    assert_eq!(guard["off"], true);
    okiddo.kill().unwrap();
    okiddo.wait().unwrap();
    std::fs::remove_dir_all(&folder).unwrap();
}

#[tokio::test(flavor = "multi_thread", worker_threads = 2)]
#[ignore = "needs the local test server and a desktop; takes a minute"]
async fn the_real_program_is_light_and_closes_a_real_window() {
    let Program {
        mut okiddo,
        folder,
        target,
        child,
        p,
        ring,
        ..
    } = the_real_program().await;
    let me = format!("children/{child}");
    let rule = json!({"packageName": "win.sample_app", "blocked": true, "updatedAtMillis": now()});
    let sealed = p
        .store
        .put(&format!("{me}/appRules/plain"), &object(rule), Put::Replace)
        .await;
    assert!(sealed.is_err(), "the server took a rule that was not sealed");
    let id = rule_doc_id("win.sample_app");
    let rule = json!({"p": "win.sample_app", "l": "Sample", "b": true, "dl": -1}).to_string();
    let e = seal_text(ring.newest(), &child, &format!("appRules/{id}"), true, &rule).unwrap();
    p.store
        .put(
            &format!("{me}/appRules/{id}"),
            &sealed_doc(e, "updatedAtMillis", now()),
            Put::Replace,
        )
        .await
        .unwrap();
    tokio::time::sleep(Duration::from_secs(2)).await;

    let before = okiddo_windows::program::cost(okiddo.id()).unwrap();
    let start = Instant::now();
    for _ in 0..3 {
        let opened = Instant::now();
        let mut sample = std::process::Command::new(target.join("debug/examples/sample_app.exe"))
            .spawn()
            .unwrap();
        let mut waited = 0;
        while sample.try_wait().unwrap().is_none() && waited < 500 {
            tokio::time::sleep(Duration::from_millis(10)).await;
            waited += 1;
        }
        let closed = sample.try_wait().unwrap().is_some();
        let _ = sample.kill();
        println!(
            "a blocked app was gone {:?} after it was started: {closed}",
            opened.elapsed()
        );
        assert!(closed);
        tokio::time::sleep(Duration::from_secs(1)).await;
    }
    tokio::time::sleep(Duration::from_secs(45).saturating_sub(start.elapsed())).await;
    let after = okiddo_windows::program::cost(okiddo.id()).unwrap();
    let cpu = (after.cpu - before.cpu).as_secs_f64() / start.elapsed().as_secs_f64() * 100.0;
    let cores = std::thread::available_parallelism().unwrap().get() as f64;
    println!("processor: {:.3}% of one core, {:.4}% of this PC", cpu, cpu / cores);
    println!(
        "memory: {:.1} MB in use, {:.1} MB its own",
        after.working / 1e6,
        after.private / 1e6
    );
    okiddo.kill().unwrap();
    okiddo.wait().unwrap();
    std::fs::remove_dir_all(&folder).unwrap();
    assert!(cpu / cores < 0.5 && after.working < 50e6);
}

#[tokio::test(flavor = "multi_thread", worker_threads = 2)]
#[ignore = "needs the local test server"]
async fn a_parents_sealed_rule_closes_the_app_and_holds_offline() {
    let folder: PathBuf = std::env::temp_dir().join(format!("okiddo-test-{}", Store::new_id().unwrap()));
    let config = Config::local();
    let http = config.http().unwrap();
    let auth = Arc::new(Auth::sign_up(config.clone(), http.clone()).await.unwrap());
    let store = Store::new(config.clone(), auth.clone()).unwrap();
    let child = auth.uid().to_string();
    let me = format!("children/{child}");
    let doc = json!({"role": "CHILD", "profile": {"name": "Test PC"}, "linkedParents": []});
    store.put(&me, &object(doc), Put::Replace).await.unwrap();

    let desktop = Made::default();
    *desktop.front.lock().unwrap() = Some(game());
    let pc = start(&child, Some(store.clone()), &folder, desktop.clone());

    let p = parent().await;
    let functions = Functions::new(config, http, auth);
    let code = functions.start_pairing().await.unwrap().code;
    p.functions.call("linkChild", json!({"code": code})).await.unwrap();
    functions.answer_parent(&p.uid, true).await.unwrap();

    // The parent's phone gets the keys, and the shared copy is the same.
    let wrap = until("the parent got the keys", || async {
        p.store
            .get(&format!("{me}/e2eeKeys/{}/devices/phone1", p.uid))
            .await
            .ok()
            .flatten()
    })
    .await;
    let child_key = p.store.get(&format!("publicKeys/{child}")).await.unwrap().unwrap();
    let child_public = unb64(child_key.fields["e2ePublicKey"].as_str().unwrap()).unwrap();
    let wrapped = unb64(wrap.fields["wrapped"].as_str().unwrap()).unwrap();
    let ring = Ring::decode(&p.identity.unwrap_from(&child_public, &wrapped).unwrap()).unwrap();

    // Nothing is closed before the rule, then it closes at once.
    assert!(desktop.steps.lock().unwrap().is_empty());
    let id = rule_doc_id("win.game");
    let rule = json!({"p": "win.game", "l": "Test Game", "b": true, "dl": -1, "w": 0, "sch": []}).to_string();
    let e = seal_text(ring.newest(), &child, &format!("appRules/{id}"), true, &rule).unwrap();
    let sent = Instant::now();
    p.store
        .put(
            &format!("{me}/appRules/{id}"),
            &sealed_doc(e, "updatedAtMillis", now()),
            Put::Replace,
        )
        .await
        .unwrap();
    let (step, at) = until("the app was closed", || async {
        desktop.steps.lock().unwrap().first().copied()
    })
    .await;
    assert_eq!(step, Step::Ask);
    println!("closed {:?} after the parent pressed Block", at - sent);

    // The parent hears of the try, sealed so that the server can't read which app.
    let tries: Vec<Doc> = until("the try was reported", || async {
        p.store
            .list(&format!("{me}/blockAttempts"))
            .await
            .ok()
            .filter(|l| !l.is_empty())
    })
    .await;
    assert!(!tries[0].fields.to_string().contains("game"));
    let told = fields(
        ring.keys(),
        &child,
        &format!("blockAttempts/{}", tries[0].id),
        &tries[0],
    )
    .unwrap();
    assert_eq!(
        (told["packageName"].as_str(), told["reason"].as_str()),
        (Some("win.game"), Some("BLOCKED"))
    );
    let seen = until("the PC checked in", || async {
        p.store
            .get(&me)
            .await
            .ok()
            .flatten()
            .filter(|d| d.fields["device"]["online"] == true)
    })
    .await;
    assert_eq!(
        (
            &seen.fields["encActive"],
            &seen.fields["device"]["guard"]["parentKeysOk"]
        ),
        (&true.into(), &true.into())
    );

    // The rest of what a parent can do: a picture of the screen, a watched app, Ring, time.
    let put = |path: String, v: Value| {
        let store = p.store.clone();
        async move { store.put(&path, &object(v), Put::Replace).await.unwrap() }
    };
    let sent = Instant::now();
    put(format!("{me}/commands/screenshot"), json!({"nonce": now()})).await;
    let shot = until("the picture came", || async {
        let all = p.store.list(&format!("{me}/screenshots")).await.ok()?;
        all.into_iter().next()
    })
    .await;
    println!("a picture {:?} after See screen", sent.elapsed());
    let sealed = unb64(shot.fields["data"].as_str().unwrap()).unwrap();
    let opened = okiddo_core::crypto::open_slot(ring.keys(), &sealed, &child, "screenshots").unwrap();
    assert_eq!(opened, b"a picture");

    let rule = json!({"p": "win.game", "l": "Test Game", "b": false, "dl": -1, "w": 15, "sch": []}).to_string();
    let e = seal_text(ring.newest(), &child, &format!("appRules/{id}"), true, &rule).unwrap();
    put(
        format!("{me}/appRules/{id}"),
        Value::Object(sealed_doc(e, "updatedAtMillis", now())),
    )
    .await;
    let watched = until("a picture of the watched app came", || async {
        let all = p.store.list(&format!("{me}/watchShots")).await.ok()?;
        all.into_iter().next()
    })
    .await;
    let meta = fields(
        ring.keys(),
        &child,
        &format!("watchShots/{}/meta", watched.id),
        &watched,
    )
    .unwrap();
    assert_eq!((meta["p"].as_str(), &meta["h"]), (Some("win.game"), &false.into()));
    assert!(watched.fields["expireAt"].as_i64().unwrap() > now());

    put(
        format!("{me}/live/ring"),
        json!({"active": true, "message": "Dinner", "nonce": now(), "requestedAtMillis": now()}),
    )
    .await;
    let told = |kind: &'static str| {
        let told = desktop.told.clone();
        async move {
            told.lock()
                .unwrap()
                .iter()
                .find(|t| t["kind"] == kind || t["what"] == kind)
                .cloned()
        }
    };
    assert_eq!(until("the PC rang", || told("ring")).await["message"], "Dinner");
    until("the child heard that the app is watched", || told("watched")).await;
    until("the change was told", || told("unblocked")).await;
    let at = now();
    let grant = json!({"kind": "MORE_TIME", "appPackage": "win.game", "appLabel": "Test Game", "minutes": 15,
        "status": "APPROVED", "createdAtMillis": at, "respondedAtMillis": at, "grantUntilMillis": 0});
    put(format!("{me}/requests/time1"), grant).await;
    let answer = until("the extra time was told", || told("answer")).await;
    assert_eq!((&answer["yes"], &answer["asked"]), (&true.into(), &false.into()));
    let state = pc.state.borrow().clone();
    assert_eq!(
        (state["supervised"].clone(), state["online"].clone()),
        (true.into(), true.into())
    );
    assert!(state["apps"][0]["allowedUntil"].as_i64().unwrap() > now(), "{state}");
    let rule = json!({"p": "win.game", "l": "Test Game", "b": true, "dl": -1, "w": 0, "sch": []}).to_string();
    let e = seal_text(ring.newest(), &child, &format!("appRules/{id}"), true, &rule).unwrap();
    put(
        format!("{me}/appRules/{id}"),
        Value::Object(sealed_doc(e, "updatedAtMillis", now())),
    )
    .await;
    until("the app is closed again in the window", || {
        let state = pc.state.borrow()["apps"][0]["closed"].clone();
        async move { (state == "blocked").then_some(()) }
    })
    .await;

    // Restarted without the internet, the rule still holds.
    drop(pc.front);
    pc.agent.await.unwrap();
    let after = Made::default();
    *after.front.lock().unwrap() = Some(game());
    let offline = start(&child, None, &folder, after.clone());
    until("it was closed offline too", || async {
        after.steps.lock().unwrap().first().copied()
    })
    .await;
    drop(offline.front);
    offline.agent.await.unwrap();
    std::fs::remove_dir_all(&folder).unwrap();
}

/// The window's side of the pipe.
struct Window {
    read: tokio::io::Lines<tokio::io::BufReader<tokio::io::ReadHalf<NamedPipeClient>>>,
    write: tokio::io::WriteHalf<NamedPipeClient>,
    state: Value,
}

impl Window {
    async fn open(name: &str) -> Self {
        let pipe = until("the pipe opened", || async { ClientOptions::new().open(name).ok() }).await;
        let (read, write) = tokio::io::split(pipe);
        Self {
            read: tokio::io::BufReader::new(read).lines(),
            write,
            state: Value::Null,
        }
    }

    async fn heard(&mut self) -> Value {
        let line = tokio::time::timeout(Duration::from_secs(20), self.read.next_line());
        let v: Value = serde_json::from_str(&line.await.unwrap().unwrap().unwrap()).unwrap();
        if v["state"].is_object() {
            self.state = v["state"].clone();
        }
        v
    }

    async fn act(&mut self, mut v: Value) -> Value {
        v["n"] = 1.into();
        self.write.write_all(format!("{v}\n").as_bytes()).await.unwrap();
        loop {
            let heard = self.heard().await;
            if heard["reply"] == 1 {
                return heard;
            }
        }
    }

    async fn until(&mut self, what: &str, good: impl Fn(&Value) -> bool) {
        let start = Instant::now();
        while !good(&self.state) {
            assert!(start.elapsed() < Duration::from_secs(20), "{what}: {}", self.state);
            self.heard().await;
        }
    }
}

#[tokio::test(flavor = "multi_thread", worker_threads = 2)]
#[ignore = "needs the local test server"]
async fn the_window_pairs_asks_and_only_adds_rules() {
    let folder = std::env::temp_dir().join(format!("okiddo-test-{}", Store::new_id().unwrap()));
    let child = okiddo_agent::start::sign_in(&Config::local(), &folder).await.unwrap();
    let (me, name) = (
        format!("children/{}", child.uid),
        format!("\\\\.\\pipe\\okiddo-test-{}", child.uid),
    );
    let known = child.known().unwrap();
    let (front, ears) = mpsc::channel(1);
    let (news, _) = tokio::sync::broadcast::channel(4);
    let agent = tokio::spawn(child.run(Made::default(), known, news, ears, name.clone()).unwrap());
    let mut w = Window::open(&name).await;
    w.until("it loaded", |s| s["loaded"] == true && s["supervised"] == false)
        .await;

    let code = w.act(json!({"do": "code"})).await;
    let p = parent().await;
    p.functions
        .call("linkChild", json!({"code": code["value"]["code"]}))
        .await
        .unwrap();
    w.until("the parent asked to join", |s| s["joining"][0]["id"] == p.uid)
        .await;
    assert_eq!(
        w.act(json!({"do": "join", "id": p.uid, "approve": true})).await["ok"],
        true
    );
    w.until("it is supervised", |s| s["supervised"] == true && s["ready"] == true)
        .await;
    assert!(w.act(json!({"do": "parents"})).await["value"]["parents"][0]["email"].is_string());

    let ask = json!({"do": "ask", "kind": "MORE_TIME", "app": "win.game", "label": "Game", "minutes": 15});
    let ask = w.act(ask).await["value"]["id"].as_str().unwrap().to_string();
    w.until("the ask shows", |s| s["asks"][0]["status"] == "PENDING").await;
    let yes = json!({"status": "APPROVED", "respondedAtMillis": now()});
    let fields = Put::Fields(vec!["status".into(), "respondedAtMillis".into()]);
    p.store
        .put(&format!("{me}/requests/{ask}"), &object(yes), fields)
        .await
        .unwrap();
    w.until("the yes shows", |s| s["asks"][0]["status"] == "APPROVED").await;

    assert_eq!(w.act(json!({"do": "message", "kind": "HERE"})).await["ok"], true);
    assert_eq!(p.store.list(&format!("{me}/messages")).await.unwrap().len(), 1);
    let own = json!({"do": "own_rule", "kind": "limit", "app": "win.game", "label": "Game", "limit": 30});
    assert_eq!(w.act(own).await["ok"], true);
    w.until("the own rule holds", |s| s["apps"][0]["rule"]["limit"] == 30)
        .await;
    assert_eq!(
        w.act(json!({"do": "look", "name": "Emma", "character": "MIA"})).await["ok"],
        true
    );
    w.until("the name shows", |s| s["name"] == "Emma").await;

    // Nothing that could lift a rule gets through.
    for bad in [
        json!({"do": "own_rule", "kind": "limit", "app": "win.game", "limit": 0}),
        json!({"do": "delete_rule", "id": "1"}),
        json!({"do": "ask", "kind": "MORE_TIME", "minutes": 9999}),
        json!({"do": "message", "kind": "free text"}),
        json!({"do": "cancel_ask", "id": format!("{ask}/../../childLocks")}),
    ] {
        assert_eq!(w.act(bad.clone()).await["ok"], false, "{bad}");
    }
    drop(front);
    agent.await.unwrap();
    std::fs::remove_dir_all(&folder).unwrap();
}

/// A stage for `okiddo-window/tests/window.mjs`: a parent that does what it is told over a local
/// port, a line of JSON at a time, for as long as the script stays connected.
#[tokio::test(flavor = "multi_thread", worker_threads = 2)]
#[ignore = "started by window.mjs"]
async fn a_stage_for_the_window() {
    let Ok(folder) = std::env::var("OKIDDO_STAGE").map(PathBuf::from) else {
        return;
    };
    let listener = tokio::net::TcpListener::bind("127.0.0.1:18978").await.unwrap();
    let (stream, _) = listener.accept().await.unwrap();
    let (read, mut write) = stream.into_split();
    let mut lines = tokio::io::BufReader::new(read).lines();
    let p = parent().await;
    let mut ring = None;
    let mut me = String::new();
    while let Ok(Some(line)) = lines.next_line().await {
        let v: Value = serde_json::from_str(&line).unwrap();
        let child = me.trim_start_matches("children/").to_string();
        let answer = match v["do"].as_str().unwrap() {
            "scan" => {
                let linked = p.functions.call("linkChild", json!({"code": v["code"]})).await.unwrap();
                me = format!("children/{}", linked["childId"].as_str().unwrap());
                linked
            }
            "keys" => {
                let wrap = until("the parent got the keys", || async {
                    let path = format!("{me}/e2eeKeys/{}/devices/phone1", p.uid);
                    p.store.get(&path).await.ok().flatten()
                })
                .await;
                let key = p.store.get(&format!("publicKeys/{child}")).await.unwrap().unwrap();
                let bytes = |d: &Doc, f: &str| unb64(d.fields[f].as_str().unwrap()).unwrap();
                let opened = p
                    .identity
                    .unwrap_from(&bytes(&key, "e2ePublicKey"), &bytes(&wrap, "wrapped"));
                ring = Some(Ring::decode(&opened.unwrap()).unwrap());
                Value::Null
            }
            "rule" => {
                let id = rule_doc_id(v["rule"]["p"].as_str().unwrap());
                let key = ring.as_ref().unwrap().newest();
                let e = seal_text(key, &child, &format!("appRules/{id}"), true, &v["rule"].to_string()).unwrap();
                let doc = sealed_doc(e, "updatedAtMillis", now());
                p.store
                    .put(&format!("{me}/appRules/{id}"), &doc, Put::Replace)
                    .await
                    .unwrap();
                Value::Null
            }
            "put" => {
                let path = format!("{me}/{}", v["path"].as_str().unwrap());
                let how = v["fields"].as_array().map_or(Put::Replace, |f| {
                    Put::Fields(f.iter().map(|n| n.as_str().unwrap().into()).collect())
                });
                p.store.put(&path, &object(v["doc"].clone()), how).await.unwrap();
                Value::Null
            }
            "list" => {
                let all = p
                    .store
                    .list(&format!("{me}/{}", v["path"].as_str().unwrap()))
                    .await
                    .unwrap();
                all.iter().map(|d| json!({"id": d.id, "fields": d.fields})).collect()
            }
            "cost" => {
                let c = okiddo_windows::program::cost(v["pid"].as_u64().unwrap() as u32).unwrap();
                json!({"cpu": c.cpu.as_secs_f64(), "mb": c.working as f64 / 1e6, "own": c.private as f64 / 1e6})
            }
            "close" => {
                use windows::Win32::Foundation::{LPARAM, WPARAM};
                use windows::Win32::UI::WindowsAndMessaging::{FindWindowW, PostMessageW, WM_CLOSE};
                let title = windows::core::HSTRING::from(v["title"].as_str().unwrap());
                unsafe {
                    let window = FindWindowW(None, &title).unwrap();
                    PostMessageW(Some(window), WM_CLOSE, WPARAM(0), LPARAM(0)).unwrap();
                }
                Value::Null
            }
            "picture" => {
                let window = v["window"].as_i64().map(|w| w as isize);
                let shot = okiddo_windows::screen::grab(window, 1600, 4_000_000);
                let Some(okiddo_windows::screen::Shot::Jpeg(bytes)) = shot else {
                    panic!("no picture of the screen");
                };
                std::fs::write(folder.join(v["name"].as_str().unwrap()), bytes).unwrap();
                Value::Null
            }
            other => panic!("{other}"),
        };
        write.write_all(format!("{answer}\n").as_bytes()).await.unwrap();
    }
}
