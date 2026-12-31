//! The child's sign-in. A PC starts as an account of its own without an email, as a phone does,
//! and that account becomes the child's device once a parent links it.

use crate::{Config, LinkError};
use serde_json::{Value, json};
use std::time::{Duration, Instant};
use tokio::sync::Mutex;

/// Renewed this long before it runs out.
const RENEW_BEFORE: Duration = Duration::from_secs(300);

/// What must be kept (sealed) to stay signed in.
#[derive(Clone, PartialEq, Eq)]
pub struct Session {
    pub uid: String,
    pub refresh_token: String,
}

struct Token {
    id_token: String,
    renew_at: Instant,
}

pub struct Auth {
    config: Config,
    http: reqwest::Client,
    session: Session,
    token: Mutex<Option<Token>>,
}

fn field(v: &Value, name: &str) -> Result<String, LinkError> {
    v[name]
        .as_str()
        .map(Into::into)
        .ok_or_else(|| LinkError::Other(format!("sign-in answer without {name}")))
}

fn token(v: &Value, id: &str, expires: &str) -> Result<Token, LinkError> {
    let seconds = v[expires].as_str().and_then(|s| s.parse().ok()).unwrap_or(3600);
    let life = Duration::from_secs(seconds).saturating_sub(RENEW_BEFORE);
    Ok(Token {
        id_token: field(v, id)?,
        renew_at: Instant::now() + life,
    })
}

async fn answer(response: reqwest::Response) -> Result<Value, LinkError> {
    let status = response.status();
    let body: Value = response.json().await.unwrap_or_default();
    if status.is_success() {
        return Ok(body);
    }
    if status.is_server_error() || status.as_u16() == 429 {
        return Err(LinkError::Offline(format!("sign-in server answered {status}")));
    }
    // "TOKEN_EXPIRED", "USER_NOT_FOUND" and the like: only a new sign-in helps.
    let code = body["error"]["message"].as_str().unwrap_or_default();
    const ENDED: [&str; 5] = [
        "TOKEN_EXPIRED",
        "USER_DISABLED",
        "USER_NOT_FOUND",
        "INVALID_REFRESH_TOKEN",
        "INVALID_GRANT",
    ];
    Err(if ENDED.iter().any(|e| code.starts_with(e)) {
        LinkError::SignedOut
    } else {
        LinkError::Other(format!("sign-in answered {status} {code}"))
    })
}

impl Auth {
    pub fn resume(config: Config, http: reqwest::Client, session: Session) -> Self {
        Self {
            config,
            http,
            session,
            token: Mutex::new(None),
        }
    }

    /// A new account for this PC.
    pub async fn sign_up(config: Config, http: reqwest::Client) -> Result<Self, LinkError> {
        let url = config.sign_in_url("signUp");
        let body = answer(http.post(url).json(&json!({"returnSecureToken": true})).send().await?).await?;
        let session = Session {
            uid: field(&body, "localId")?,
            refresh_token: field(&body, "refreshToken")?,
        };
        let first = token(&body, "idToken", "expiresIn")?;
        Ok(Self {
            config,
            http,
            session,
            token: Mutex::new(Some(first)),
        })
    }

    pub fn session(&self) -> &Session {
        &self.session
    }

    pub fn uid(&self) -> &str {
        &self.session.uid
    }

    /// A valid token, renewed when needed. Callers at the same time share one renewal.
    pub async fn id_token(&self) -> Result<String, LinkError> {
        let mut held = self.token.lock().await;
        if let Some(t) = held.as_ref().filter(|t| Instant::now() < t.renew_at) {
            return Ok(t.id_token.clone());
        }
        let form = [
            ("grant_type", "refresh_token"),
            ("refresh_token", &self.session.refresh_token),
        ];
        let body = answer(self.http.post(self.config.refresh_url()).form(&form).send().await?).await?;
        let fresh = token(&body, "id_token", "expires_in")?;
        let id = fresh.id_token.clone();
        *held = Some(fresh);
        Ok(id)
    }

    /// The server refused the token: get another one next time.
    pub async fn forget_token(&self) {
        *self.token.lock().await = None;
    }
}
