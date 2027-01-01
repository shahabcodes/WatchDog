//! Telling a plain website apart from a proxy or another way round a filter.
//!
//! The patterns are read from the hostname alone, because that is all a DNS
//! lookup gives, and it is all a proxy or VPN service needs to be recognised by.
//! Proxy sites come and go by the day, so this looks for the words they are built
//! from ("proxy", "unblock", a name ending in "vpn") and names a handful of the
//! best-known services, rather than trying to keep a list of every one. It is
//! deliberately cautious: it would rather miss a new proxy than call an ordinary
//! site one, so it matches whole hostname labels, not loose pieces of a word.

/// Why a visited site is worth telling a parent about.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum Concern {
    /// A web proxy or "unblocker": the child loads other sites through it.
    Proxy,
    /// A VPN, Tor gateway or other tool made to hide where the child goes.
    Anonymizer,
}

impl Concern {
    /// A short word for the server and the alert.
    pub fn word(self) -> &'static str {
        match self {
            Concern::Proxy => "proxy",
            Concern::Anonymizer => "anonymizer",
        }
    }
}

/// The bare hostname: lower-cased, without a trailing dot or a leading `www.`.
pub fn host_of(name: &str) -> String {
    let host = name.trim().trim_end_matches('.').to_ascii_lowercase();
    host.strip_prefix("www.").unwrap_or(&host).to_string()
}

// Well-known proxies whose name carries neither "proxy" nor "unblock", matched as
// a whole label so "hide.me" is caught but "slideshare.com" is not.
const PROXY_SITES: &[&str] = &[
    "hidester",
    "zalmos",
    "hide",
    "blockaway",
    "genmirror",
    "filterbypass",
    "hidemyass",
];
// Well-known VPN / Tor / anonymity tools whose name does not end in "vpn".
const ANONYMIZERS: &[&str] = &[
    "browsec",
    "hola",
    "psiphon",
    "vpnbook",
    "hotspotshield",
    "tunnelbear",
    "windscribe",
    "torproject",
    "tor2web",
    "zenmate",
    "betternet",
    "surfshark",
    "hoxx",
    "psiphon3",
];

/// What, if anything, to make of a hostname. Proxy wins over anonymizer when both fit.
pub fn concern(name: &str) -> Option<Concern> {
    let host = host_of(name);
    let labels: Vec<&str> = host.split('.').filter(|l| !l.is_empty()).collect();
    if labels.is_empty() {
        return None;
    }
    let has = |needle: &str| labels.iter().any(|l| l.contains(needle));
    let whole = |names: &[&str]| labels.iter().any(|l| names.contains(l));
    // "proxy"/"unblock" are distinctive enough to catch anywhere in a label.
    if has("proxy") || has("unblock") || whole(PROXY_SITES) {
        return Some(Concern::Proxy);
    }
    // "vpn" only where it ends a label (protonvpn, 1clickvpn), never inside one.
    if labels.iter().any(|l| l.ends_with("vpn")) || has("anonymiz") || has("anonymous") || whole(ANONYMIZERS) {
        return Some(Concern::Anonymizer);
    }
    None
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn the_bare_host_is_lower_cased_without_www_or_a_trailing_dot() {
        assert_eq!(host_of("WWW.Example.COM."), "example.com");
        assert_eq!(host_of(" proxy.orb "), "proxy.orb");
    }

    #[test]
    fn proxies_and_unblockers_are_caught_by_word_and_by_name() {
        for host in [
            "proxy.orb",
            "my-proxy.net",
            "proxy123.example",
            "www.croxyproxy.com",
            "unblocked.example",
            "site-unblocker.io",
            "freeproxy.world",
            "eu1.proxysite.com",
            "PROXY.ORB",
            "hide.me",
            "hidester.com",
        ] {
            assert_eq!(concern(host), Some(Concern::Proxy), "{host}");
        }
    }

    #[test]
    fn vpn_tor_and_other_hiders_are_anonymizers() {
        for host in [
            "1clickvpn.net",
            "app.protonvpn.com",
            "tor2web.org",
            "browsec.com",
            "myvpn.example",
            "nordvpn.com",
        ] {
            assert_eq!(concern(host), Some(Concern::Anonymizer), "{host}");
        }
    }

    #[test]
    fn everyday_sites_are_left_alone() {
        for host in [
            "github.com",
            "en.wikipedia.org",
            "api.openai.com",
            "youtube.com",
            "proximity.example", // not "proxy"
            "mail.google.com",
            "school.edu",
            "torrance.gov", // starts with "tor" but is not a Tor tool
            "toronto.ca",
            "slideshare.net", // contains "hide"? no — "slideshare", not the label "hide"
            "developer.android.com",
        ] {
            assert_eq!(concern(host), None, "{host}");
        }
    }

    #[test]
    fn an_empty_or_odd_name_is_no_concern() {
        assert_eq!(concern(""), None);
        assert_eq!(concern("."), None);
    }
}
