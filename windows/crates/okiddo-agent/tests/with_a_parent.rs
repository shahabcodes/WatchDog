//! A made-up parent and a made-up desktop against the local test server. Run with
//! `cargo test -p okiddo-agent --test with_a_parent -- --ignored`.
#![allow(clippy::unwrap_used)]

use okiddo_agent::agent::{Agent, Ears, watches};
use okiddo_agent::brain::{Desktop, Notice, Seen};
use okiddo_agent::keys::Book;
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
    fn tell(&self, _: Notice) {}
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
    let agent = Agent::open(child, folder.join("agent.bin"), desktop, jobs).unwrap();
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
    Running { front, agent }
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
