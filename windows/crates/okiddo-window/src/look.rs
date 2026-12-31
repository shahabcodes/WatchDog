//! The language and look chosen in the window, and its words for the notices.

use crate::pages::MADE;
use serde_json::{Value, json};
use std::path::{Path, PathBuf};
use windows::Win32::Globalization::GetUserDefaultUILanguage;
use windows::Win32::System::Registry::{HKEY_CURRENT_USER, RRF_RT_REG_DWORD, RegGetValueW};
use windows::core::w;

const ARABIC: u16 = 0x01;
const CHOICES: [(&str, &[&str]); 3] = [
    ("lang", &["auto", "en", "ar"]),
    ("look", &["auto", "light", "dark"]),
    ("size", &["1", "1.15"]),
];

pub struct Look {
    file: PathBuf,
    kept: Value,
    words: Value,
}

/// Only choices the window really has; the first of each where it isn't one.
fn cleaned(v: &Value) -> Value {
    let one = |(name, all): (&str, &[&str])| {
        let chosen = all.iter().find(|c| v[name] == **c).unwrap_or(&all[0]);
        (name.to_string(), json!(chosen))
    };
    Value::Object(CHOICES.into_iter().map(one).collect())
}

/// Windows' own choice of dark for apps.
fn windows_is_dark() -> bool {
    let (mut light, mut size) = (1u32, size_of::<u32>() as u32);
    let key = w!(r"Software\Microsoft\Windows\CurrentVersion\Themes\Personalize");
    let out = Some((&raw mut light).cast());
    let read = unsafe {
        RegGetValueW(
            HKEY_CURRENT_USER,
            key,
            w!("AppsUseLightTheme"),
            RRF_RT_REG_DWORD,
            None,
            out,
            Some(&mut size),
        )
    };
    read.is_ok() && light == 0
}

impl Look {
    pub fn open(folder: &Path) -> Self {
        let file = folder.join("look.json");
        let kept = std::fs::read(&file).ok().and_then(|b| serde_json::from_slice(&b).ok());
        let made = MADE
            .trim_start_matches("const MADE = ")
            .trim_end()
            .trim_end_matches(';');
        let made: Value = serde_json::from_str(made).unwrap_or_default();
        Self {
            file,
            kept: cleaned(&kept.unwrap_or_default()),
            words: made["words"].clone(),
        }
    }

    pub fn set(&mut self, v: &Value) {
        self.kept = cleaned(v);
        // Not kept is only a look lost.
        let _ = std::fs::write(&self.file, self.kept.to_string());
    }

    pub fn to_json(&self) -> Value {
        let mut v = self.kept.clone();
        v["version"] = env!("CARGO_PKG_VERSION").into();
        v
    }

    pub fn arabic(&self) -> bool {
        let windows = || unsafe { GetUserDefaultUILanguage() } & 0x3ff == ARABIC;
        self.kept["lang"] == "ar" || self.kept["lang"] == "auto" && windows()
    }

    pub fn dark(&self) -> bool {
        self.kept["look"] == "dark" || self.kept["look"] == "auto" && windows_is_dark()
    }

    /// The words for [key] with [args] in their places.
    pub fn say(&self, key: &str, args: &[&str]) -> String {
        let lang = if self.arabic() { "ar" } else { "en" };
        let mut text = self.words[lang][key].as_str().unwrap_or_default().to_string();
        for (i, a) in args.iter().enumerate() {
            text = text.replace(&format!("%{}$s", i + 1), a);
        }
        text
    }
}
