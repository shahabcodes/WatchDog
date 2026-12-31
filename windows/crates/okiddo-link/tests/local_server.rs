//! Against the local test server only (`firebase emulators:start --config firebase.windows.json --project demo-okiddo`). Run with
//! `cargo test -p okiddo-link --test local_server -- --ignored`.

#![allow(clippy::unwrap_used)]

use okiddo_link::auth::Auth;
use okiddo_link::functions::Functions;
use okiddo_link::listen::{Event, Watch, follow};
use okiddo_link::store::{Put, Store};
use okiddo_link::{Config, LinkError};
use serde_json::{Map, Value, json};
use std::sync::Arc;
use std::sync::atomic::{AtomicBool, Ordering};
use std::time::{Duration, Instant};
use tokio::net::{TcpListener, TcpStream};
use tokio::sync::mpsc::Receiver;

const PROJECT: &str = "demo-okiddo";
const AUTH: &str = "http://127.0.0.1:19099/identitytoolkit.googleapis.com/v1";

fn object(v: Value) -> Map<String, Value> {
    v.as_object().cloned().unwrap()
}

struct Pc {
    auth: Arc<Auth>,
    store: Store,
    functions: Functions,
}

async fn pc(config: Config) -> Pc {
    let http = config.http().unwrap();
    let auth = Arc::new(Auth::sign_up(config.clone(), http.clone()).await.unwrap());
    let store = Store::new(config.clone(), auth.clone()).unwrap();
    let functions = Functions::new(config, http, auth.clone());
    let child = json!({"role": "CHILD", "profile": {"name": "Test PC"}, "linkedParents": []});
    store
        .put(&format!("children/{}", auth.uid()), &object(child), Put::Replace)
        .await
        .unwrap();
    Pc { auth, store, functions }
}

/// A parent with a checked email, made up for this run: its id and token.
async fn parent(http: &reqwest::Client) -> (String, String) {
    let account = json!({
        "email": format!("pc-test-{}@example.test", Store::new_id().unwrap().to_lowercase()),
        "password": Store::new_id().unwrap(),
        "returnSecureToken": true,
    });
    let post = |call: &str, body: Value| {
        http.post(format!("{AUTH}/accounts:{call}?key=local"))
            .json(&body)
            .send()
    };
    let made: Value = post("signUp", account.clone()).await.unwrap().json().await.unwrap();
    let uid = made["localId"].as_str().unwrap().to_string();
    http.post(format!("{AUTH}/projects/{PROJECT}/accounts:update"))
        .bearer_auth("owner")
        .json(&json!({"localId": uid, "emailVerified": true}))
        .send()
        .await
        .unwrap()
        .error_for_status()
        .unwrap();
    let signed: Value = post("signInWithPassword", account).await.unwrap().json().await.unwrap();
    (uid, signed["idToken"].as_str().unwrap().to_string())
}

async fn call_as(http: &reqwest::Client, token: &str, name: &str, data: Value) -> Value {
    let url = format!("http://127.0.0.1:15001/{PROJECT}/us-central1/{name}");
    let answer = http
        .post(url)
        .bearer_auth(token)
        .json(&json!({"data": data}))
        .send()
        .await
        .unwrap();
    answer.json().await.unwrap()
}

async fn delete_account(token: &str) {
    let url = format!("{AUTH}/accounts:delete?key=local");
    reqwest::Client::new()
        .post(url)
        .json(&json!({"idToken": token}))
        .send()
        .await
        .unwrap();
}

/// The next set of documents for [watch] that [wanted] accepts, and how long it took.
async fn docs_when(events: &mut Receiver<Event>, watch: usize, wanted: impl Fn(&[Value]) -> bool) -> Duration {
    let start = Instant::now();
    let found = async {
        loop {
            if let Event::Docs { watch: w, docs } = events.recv().await.expect("listener ended")
                && w == watch
                && wanted(&docs.into_iter().map(|d| d.fields).collect::<Vec<_>>())
            {
                return;
            }
        }
    };
    tokio::time::timeout(Duration::from_secs(40), found)
        .await
        .expect("the change did not arrive");
    start.elapsed()
}

#[tokio::test]
#[ignore = "needs the local test server"]
async fn a_pc_pairs_with_a_parent_and_hears_about_it_live() {
    let pc = pc(Config::local()).await;
    let me = format!("children/{}", pc.auth.uid());
    let mut events = follow(
        pc.store.clone(),
        vec![
            Watch::Document(me.clone()),
            Watch::Collection {
                path: format!("{me}/parentRequests"),
                newest_by: None,
            },
        ],
    );
    docs_when(&mut events, 1, |d| d.is_empty()).await;

    let http = reqwest::Client::new();
    let (parent_id, token) = parent(&http).await;
    let code = pc.functions.start_pairing().await.unwrap();
    assert_eq!(code.code.len(), 8);
    let linked = call_as(&http, &token, "linkChild", json!({"code": code.code})).await;
    assert_eq!(linked["result"]["status"], "pending", "{linked}");
    docs_when(&mut events, 1, |d| {
        d.iter().any(|r| r["parentId"] == parent_id.as_str())
    })
    .await;

    pc.functions.answer_parent(&parent_id, true).await.unwrap();
    let took = docs_when(&mut events, 0, |d| d[0]["linkedParents"] == json!([parent_id])).await;
    println!("the link arrived {took:?} after the answer");

    // The rules hold for a PC as for a phone: it can't change who supervises it, or its own rules.
    let unlink = object(json!({"linkedParents": []}));
    let refused = pc
        .store
        .put(&me, &unlink, Put::Fields(vec!["linkedParents".into()]))
        .await;
    assert!(matches!(refused, Err(LinkError::Refused(_))), "{refused:?}");
    let rule = object(json!({"blocked": false}));
    let refused = pc.store.put(&format!("{me}/appRules/x"), &rule, Put::Replace).await;
    assert!(matches!(refused, Err(LinkError::Refused(_))), "{refused:?}");
    delete_account(&token).await;
    delete_account(&pc.auth.id_token().await.unwrap()).await;
}

#[tokio::test]
#[ignore = "needs the local test server"]
async fn after_a_break_it_carries_on_by_itself() {
    // The server is reached through a door that this test can shut.
    let open = Arc::new(AtomicBool::new(true));
    let listener = TcpListener::bind("127.0.0.2:18080").await.unwrap();
    let door = open.clone();
    tokio::spawn(async move {
        while let Ok((mut from, _)) = listener.accept().await {
            let door = door.clone();
            tokio::spawn(async move {
                if !door.load(Ordering::SeqCst) {
                    return;
                }
                let mut to = TcpStream::connect("127.0.0.1:18080").await.unwrap();
                let shut = async {
                    while door.load(Ordering::SeqCst) {
                        tokio::time::sleep(Duration::from_millis(20)).await;
                    }
                };
                tokio::select! {
                    _ = tokio::io::copy_bidirectional(&mut from, &mut to) => {}
                    () = shut => {}
                }
            });
        }
    });
    let direct = pc(Config::local()).await;
    let mut through = Config::local();
    through.emulator.as_mut().unwrap().firestore = "127.0.0.2:18080".into();
    let store = Store::new(through, direct.auth.clone()).unwrap();
    let me = format!("children/{}", direct.auth.uid());
    let mut events = follow(store, vec![Watch::Document(me.clone())]);
    docs_when(&mut events, 0, |d| d.len() == 1).await;

    open.store(false, Ordering::SeqCst);
    let offline = async { while events.recv().await != Some(Event::Offline) {} };
    tokio::time::timeout(Duration::from_secs(5), offline)
        .await
        .expect("the break went unnoticed");
    let change = object(json!({"device": {"online": true}}));
    direct
        .store
        .put(&me, &change, Put::Fields(vec!["device.online".into()]))
        .await
        .unwrap();
    tokio::time::sleep(Duration::from_secs(8)).await;
    open.store(true, Ordering::SeqCst);
    let took = docs_when(&mut events, 0, |d| d[0]["device"]["online"] == true).await;
    println!("the missed change arrived {took:?} after the internet came back");
    assert!(took < Duration::from_secs(17));
    delete_account(&direct.auth.id_token().await.unwrap()).await;
}
