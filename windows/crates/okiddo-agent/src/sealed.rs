//! Documents as the parents seal them, opened into what the rules need.

use okiddo_core::codec;
use okiddo_core::crypto::{DataKey, b64, open_slot, seal, slot_aad, unb64};
use okiddo_core::decide::Inputs;
use okiddo_core::focus::Focus;
use okiddo_core::grants::{Ask, AskKind, AskStatus, Grants};
use okiddo_core::locks::{Lock, apply_to_focus, apply_to_rules};
use okiddo_core::rules::AppRule;
use okiddo_link::store::Doc;
use serde_json::{Map, Value, json};
use std::collections::HashMap;

/// What the server last sent. Kept on disk, so the rules hold without the internet.
#[derive(Debug, Clone, Default, PartialEq)]
pub struct Copy {
    pub child: Option<Doc>,
    pub rules: Vec<Doc>,
    pub settings: Vec<Doc>,
    pub asks: Vec<Doc>,
    pub locks: Vec<Doc>,
    pub pending: Vec<Doc>,
    /// Parents asking to look after this PC, and asks to remove one.
    pub joining: Vec<Doc>,
    pub leaving: Vec<Doc>,
}

fn docs_json(docs: &[Doc]) -> Value {
    docs.iter().map(|d| json!([d.id, d.fields])).collect()
}

fn json_docs(v: &Value) -> Vec<Doc> {
    let doc = |d: &Value| {
        Some(Doc {
            id: d[0].as_str()?.into(),
            fields: d[1].clone(),
        })
    };
    v.as_array().into_iter().flatten().filter_map(doc).collect()
}

impl Copy {
    pub fn to_json(&self) -> Value {
        json!({
            "child": docs_json(self.child.as_slice()),
            "rules": docs_json(&self.rules),
            "settings": docs_json(&self.settings),
            "asks": docs_json(&self.asks),
            "locks": docs_json(&self.locks),
            "pending": docs_json(&self.pending),
            "joining": docs_json(&self.joining),
            "leaving": docs_json(&self.leaving),
        })
    }

    pub fn from_json(v: &Value) -> Self {
        Self {
            child: json_docs(&v["child"]).pop(),
            rules: json_docs(&v["rules"]),
            settings: json_docs(&v["settings"]),
            asks: json_docs(&v["asks"]),
            locks: json_docs(&v["locks"]),
            pending: json_docs(&v["pending"]),
            joining: json_docs(&v["joining"]),
            leaving: json_docs(&v["leaving"]),
        }
    }

    pub fn setting(&self, id: &str) -> Option<&Doc> {
        self.settings.iter().find(|d| d.id == id)
    }

    pub fn linked_parents(&self) -> Vec<String> {
        let list = self.child.as_ref().and_then(|c| c.fields["linkedParents"].as_array());
        list.into_iter()
            .flatten()
            .filter_map(|p| p.as_str().map(Into::into))
            .collect()
    }
}

/// The document's own fields, or what is sealed in it. None when it is sealed and doesn't open.
pub fn fields(ring: &[DataKey], child: &str, slot: &str, doc: &Doc) -> Option<Value> {
    let Some(sealed) = doc.fields["e"].as_str() else {
        return Some(doc.fields.clone());
    };
    let plain = open_slot(ring, &unb64(sealed).ok()?, child, slot)?;
    serde_json::from_slice(&plain).ok()
}

/// Text sealed for [slot], as the "e" field of its document.
pub fn seal_text(key: &DataKey, child: &str, slot: &str, slots: bool, text: &str) -> Option<String> {
    seal_bytes(key, child, slot, slots, text.as_bytes())
}

pub fn seal_bytes(key: &DataKey, child: &str, slot: &str, slots: bool, bytes: &[u8]) -> Option<String> {
    let aad = if slots {
        slot_aad(child, slot)
    } else {
        child.as_bytes().to_vec()
    };
    seal(key, bytes, &aad).ok().map(|b| b64(&b))
}

/// Opened documents by path. One that doesn't open keeps its last good reading, so a mix-up
/// with keys never lifts a rule.
#[derive(Debug, Default)]
pub struct Reader {
    rules: HashMap<String, AppRule>,
    locks: HashMap<String, Lock>,
    focus: Option<Focus>,
}

fn millis(v: &Value, key: &str) -> i64 {
    v[key].as_i64().unwrap_or(0)
}

impl Reader {
    pub fn locks(&self) -> Vec<&Lock> {
        let mut all: Vec<&Lock> = self.locks.values().collect();
        all.sort_by_key(|l| l.created_at);
        all
    }

    pub fn inputs(&mut self, ring: &[DataKey], child: &str, copy: &Copy) -> Inputs {
        self.rules.retain(|id, _| copy.rules.iter().any(|d| d.id == *id));
        for d in &copy.rules {
            let updated = millis(&d.fields, "updatedAtMillis");
            let sealed = d.fields["e"].is_string();
            if let Some(v) = fields(ring, child, &format!("appRules/{}", d.id), d) {
                let rule = if sealed {
                    codec::app_rule(&v, updated)
                } else {
                    codec::plain_app_rule(&v, &d.id, updated)
                };
                self.rules.insert(d.id.clone(), rule);
            }
        }
        self.locks.retain(|id, _| copy.locks.iter().any(|d| d.id == *id));
        for d in &copy.locks {
            if let Some(v) = fields(ring, child, &format!("childLocks/{}", d.id), d) {
                self.locks.insert(
                    d.id.clone(),
                    codec::lock(&d.id, &v, millis(&d.fields, "createdAtMillis")),
                );
            }
        }
        let focus = match copy.setting("focus") {
            None => Some(Focus::default()),
            Some(d) => fields(ring, child, "settings/focus", d).map(|v| codec::focus(&v)),
        };
        self.focus = focus.or(self.focus.take());
        let locks: Vec<Lock> = self.locks.values().cloned().collect();
        let asks: Vec<Ask> = copy.asks.iter().filter_map(ask).collect();
        let protection = copy.setting("protection").map(|d| &d.fields);
        let on = |key: &str, default: bool| protection.and_then(|p| p[key].as_bool()).unwrap_or(default);
        Inputs {
            supervised: !copy.linked_parents().is_empty(),
            rules: apply_to_rules(self.rules.values().cloned().collect(), &locks),
            focus: apply_to_focus(self.focus.clone().unwrap_or_default(), &locks),
            grants: Grants::from_asks(&asks),
            pending: copy.pending.iter().map(|d| d.id.clone()).collect(),
            block_new_apps: on("blockNewApps", true) && on("newAppsBlocked", false),
            watch_new_apps: on("blockNewApps", true) && !on("newAppsBlocked", false),
        }
    }
}

fn ask(d: &Doc) -> Option<Ask> {
    let v = &d.fields;
    let text = |key: &str| v[key].as_str().unwrap_or_default().to_string();
    Some(Ask {
        id: d.id.clone(),
        kind: AskKind::of(&text("kind"))?,
        app: text("appPackage"),
        label: text("appLabel"),
        minutes: millis(v, "minutes"),
        status: AskStatus::of(&text("status")),
        created_at: millis(v, "createdAtMillis"),
        responded_at: millis(v, "respondedAtMillis"),
        grant_until: millis(v, "grantUntilMillis"),
    })
}

/// A sealed document: its text, that it is sealed, and one plain time.
pub fn sealed_doc(e: String, time_field: &str, at: i64) -> Map<String, Value> {
    Map::from_iter([
        ("enc".into(), true.into()),
        ("e".into(), e.into()),
        (time_field.into(), at.into()),
    ])
}

#[cfg(test)]
mod tests {
    use super::*;
    use okiddo_core::crypto::new_data_key;

    #[test]
    fn a_rule_that_stops_opening_still_holds() {
        let key = new_data_key().unwrap();
        let e = seal_text(&key, "c", "appRules/r", true, r#"{"p":"win.game","b":true,"dl":-1}"#).unwrap();
        let copy = Copy {
            rules: vec![Doc {
                id: "r".into(),
                fields: json!({"e": e, "enc": true}),
            }],
            ..Copy::default()
        };
        let mut reader = Reader::default();
        assert!(reader.inputs(&[key], "c", &copy).rules["win.game"].blocked);
        assert!(reader.inputs(&[new_data_key().unwrap()], "c", &copy).rules["win.game"].blocked);
        assert!(reader.inputs(&[key], "c", &Copy::default()).rules.is_empty());
        assert_eq!(Copy::from_json(&copy.to_json()), copy);
    }
}
