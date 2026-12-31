//! The programs this PC has shown so far. It gives each one its name in the rules, and notices a
//! new one. A game that gets another file name keeps its rule: the disk still knows the file.

use okiddo_core::codec::InstalledApp;
use okiddo_core::crypto::{b64, hex, sha256};
use okiddo_windows::apps;
use okiddo_windows::program::{FileMark, app_id, file_mark, of_windows};
use serde::{Deserialize, Serialize};
use serde_json::Value;
use std::collections::BTreeMap;
use std::path::{Path, PathBuf};
use std::sync::{Mutex, MutexGuard, PoisonError};

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct App {
    pub label: String,
    pub path: PathBuf,
    pub created: i64,
    pub size: u64,
    pub of_windows: bool,
    /// In the Start menu.
    pub listed: bool,
    /// A PNG as base64, or empty.
    pub icon: String,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
pub struct Known {
    /// When Okiddo first ran here; what is older was there already.
    since: i64,
    pub apps: BTreeMap<String, App>,
    files: BTreeMap<String, String>,
    /// New apps the parents haven't been told of yet.
    pub fresh: BTreeMap<String, App>,
    #[serde(skip)]
    pub changed: bool,
}

const MARK: usize = 6;
/// Icons must fit into one document with room to spare.
const MOST_ICONS: usize = 550_000;

impl Known {
    pub fn started(mut self, now: i64) -> Self {
        if self.since == 0 {
            self.since = now;
        }
        self.changed = true;
        self
    }

    /// The program's name in the rules.
    pub fn name(&mut self, path: &Path, label: &str, mark: Option<FileMark>) -> String {
        if let Some(app) = mark.as_ref().and_then(|m| self.files.get(&m.id)) {
            return app.clone();
        }
        let mut app = app_id(path);
        let mut copied = false;
        // A copy under another name: the same maker's name inside and exactly as big.
        if let Some(m) = mark.as_ref().filter(|m| m.size > 0 && !self.apps.contains_key(&app)) {
            let same = self
                .apps
                .iter()
                .find(|(_, a)| a.size == m.size && (a.label == label || m.hidden));
            if let Some((known, _)) = same {
                app.clone_from(known);
                copied = true;
            }
        }
        // The same file name with another maker's name inside is another program.
        if !copied
            && self
                .apps
                .get(&app)
                .is_some_and(|known| known.label != label && known.path != path)
        {
            app = format!("{app}_{}", hex(&sha256(label.as_bytes())[..MARK / 2]));
        }
        if let Some(m) = &mark {
            self.files.insert(m.id.clone(), app.clone());
        }
        if !self.apps.contains_key(&app) {
            // A date can be set back, but that is a change too. Without any it is new.
            let new_here = mark.as_ref().is_none_or(|m| m.created.max(m.changed) > self.since);
            let (created, size) = mark.map_or((self.since, 0), |m| (m.created, m.size));
            let new = App {
                label: label.into(),
                path: path.into(),
                created,
                size,
                of_windows: of_windows(path),
                listed: false,
                icon: String::new(),
            };
            if new_here && !new.of_windows {
                self.fresh.insert(app.clone(), new.clone());
            }
            self.apps.insert(app.clone(), new);
            self.changed = true;
        }
        app
    }

    /// The Start menu's programs, and icons for them and for those used.
    pub fn scan(this: &Mutex<Self>, menus: &[PathBuf]) {
        apps::prepare_thread();
        let found = apps::installed(menus);
        let named: Vec<(String, PathBuf)> = found
            .into_iter()
            .filter_map(|i| {
                let mark = file_mark(&i.path)?;
                Some((lock(this).name(&i.path, &i.label, Some(mark)), i.path))
            })
            .collect();
        {
            let mut known = lock(this);
            for (app, a) in &mut known.apps {
                a.listed = named.iter().any(|(n, _)| n == app);
            }
        }
        Self::draw(this);
    }

    /// Icons that are still missing. Drawn without holding the list up.
    pub fn draw(this: &Mutex<Self>) {
        let bare: Vec<(String, PathBuf)> = {
            let known = lock(this);
            let used: usize = known.apps.values().map(|a| a.icon.len()).sum();
            if used > MOST_ICONS {
                return;
            }
            let bare = known.apps.iter().filter(|(_, a)| a.icon.is_empty());
            bare.map(|(app, a)| (app.clone(), a.path.clone())).collect()
        };
        for (app, path) in bare {
            // "-" is one without an icon, so it isn't tried again.
            let icon = apps::icon(&path).map_or_else(|| "-".to_string(), |i| b64(&i));
            let mut known = lock(this);
            if let Some(a) = known.apps.get_mut(&app) {
                a.icon = icon;
                known.changed = true;
            }
        }
    }

    pub fn inventory(&self) -> Vec<InstalledApp> {
        let all = self.apps.iter().filter(|(_, a)| a.listed || !a.of_windows);
        all.map(|(app, a)| InstalledApp {
            app: app.clone(),
            label: a.label.clone(),
            icon: a.icon.trim_start_matches('-').into(),
            installed_at: a.created,
            preinstalled: a.of_windows,
        })
        .collect()
    }

    pub fn icons(&self) -> Value {
        let all = self.apps.iter().filter(|(_, a)| a.icon.len() > 1);
        Value::Object(all.map(|(app, a)| (app.clone(), a.icon.clone().into())).collect())
    }
}

/// The list is only names: one left half-changed by a panic is still good to read.
pub fn lock(this: &Mutex<Known>) -> MutexGuard<'_, Known> {
    this.lock().unwrap_or_else(PoisonError::into_inner)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn mark(id: &str, created: i64) -> Option<FileMark> {
        Some(FileMark {
            id: id.into(),
            size: created as u64,
            created,
            changed: created,
            hidden: false,
        })
    }

    #[test]
    fn another_file_name_does_not_shake_off_a_rule() {
        let mut k = Known::default().started(100);
        let game = Path::new("C:\\Games\\game.exe");
        assert_eq!(k.name(game, "Game", mark("1", 50)), "win.game");
        assert_eq!(
            k.name(Path::new("C:\\Games\\homework.exe"), "Game", mark("1", 50)),
            "win.game"
        );
        assert!(k.fresh.is_empty());
    }

    #[test]
    fn a_renamed_copy_of_a_game_is_still_that_game() {
        let mut k = Known::default().started(100);
        let of = |id: &str, created| {
            Some(FileMark {
                id: id.into(),
                size: 7_000,
                created,
                changed: created,
                hidden: false,
            })
        };
        k.name(Path::new("C:\\Games\\game.exe"), "Game", of("1", 50));
        assert_eq!(k.name(Path::new("D:\\maths.exe"), "Game", of("2", 300)), "win.game");
    }

    #[test]
    fn hiding_a_file_or_its_age_does_not_help() {
        let mut k = Known::default().started(100);
        let of = |id: &str, changed, hidden| {
            Some(FileMark {
                id: id.into(),
                size: 7_000,
                created: 50,
                changed,
                hidden,
            })
        };
        k.name(Path::new("C:\\Games\\game.exe"), "Game", of("1", 50, false));
        assert_eq!(
            k.name(Path::new("D:\\maths.exe"), "maths", of("2", 300, true)),
            "win.game"
        );
        k.name(
            Path::new("D:\\old.exe"),
            "Old",
            mark("3", 50).map(|m| FileMark { changed: 300, ..m }),
        );
        k.name(Path::new("D:\\closed.exe"), "closed", None);
        assert_eq!(k.fresh.keys().collect::<Vec<_>>(), ["win.closed", "win.old"]);
    }

    #[test]
    fn a_copy_under_an_allowed_name_is_a_new_app() {
        let mut k = Known::default().started(100);
        k.name(Path::new("C:\\Office\\word.exe"), "Word", mark("1", 50));
        let posing = k.name(Path::new("C:\\Games\\word.exe"), "Game", mark("2", 200));
        assert_ne!(posing, "win.word");
        assert_eq!(k.fresh.keys().collect::<Vec<_>>(), [&posing]);
        // An update of the real one is still the same app.
        assert_eq!(
            k.name(Path::new("C:\\Office\\2\\word.exe"), "Word", mark("3", 300)),
            "win.word"
        );
    }
}
