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

// Cloud and CDN back-ends that apps reach in the background. Their machine-made
// names routinely carry "proxy" (an api-proxy gateway), "vpn" and the like, yet
// none is the proxy or anonymiser a child would visit — those live on their own
// named domains. A site under one of these is left alone, so an ordinary app
// (Netflix, a game, a bank) raises no false alarm. Matched as a domain suffix,
// on a label boundary, so "amazonaws.com" covers "x.elb.us-east-2.amazonaws.com"
// but never a site that merely ends in those letters.
const INFRA_SUFFIXES: &[&str] = &[
    "amazonaws.com",
    "cloudfront.net",
    "akamai.net",
    "akamaiedge.net",
    "akamaihd.net",
    "akamaized.net",
    "edgekey.net",
    "edgesuite.net",
    "fastly.net",
    "fastlylb.net",
    "azureedge.net",
    "azurefd.net",
    "azurewebsites.net",
    "trafficmanager.net",
    "cloudapp.azure.com",
    "googleusercontent.com",
    "googleapis.com",
    "gstatic.com",
    "googlevideo.com",
    "1e100.net",
    "appspot.com",
];

/// Is `host` the domain `suffix`, or a name under it (on a label boundary)?
fn under(host: &str, suffix: &str) -> bool {
    host == suffix
        || (host.len() > suffix.len()
            && host.ends_with(suffix)
            && host.as_bytes()[host.len() - suffix.len() - 1] == b'.')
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
    // A back-end under a cloud or CDN domain is an ordinary app's plumbing, not a
    // site the child chose to open. Never alarm on it, whatever its name spells.
    if INFRA_SUFFIXES.iter().any(|s| under(&host, s)) {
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
    fn cloud_and_cdn_back_ends_never_alarm_even_when_the_name_spells_a_concern() {
        for host in [
            // The real Netflix look-ups that set this off.
            "apiproxy-website-nlb-prod-1-f5850ec0efac7a.elb.us-east-2.amazonaws.com",
            "apiproxy-logging-s4-164762ccd0989fc7.elb.us-east-2.amazonaws.com",
            "apiproxy-log-nlb-1f304af4d3ac01a4.elb.us-east-2.amazonaws.com",
            // Other back-ends whose generated names happen to spell a concern.
            "proxy-internal-123.cloudfront.net",
            "vpn-gw.azurewebsites.net",
            "unblock-cache.fastly.net",
            "amazonaws.com",
        ] {
            assert_eq!(concern(host), None, "{host}");
        }
    }

    #[test]
    fn a_proxy_on_its_own_domain_is_still_caught() {
        // The skip is for cloud plumbing only; a proxy on a named domain still alarms,
        // even on a sub-domain.
        assert_eq!(concern("proxy.example.com"), Some(Concern::Proxy));
        assert_eq!(concern("unblock.some-site.org"), Some(Concern::Proxy));
        // A name that merely ends in the same letters is not under the infra domain.
        assert_eq!(concern("notamazonaws.com"), None); // no concern word anyway
        assert_eq!(concern("proxy-notamazonaws.com"), Some(Concern::Proxy));
    }

    #[test]
    fn an_empty_or_odd_name_is_no_concern() {
        assert_eq!(concern(""), None);
        assert_eq!(concern("."), None);
    }
}
