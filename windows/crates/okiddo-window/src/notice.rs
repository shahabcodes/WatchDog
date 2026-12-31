//! What is said while the window is closed: Windows' own notifications, and sounds.

use crate::look::Look;
use serde_json::Value;
use std::path::Path;
use windows::Data::Xml::Dom::XmlDocument;
use windows::Foundation::TypedEventHandler;
use windows::UI::Notifications::{ToastNotification, ToastNotificationManager, ToastNotifier};
use windows::Win32::Foundation::SYSTEMTIME;
use windows::Win32::Media::Audio::{PlaySoundW, SND_ALIAS, SND_ASYNC, SND_FILENAME, SND_LOOP, SND_NODEFAULT};
use windows::Win32::System::Registry::{HKEY_CURRENT_USER, REG_SZ, RegSetKeyValueW};
use windows::Win32::System::Time::{FileTimeToSystemTime, SystemTimeToTzSpecificLocalTime};
use windows::core::{HSTRING, PCWSTR, w};

const ME: &str = "Okiddo.Kids";
const MINUTES_PER_HOUR: i64 = 60;

/// The title and the line of a notification.
pub type Said = (String, String);

fn dur(look: &Look, m: i64) -> String {
    let (h, r) = ((m / MINUTES_PER_HOUR).to_string(), (m % MINUTES_PER_HOUR).to_string());
    match (m / MINUTES_PER_HOUR, m % MINUTES_PER_HOUR) {
        (0, _) => look.say("kv_dur_min", &[&r]),
        (_, 0) => look.say("kv_dur_h", &[&h]),
        _ => look.say("kv_dur_h_min", &[&h, &r]),
    }
}

/// "9:30 PM" at this PC.
fn clock(look: &Look, millis: i64) -> String {
    const EPOCH: i64 = 11_644_473_600_000;
    let ticks = ((millis + EPOCH) * 10_000) as u64;
    let time = windows::Win32::Foundation::FILETIME {
        dwLowDateTime: ticks as u32,
        dwHighDateTime: (ticks >> 32) as u32,
    };
    let (mut utc, mut local) = (SYSTEMTIME::default(), SYSTEMTIME::default());
    let made = unsafe {
        FileTimeToSystemTime(&time, &mut utc).and_then(|()| SystemTimeToTzSpecificLocalTime(None, &utc, &mut local))
    };
    if made.is_err() {
        return String::new();
    }
    let half = look.say(if local.wHour < 12 { "kx_time_am" } else { "kx_time_pm" }, &[]);
    let hour = if local.wHour % 12 == 0 { 12 } else { local.wHour % 12 };
    match local.wMinute {
        0 => format!("{hour} {half}"),
        m => format!("{hour}:{m:02} {half}"),
    }
}

fn answer(look: &Look, n: &Value) -> Said {
    let (label, minutes) = (
        n["label"].as_str().unwrap_or_default(),
        n["minutes"].as_i64().unwrap_or(0),
    );
    let time = dur(look, minutes);
    if n["yes"] != true {
        return (
            look.say("kv_not_right_now", &[]),
            look.say("k_your_parent_said_not_now_you_can", &[]),
        );
    }
    let line = look.say(
        if n["asked"] == true {
            "kq_they_said_yes"
        } else {
            "kr_a_parent_gave_you_more_time"
        },
        &[],
    );
    let title = match (n["ask"].as_str().unwrap_or_default(), minutes > 0, label.is_empty()) {
        ("EXTEND_BEDTIME", ..) => look.say("kr_you_can_stay_up_x_longer", &[&time]),
        (_, true, false) => look.say("kr_you_got_x_of_x", &[&time, label]),
        (_, true, true) => look.say("kr_you_got_x", &[&time]),
        (_, false, false) => look.say("kv_x_is_open_again", &[label]),
        _ => return (line, String::new()),
    };
    (title, line)
}

/// The words for a piece of news, or None for one that only the window shows.
pub fn words(look: &Look, n: &Value) -> Option<Said> {
    let label = n["label"].as_str().unwrap_or_default();
    let minutes = n["minutes"].as_i64().unwrap_or(0);
    let open = || look.say("pc_open", &[]);
    Some(match n["kind"].as_str()? {
        "left" => (
            look.say("pc_x_min_left", &[&minutes.to_string(), label]),
            look.say("pc_save_your_work", &[]),
        ),
        "watched" => (look.say("kw_parent_can_see_screenshots_of_x", &[label]), String::new()),
        "rule" => {
            let key = match n["what"].as_str()? {
                "limit" => {
                    return Some((
                        look.say("kw_your_rules_changed", &[]),
                        look.say("kw_parent_set_a_limit_on_x", &[&dur(look, minutes), label]),
                    ));
                }
                "blocked" => "kw_parent_blocked_x",
                "unblocked" => "kw_parent_unblocked_x",
                "no_limit" => "kw_parent_removed_the_daily_limit_on_x",
                "removed" => "kw_parent_removed_the_rule_on_x",
                "rule" => "kw_parent_set_a_rule_on_x",
                _ => "kw_parent_changed_the_rule_on_x",
            };
            (look.say("kw_your_rules_changed", &[]), look.say(key, &[label]))
        }
        "close_apps" => {
            let until = clock(look, n["until"].as_i64().unwrap_or(0));
            (
                look.say("kw_apps_are_closed_for_now", &[]),
                look.say("kr_they_open_again_at_x_calls_still_work", &[&until]),
            )
        }
        "apps_back" => (
            look.say("kr_screen_time_is_back", &[]),
            look.say("kr_parent_opened_the_apps_again", &[]),
        ),
        "rest_times" => (
            look.say("kw_your_rules_changed", &[]),
            look.say("kw_parent_changed_focus_times", &[]),
        ),
        "answer" => answer(look, n),
        "joining" => (
            look.say("pc_a_parent_wants_to_join", &[]),
            look.say("pc_open_to_answer", &[]),
        ),
        "ring" if n["on"] == true => {
            let message = n["message"].as_str().filter(|m| !m.is_empty());
            (
                look.say("kv_your_family_is_ringing_you", &[]),
                message.map_or_else(open, str::to_string),
            )
        }
        _ => return None,
    })
}

fn escaped(text: &str) -> String {
    text.chars()
        .filter(|c| !c.is_control())
        .map(|c| match c {
            '&' => "&amp;".to_string(),
            '<' => "&lt;".to_string(),
            '>' => "&gt;".to_string(),
            '"' => "&quot;".to_string(),
            c => c.to_string(),
        })
        .collect()
}

pub struct Teller {
    way: Option<ToastNotifier>,
}

impl Teller {
    /// Gives Windows the name and picture that stand above each notification.
    pub fn new(name: &str, picture: &Path) -> Self {
        let key = HSTRING::from(format!(r"Software\Classes\AppUserModelId\{ME}"));
        let set = |what: PCWSTR, text: &str| {
            let text: Vec<u16> = text.encode_utf16().chain([0]).collect();
            let _ = unsafe {
                RegSetKeyValueW(
                    HKEY_CURRENT_USER,
                    &key,
                    what,
                    REG_SZ.0,
                    Some(text.as_ptr().cast()),
                    (text.len() * 2) as u32,
                )
            };
        };
        set(w!("DisplayName"), name);
        set(w!("IconUri"), &picture.to_string_lossy());
        Self {
            way: ToastNotificationManager::CreateToastNotifierWithId(&HSTRING::from(ME)).ok(),
        }
    }

    /// Shows [said]; [clicked] runs when it is pressed. The sound is played apart, so that it is
    /// heard when Windows holds notifications back during a game.
    pub fn show(&self, said: &Said, clicked: impl Fn() + Send + Sync + 'static) -> windows::core::Result<()> {
        let xml = format!(
            r#"<toast><visual><binding template="ToastGeneric"><text>{}</text><text>{}</text></binding></visual><audio silent="true"/></toast>"#,
            escaped(&said.0),
            escaped(&said.1)
        );
        let doc = XmlDocument::new()?;
        doc.LoadXml(&HSTRING::from(xml))?;
        let toast = ToastNotification::CreateToastNotification(&doc)?;
        toast.Activated(&TypedEventHandler::new(move |_, _| {
            clicked();
            Ok(())
        }))?;
        self.way.as_ref().map_or(Ok(()), |w| w.Show(&toast))
    }
}

/// A short sound, the one Windows has for a notification.
pub fn chime() {
    let _ = unsafe { PlaySoundW(w!("SystemNotification"), None, SND_ALIAS | SND_ASYNC | SND_NODEFAULT) };
}

/// Rings until [hush].
pub fn ring() {
    let windows = std::env::var("SystemRoot").unwrap_or_else(|_| r"C:\Windows".into());
    let sound = HSTRING::from(format!(r"{windows}\Media\Ring01.wav"));
    let _ = unsafe { PlaySoundW(&sound, None, SND_FILENAME | SND_ASYNC | SND_LOOP) };
}

pub fn hush() {
    let _ = unsafe { PlaySoundW(None, None, SND_ASYNC) };
}

#[cfg(test)]
mod tests {
    use super::*;
    use serde_json::json;

    #[test]
    fn every_kind_of_news_has_its_words_in_both_languages() {
        let folder = std::env::temp_dir().join(format!("okiddo-look-{}", std::process::id()));
        std::fs::create_dir_all(&folder).unwrap();
        let mut look = Look::open(&folder);
        for lang in ["en", "ar"] {
            look.set(&json!({"lang": lang}));
            let mut all = vec![
                json!({"kind": "left", "label": "Game", "minutes": 5}),
                json!({"kind": "watched", "label": "Game"}),
                json!({"kind": "close_apps", "until": 1_800_000_000_000_i64}),
                json!({"kind": "apps_back"}),
                json!({"kind": "rest_times"}),
                json!({"kind": "joining"}),
                json!({"kind": "ring", "on": true}),
                json!({"kind": "answer", "yes": false}),
                json!({"kind": "answer", "yes": true, "asked": true, "ask": "MORE_TIME", "label": "Game", "minutes": 15}),
                json!({"kind": "answer", "yes": true, "ask": "EXTEND_BEDTIME", "minutes": 15}),
                json!({"kind": "answer", "yes": true, "ask": "LIFT_HOURS", "label": "Game", "minutes": 0}),
            ];
            for what in [
                "blocked",
                "unblocked",
                "limit",
                "no_limit",
                "removed",
                "rule",
                "changed",
            ] {
                all.push(json!({"kind": "rule", "what": what, "label": "Game", "minutes": 90}));
            }
            for n in all {
                let (title, line) = words(&look, &n).unwrap();
                assert!(!title.is_empty() && !(title + &line).contains('%'), "{lang} {n}");
            }
        }
        assert!(words(&look, &json!({"kind": "closed"})).is_none());
        std::fs::remove_dir_all(folder).unwrap();
    }

    #[test]
    fn names_cannot_break_a_notification() {
        assert_eq!(escaped("<a & \"b\">\n"), "&lt;a &amp; &quot;b&quot;&gt;");
    }
}
