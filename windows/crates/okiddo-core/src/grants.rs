//! Extra time a parent gave, worked out from the asks (`TimeRequest.kt`, `GrantWindows.kt`).

use std::collections::HashMap;

const MINUTE: i64 = 60_000;
const DEFAULT_EXTRA_MINUTES: i64 = 15;
const DEFAULT_UNLOCK_MINUTES: i64 = 60;
/// The grants are worked out from this many of the newest asks.
pub const GRANT_REQUESTS: i32 = 20;

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum AskKind {
    MoreTime,
    UnlockApp,
    ExtendBedtime,
    UseInSchool,
    SupervisedAccess,
    LiftHours,
    AllowInstall,
}

impl AskKind {
    pub fn wire(self) -> &'static str {
        match self {
            Self::MoreTime => "MORE_TIME",
            Self::UnlockApp => "UNLOCK_APP",
            Self::ExtendBedtime => "EXTEND_BEDTIME",
            Self::UseInSchool => "USE_IN_SCHOOL",
            Self::SupervisedAccess => "SUPERVISED_ACCESS",
            Self::LiftHours => "LIFT_HOURS",
            Self::AllowInstall => "ALLOW_INSTALL",
        }
    }

    /// None for a kind this version doesn't know: it then opens nothing.
    pub fn of(wire: &str) -> Option<Self> {
        [
            Self::MoreTime,
            Self::UnlockApp,
            Self::ExtendBedtime,
            Self::UseInSchool,
            Self::SupervisedAccess,
            Self::LiftHours,
            Self::AllowInstall,
        ]
        .into_iter()
        .find(|k| k.wire() == wire)
    }

    /// Approving these changes a rule instead of giving time.
    fn changes_rule(self) -> bool {
        matches!(self, Self::SupervisedAccess | Self::LiftHours | Self::AllowInstall)
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum AskStatus {
    Pending,
    Approved,
    Denied,
}

impl AskStatus {
    /// Anything unknown is still waiting, never approved.
    pub fn of(wire: &str) -> Self {
        match wire {
            "APPROVED" => Self::Approved,
            "DENIED" => Self::Denied,
            _ => Self::Pending,
        }
    }
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Ask {
    pub id: String,
    pub kind: AskKind,
    pub app: String,
    pub label: String,
    pub minutes: i64,
    pub status: AskStatus,
    pub created_at: i64,
    pub responded_at: i64,
    pub grant_until: i64,
}

impl Ask {
    /// (approved at, until) for an approved ask that gives time.
    fn grant(&self) -> Option<(i64, i64)> {
        if self.status != AskStatus::Approved || self.kind.changes_rule() {
            return None;
        }
        let from = if self.responded_at > 0 {
            self.responded_at
        } else {
            self.created_at
        };
        if from <= 0 {
            return None;
        }
        let default = match self.kind {
            AskKind::MoreTime | AskKind::ExtendBedtime => DEFAULT_EXTRA_MINUTES,
            _ => DEFAULT_UNLOCK_MINUTES,
        };
        let minutes = if self.minutes > 0 { self.minutes } else { default };
        let until = if self.grant_until > 0 {
            self.grant_until
        } else {
            from.saturating_add(minutes.saturating_mul(MINUTE))
        };
        Some((from, until))
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
struct AppGrant {
    since: i64,
    until: i64,
}

#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct Grants {
    apps: HashMap<String, AppGrant>,
    focus_until: i64,
}

impl Grants {
    pub fn from_asks(asks: &[Ask]) -> Self {
        let mut out = Self::default();
        for ask in asks {
            let Some((since, until)) = ask.grant() else { continue };
            if ask.kind == AskKind::ExtendBedtime || ask.app.trim().is_empty() {
                out.focus_until = out.focus_until.max(until);
            } else if out.apps.get(&ask.app).is_none_or(|g| until > g.until) {
                out.apps.insert(ask.app.clone(), AppGrant { since, until });
            }
        }
        out
    }

    /// Whether [app] is let through now. An approval older than [changed_at] is void, so blocking
    /// an app again ends its extra time.
    pub fn app_allowed(&self, app: &str, now: i64, changed_at: i64) -> bool {
        self.apps
            .get(app)
            .is_some_and(|g| g.until > now && g.since >= changed_at)
    }

    pub fn app_until(&self, app: &str, now: i64, changed_at: i64) -> Option<i64> {
        self.app_allowed(app, now, changed_at).then(|| self.apps[app].until)
    }

    pub fn focus_lifted(&self, now: i64) -> bool {
        self.focus_until > now
    }

    pub fn focus_until(&self) -> i64 {
        self.focus_until
    }
}

#[cfg(test)]
pub(crate) mod tests {
    use super::*;

    pub fn approved(kind: AskKind, app: &str, minutes: i64, at: i64) -> Ask {
        Ask {
            id: String::new(),
            kind,
            app: app.into(),
            label: String::new(),
            minutes,
            status: AskStatus::Approved,
            created_at: at,
            responded_at: at,
            grant_until: 0,
        }
    }

    #[test]
    fn time_runs_from_the_answer_and_a_later_rule_change_ends_it() {
        let g = Grants::from_asks(&[approved(AskKind::MoreTime, "win.game", 15, 1_000)]);
        assert!(g.app_allowed("win.game", 1_000 + 15 * MINUTE - 1, 0));
        assert!(!g.app_allowed("win.game", 1_000 + 15 * MINUTE, 0));
        assert!(!g.app_allowed("win.game", 2_000, 1_001));
        assert!(!g.app_allowed("win.other", 2_000, 0));
    }

    #[test]
    fn only_an_approval_gives_time() {
        let mut ask = approved(AskKind::MoreTime, "win.game", 15, 1_000);
        ask.status = AskStatus::Pending;
        assert_eq!(Grants::from_asks(&[ask.clone()]), Grants::default());
        ask.status = AskStatus::of("SOMETHING_NEW");
        assert_eq!(Grants::from_asks(&[ask]), Grants::default());
        assert_eq!(
            Grants::from_asks(&[approved(AskKind::LiftHours, "win.game", 15, 1_000)]),
            Grants::default()
        );
    }

    #[test]
    fn an_answer_without_an_app_lifts_bedtime() {
        let g = Grants::from_asks(&[approved(AskKind::ExtendBedtime, "", 0, 1_000)]);
        assert!(g.focus_lifted(1_000 + 14 * MINUTE));
        assert!(!g.focus_lifted(1_000 + 15 * MINUTE));
    }

    #[test]
    fn the_longest_grant_counts() {
        let g = Grants::from_asks(&[
            approved(AskKind::MoreTime, "win.game", 5, 9_000),
            approved(AskKind::UnlockApp, "win.game", 0, 1_000),
        ]);
        assert_eq!(g.app_until("win.game", 9_001, 0), Some(1_000 + 60 * MINUTE));
    }
}
