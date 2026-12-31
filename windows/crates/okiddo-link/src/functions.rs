//! Cloud Functions, called the way the phones' Firebase library calls them.

use crate::auth::Auth;
use crate::{Config, LinkError};
use serde_json::{Value, json};
use std::sync::Arc;

pub struct Functions {
    config: Config,
    http: reqwest::Client,
    auth: Arc<Auth>,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct PairingCode {
    pub code: String,
    pub expires_at: i64,
}

impl Functions {
    pub fn new(config: Config, http: reqwest::Client, auth: Arc<Auth>) -> Self {
        Self { config, http, auth }
    }

    pub async fn call(&self, name: &str, data: Value) -> Result<Value, LinkError> {
        let response = self
            .http
            .post(self.config.function_url(name))
            .bearer_auth(self.auth.id_token().await?)
            .json(&json!({"data": data}))
            .send()
            .await?;
        let status = response.status();
        let mut body: Value = response.json().await.unwrap_or_default();
        if status.is_success() {
            return Ok(body["result"].take());
        }
        let error = &body["error"];
        let message = error["message"].as_str().unwrap_or_default();
        if error.is_null() || message == "INTERNAL" {
            return Err(LinkError::Offline(format!("{name} answered {status}")));
        }
        if status.as_u16() == 401 {
            self.auth.forget_token().await;
        }
        let reason = error["details"]["reason"]
            .as_str()
            .or(error["status"].as_str())
            .unwrap_or_default();
        Err(LinkError::Said {
            reason: reason.into(),
            message: message.into(),
        })
    }

    /// A fresh code for a parent to type. It replaces any earlier one.
    pub async fn start_pairing(&self) -> Result<PairingCode, LinkError> {
        let v = self.call("startPairing", json!({})).await?;
        let code = v["code"]
            .as_str()
            .ok_or_else(|| LinkError::Other("no code in the answer".into()))?;
        Ok(PairingCode {
            code: code.into(),
            expires_at: v["expiresAtMillis"].as_i64().unwrap_or_default(),
        })
    }

    pub async fn answer_parent(&self, parent: &str, approve: bool) -> Result<(), LinkError> {
        self.call(
            "respondToParentRequest",
            json!({"parentId": parent, "approve": approve}),
        )
        .await
        .map(drop)
    }
}
