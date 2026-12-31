//! Firestore's values to and from plain JSON, which is what the rest of Okiddo reads.

use crate::proto::{ArrayValue, Kind, MapValue, Timestamp, Value};
use serde_json::{Map, Value as Json};
use std::collections::HashMap;

pub fn to_json(value: &Value) -> Json {
    match &value.kind {
        None | Some(Kind::Null(_)) => Json::Null,
        Some(Kind::Bool(b)) => Json::Bool(*b),
        Some(Kind::Int(i)) => (*i).into(),
        Some(Kind::Double(d)) => serde_json::Number::from_f64(*d).map_or(Json::Null, Json::Number),
        Some(Kind::Time(t)) => (t.seconds * 1000 + i64::from(t.nanos) / 1_000_000).into(),
        Some(Kind::Text(s) | Kind::Reference(s)) => s.clone().into(),
        Some(Kind::Bytes(b)) => okiddo_core::crypto::b64(b).into(),
        Some(Kind::Array(a)) => a.values.iter().map(to_json).collect(),
        Some(Kind::Map(m)) => fields_to_json(&m.fields),
    }
}

pub fn fields_to_json(fields: &HashMap<String, Value>) -> Json {
    Json::Object(fields.iter().map(|(k, v)| (k.clone(), to_json(v))).collect())
}

pub fn from_json(json: &Json) -> Value {
    let kind = match json {
        Json::Null => Kind::Null(0),
        Json::Bool(b) => Kind::Bool(*b),
        Json::Number(n) => n
            .as_i64()
            .map_or_else(|| Kind::Double(n.as_f64().unwrap_or_default()), Kind::Int),
        Json::String(s) => Kind::Text(s.clone()),
        Json::Array(a) => Kind::Array(ArrayValue {
            values: a.iter().map(from_json).collect(),
        }),
        Json::Object(o) => Kind::Map(MapValue {
            fields: object_fields(o),
        }),
    };
    Value { kind: Some(kind) }
}

pub fn object_fields(object: &Map<String, Json>) -> HashMap<String, Value> {
    object.iter().map(|(k, v)| (k.clone(), from_json(v))).collect()
}

/// A moment as a Firestore timestamp, for the one field that must be one (`expireAt`).
pub fn time(millis: i64) -> Value {
    let nanos = (millis.rem_euclid(1000) * 1_000_000) as i32;
    Value {
        kind: Some(Kind::Time(Timestamp {
            seconds: millis.div_euclid(1000),
            nanos,
        })),
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use serde_json::json;

    #[test]
    fn json_survives_the_round_trip() {
        let v = json!({"a": 1, "b": true, "c": [1.5, "x", null], "d": {"e": "f"}});
        assert_eq!(to_json(&from_json(&v)), v);
        assert_eq!(to_json(&time(1_234_567)), json!(1_234_567));
    }
}
