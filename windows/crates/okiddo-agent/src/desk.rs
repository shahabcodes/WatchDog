//! What the child can do from the window. Everything here is harmless or makes a rule stricter:
//! nothing in this list lifts one.

use crate::sealed::seal_text;
use crate::uploads::{Job, Keys};
use okiddo_link::LinkError;
use okiddo_link::functions::Functions;
use okiddo_link::store::{Put, Store};
use serde_json::{Map, Value, json};
use tokio::sync::{mpsc, watch};

const MESSAGES: [&str; 6] = ["HERE", "ON_MY_WAY", "CALL_ME", "PICK_ME_UP", "HOMEWORK_DONE", "HELP"];
const ASKS: [&str; 6] = [
    "MORE_TIME",
    "UNLOCK_APP",
    "EXTEND_BEDTIME",
    "USE_IN_SCHOOL",
    "SUPERVISED_ACCESS",
    "LIFT_HOURS",
];
const MINUTES: [i64; 4] = [0, 15, 30, 60];
const LABEL: usize = 100;
const LAST_MINUTE: i64 = 24 * 60;
const WATCH_EVERY: [i64; 4] = [15, 30, 60, 300];

pub struct Desk {
    pub child: String,
    pub store: Store,
    pub functions: Functions,
    pub keys: watch::Receiver<Keys>,
    pub jobs: mpsc::UnboundedSender<Job>,
}

fn object(v: Value) -> Map<String, Value> {
    if let Value::Object(o) = v { o } else { Map::new() }
}

fn wrong() -> LinkError {
    LinkError::Other("not something the window may ask for".into())
}

fn now() -> i64 {
    std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .map_or(0, |d| d.as_millis() as i64)
}

fn short(v: &Value) -> String {
    v.as_str().unwrap_or_default().chars().take(LABEL).collect()
}

/// A code the parent's camera reads: the shape is `PairingCodec.kt`'s.
fn qr(child: &str, code: &str, key: &str) -> Option<String> {
    use qrcode::types::Color;
    let text = json!({"c": child, "k": code, "p": key}).to_string();
    let code = qrcode::QrCode::new(text).ok()?;
    let width = code.width();
    let dark = |c: &Color| if *c == Color::Dark { '1' } else { '0' };
    let rows = code.to_colors();
    Some(
        rows.chunks(width)
            .map(|r| r.iter().map(dark).collect::<String>())
            .collect::<Vec<_>>()
            .join("\n"),
    )
}

/// A child's own rule as `ChildLockRepository.kt` writes it, or None when it isn't one.
fn own_rule(v: &Value) -> Option<(String, String)> {
    let kind = match v["kind"].as_str()? {
        "block" => "APP_BLOCK",
        "limit" => "APP_LIMIT",
        "closed_hours" => "APP_HOURS",
        "open_hours" => "APP_ALLOWED_HOURS",
        "watch" => "APP_SUPERVISE",
        "quiet" => "QUIET_TIME",
        _ => return None,
    };
    let app = short(&v["app"]);
    if (kind != "QUIET_TIME") != app.starts_with("win.") {
        return None;
    }
    let number = |k: &str| v[k].as_i64().unwrap_or(0);
    let days: Vec<i64> = v["days"]
        .as_array()
        .into_iter()
        .flatten()
        .filter_map(Value::as_i64)
        .collect();
    let (start, end) = (number("start"), number("end"));
    let has_hours = matches!(kind, "APP_HOURS" | "APP_ALLOWED_HOURS" | "QUIET_TIME");
    let hours_ok = (0..LAST_MINUTE).contains(&start)
        && (1..=LAST_MINUTE).contains(&end)
        && start != end
        && !days.is_empty()
        && days.iter().all(|d| (1..=7).contains(d));
    let (limit, watch) = (number("limit"), number("watch"));
    let good = match kind {
        "APP_LIMIT" => (1..LAST_MINUTE).contains(&limit),
        "APP_SUPERVISE" => WATCH_EVERY.contains(&watch),
        _ => !has_hours || hours_ok,
    };
    let text = json!({
        "kind": kind, "packageName": app, "appLabel": short(&v["label"]), "dailyLimitMinutes": limit,
        "start": if has_hours { start } else { 0 }, "end": if has_hours { end } else { LAST_MINUTE },
        "days": if has_hours { days } else { (1..=7).collect() }, "protection": "LOCK_SETTINGS",
        "focusName": if v["school"] == true { "SCHOOL" } else { "QUIET" }, "watchEverySeconds": watch,
        "pictureLevel": 0, "holdMinutes": 1,
    });
    good.then(|| (kind.to_string(), text.to_string()))
}

impl Desk {
    /// The answer for the window, or why there is none.
    pub async fn act(&self, v: &Value) -> Result<Value, LinkError> {
        let me = format!("children/{}", self.child);
        let id = v["id"].as_str().filter(|i| !i.is_empty() && !i.contains('/'));
        let approve = v["approve"] == true;
        match v["do"].as_str().unwrap_or_default() {
            "code" => {
                let made = self.functions.start_pairing().await?;
                let key = self.keys.borrow().public.clone();
                Ok(json!({"code": made.code, "expires": made.expires_at, "qr": qr(&self.child, &made.code, &key)}))
            }
            "parents" => self.functions.call("linkedParentInfo", json!({})).await,
            "join" => {
                self.functions.answer_parent(id.ok_or_else(wrong)?, approve).await?;
                Ok(Value::Null)
            }
            "leave" => {
                let answer = json!({"parentId": id.ok_or_else(wrong)?, "approve": approve});
                self.functions.call("respondToParentRemoval", answer).await
            }
            // Only one that is waiting: the key itself never comes from the window.
            "key" => {
                let _ = self
                    .jobs
                    .send(Job::Approve(v["key"].as_str().ok_or_else(wrong)?.into()));
                Ok(Value::Null)
            }
            "ask" => self.ask(&me, v).await,
            "cancel_ask" => {
                self.store
                    .delete(&format!("{me}/requests/{}", id.ok_or_else(wrong)?))
                    .await?;
                Ok(Value::Null)
            }
            "message" => {
                let kind = v["kind"].as_str().filter(|k| MESSAGES.contains(k)).ok_or_else(wrong)?;
                let doc = object(json!({"kind": kind, "createdAtMillis": now()}));
                self.store
                    .put(&format!("{me}/messages/{}", Store::new_id()?), &doc, Put::Replace)
                    .await?;
                Ok(Value::Null)
            }
            "own_rule" => {
                let (kind, text) = own_rule(v).ok_or_else(wrong)?;
                let id = Store::new_id()?;
                let keys = self.keys.borrow().clone();
                let e = keys
                    .ready
                    .then(|| {
                        seal_text(
                            keys.ring.newest(),
                            &self.child,
                            &format!("childLocks/{id}"),
                            keys.slots,
                            &text,
                        )
                    })
                    .flatten()
                    .ok_or_else(|| LinkError::Offline("the keys are not ready".into()))?;
                let doc = object(json!({"kind": kind, "enc": true, "e": e, "createdAtMillis": now()}));
                self.store
                    .put(&format!("{me}/childLocks/{id}"), &doc, Put::Replace)
                    .await?;
                Ok(Value::Null)
            }
            "look" => self.look(&me, v).await,
            "stop_ring" => {
                let _ = self.jobs.send(Job::RingStopped);
                Ok(Value::Null)
            }
            _ => Err(wrong()),
        }
    }

    async fn ask(&self, me: &str, v: &Value) -> Result<Value, LinkError> {
        let kind = v["kind"].as_str().filter(|k| ASKS.contains(k)).ok_or_else(wrong)?;
        let minutes = v["minutes"].as_i64().unwrap_or(0);
        if !MINUTES.contains(&minutes) {
            return Err(wrong());
        }
        let doc = json!({
            "kind": kind, "appPackage": short(&v["app"]), "appLabel": short(&v["label"]), "minutes": minutes,
            "status": "PENDING", "createdAtMillis": now(), "respondedAtMillis": 0,
        });
        let id = Store::new_id()?;
        self.store
            .put(&format!("{me}/requests/{id}"), &object(doc), Put::Replace)
            .await?;
        Ok(json!({"id": id}))
    }

    /// The child's name and picture. Only drawn, never read by a rule.
    async fn look(&self, me: &str, v: &Value) -> Result<Value, LinkError> {
        let doc = self.store.get(me).await?.ok_or(LinkError::NotFound)?;
        let mut profile = object(doc.fields["profile"].clone());
        for field in ["name", "character", "colour"] {
            if let Some(text) = v[field].as_str() {
                profile.insert(field.into(), text.chars().take(60).collect::<String>().into());
            }
        }
        let doc = object(json!({"profile": profile}));
        self.store.put(me, &doc, Put::Fields(vec!["profile".into()])).await?;
        Ok(Value::Null)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn only_real_rules_get_through() {
        let v = json!({"kind": "limit", "app": "win.game", "label": "Game", "limit": 30});
        let (kind, text) = own_rule(&v).unwrap();
        let lock = okiddo_core::codec::lock("1", &serde_json::from_str(&text).unwrap(), 5);
        assert_eq!(
            (kind.as_str(), lock.kind),
            ("APP_LIMIT", okiddo_core::locks::LockKind::AppLimit(30))
        );
        for bad in [
            json!({"kind": "limit", "app": "win.game", "limit": 0}),
            json!({"kind": "block", "app": "com.phone"}),
            json!({"kind": "quiet", "start": 60, "end": 60, "days": [1]}),
            json!({"kind": "PROTECTION"}),
        ] {
            assert!(own_rule(&bad).is_none(), "{bad}");
        }
    }

    #[test]
    fn the_code_is_a_square_picture() {
        let picture = qr("child", "ABCD1234", "key").unwrap();
        let rows: Vec<&str> = picture.lines().collect();
        assert!(rows.iter().all(|r| r.len() == rows.len()));
    }
}
