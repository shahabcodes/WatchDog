use crate::LinkError;

/// Which Firebase project, and where it is.
#[derive(Debug, Clone)]
pub struct Config {
    pub project: String,
    pub api_key: String,
    pub region: String,
    /// A local test server, or None for the real one.
    pub emulator: Option<Emulator>,
}

/// A local test server's addresses, each "host:port".
#[derive(Debug, Clone)]
pub struct Emulator {
    pub auth: String,
    pub firestore: String,
    pub functions: String,
    pub storage: String,
}

impl Config {
    /// The server this program was built for (`OKIDDO_PROJECT` and `OKIDDO_API_KEY` when building);
    /// the local test server when it was built for none.
    pub fn built() -> Self {
        match (option_env!("OKIDDO_PROJECT"), option_env!("OKIDDO_API_KEY")) {
            (Some(project), Some(key)) => Self::real(project, key),
            _ => Self::local(),
        }
    }

    fn real(project: &str, key: &str) -> Self {
        Self {
            project: project.into(),
            api_key: key.into(),
            region: "us-central1".into(),
            emulator: None,
        }
    }

    /// The Windows app's own test server (`firebase.windows.json`). A project whose name starts with
    /// "demo-" exists only there, so nothing can reach the real one by mistake.
    pub fn local() -> Self {
        let at = |port: u16| format!("127.0.0.1:{port}");
        Self {
            project: "demo-okiddo".into(),
            api_key: "local".into(),
            region: "us-central1".into(),
            emulator: Some(Emulator {
                auth: at(19099),
                firestore: at(18080),
                functions: at(15001),
                storage: at(19199),
            }),
        }
    }

    pub(crate) fn database(&self) -> String {
        format!("projects/{}/databases/(default)", self.project)
    }

    pub(crate) fn sign_in_url(&self, call: &str) -> String {
        let base = self.auth_base("identitytoolkit.googleapis.com");
        format!("{base}/v1/accounts:{call}?key={}", self.api_key)
    }

    pub(crate) fn refresh_url(&self) -> String {
        format!(
            "{}/v1/token?key={}",
            self.auth_base("securetoken.googleapis.com"),
            self.api_key
        )
    }

    fn auth_base(&self, host: &str) -> String {
        self.emulator
            .as_ref()
            .map_or_else(|| format!("https://{host}"), |e| format!("http://{}/{host}", e.auth))
    }

    pub(crate) fn function_url(&self, name: &str) -> String {
        match &self.emulator {
            Some(e) => format!("http://{}/{}/{}/{name}", e.functions, self.project, self.region),
            None => format!("https://{}-{}.cloudfunctions.net/{name}", self.region, self.project),
        }
    }

    pub(crate) fn firestore_url(&self) -> String {
        self.emulator.as_ref().map_or_else(
            || "https://firestore.googleapis.com".into(),
            |e| format!("http://{}", e.firestore),
        )
    }

    /// The HTTPS client for sign-in and functions.
    pub fn http(&self) -> Result<reqwest::Client, LinkError> {
        reqwest::Client::builder()
            .timeout(std::time::Duration::from_secs(20))
            .connect_timeout(std::time::Duration::from_secs(10))
            .build()
            .map_err(|e| LinkError::Other(e.to_string()))
    }
}

#[cfg(test)]
#[allow(clippy::unwrap_used)]
mod tests {
    use super::*;
    use crate::auth::Auth;

    #[test]
    fn the_real_server_is_only_asked_over_https() {
        let real = Config::real("some-project", "key");
        for url in [
            real.sign_in_url("signUp"),
            real.refresh_url(),
            real.function_url("startPairing"),
            real.firestore_url(),
        ] {
            assert!(url.starts_with("https://"), "{url}");
        }
        assert!(real.function_url("startPairing").contains("us-central1-some-project"));
        // Nothing in this workspace's own builds reaches it.
        assert!(Config::built().emulator.is_some() || option_env!("OKIDDO_PROJECT").is_some());
    }

    /// The way to Google's servers works from this program: a made-up key is refused there, which
    /// is an answer and not a broken connection. `-- --ignored`, needs the internet.
    #[tokio::test]
    #[ignore = "needs the internet"]
    async fn googles_servers_answer() {
        let config = Config::real("demo-okiddo", "made-up");
        let made = Auth::sign_up(config.clone(), config.http().unwrap()).await;
        assert!(
            matches!(made, Err(LinkError::Refused(_) | LinkError::Other(_))),
            "{:?}",
            made.err()
        );
    }
}
