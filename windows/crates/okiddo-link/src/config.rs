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
