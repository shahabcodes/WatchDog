//! Whether an app may be open now, and why not (`BlockDecider.kt`).

use crate::focus::{Focus, FocusKind};
use crate::grants::Grants;
use crate::moment::Moment;
use crate::rules::{AppRule, RuleBlock, evaluate};
use std::collections::{BTreeMap, HashSet};

/// Everything the decision needs. Kept on the PC, so it works without the internet.
#[derive(Debug, Clone, Default)]
pub struct Inputs {
    /// A parent is linked. Without one, nothing is closed.
    pub supervised: bool,
    pub rules: BTreeMap<String, AppRule>,
    pub focus: Focus,
    pub grants: Grants,
    /// New apps no parent has looked at yet.
    pub pending: HashSet<String>,
    pub block_new_apps: bool,
    /// They work, with pictures, until a parent decides.
    pub watch_new_apps: bool,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum Reason {
    Focus(FocusKind),
    Rule(RuleBlock),
    /// A new app waiting for a parent.
    Review,
}

impl Reason {
    /// For the words the child reads.
    pub fn name(self) -> &'static str {
        match self {
            Self::Focus(FocusKind::Closed) => "all_closed",
            Self::Focus(FocusKind::Bedtime) => "bedtime",
            Self::Focus(FocusKind::School) => "school",
            Self::Focus(FocusKind::Quiet) => "quiet",
            Self::Rule(RuleBlock::Blocked) => "blocked",
            Self::Rule(RuleBlock::BlockedHours) => "closed_hours",
            Self::Rule(RuleBlock::OutsideHours) => "outside_hours",
            Self::Rule(RuleBlock::Limit) => "limit",
            Self::Review => "review",
        }
    }

    /// The word the parents' alert knows it by (`BlockAttemptReason`).
    pub fn wire(self) -> &'static str {
        match self {
            // The phones tell a quiet time as bedtime too.
            Self::Focus(FocusKind::Bedtime | FocusKind::Quiet) => "BEDTIME",
            Self::Focus(FocusKind::School) => "SCHOOL",
            Self::Focus(FocusKind::Closed) | Self::Rule(RuleBlock::Blocked) => "BLOCKED",
            Self::Rule(RuleBlock::Limit) => "LIMIT",
            Self::Rule(RuleBlock::BlockedHours | RuleBlock::OutsideHours) => "HOURS",
            Self::Review => "REVIEW",
        }
    }
}

impl Inputs {
    /// Why [app] must be closed now, or None when it may stay. [essential] is a part of Windows,
    /// Okiddo itself or an accessibility tool: those are never closed.
    pub fn decide(&self, app: &str, essential: bool, used_minutes: u32, now: &Moment) -> Option<Reason> {
        if !self.supervised || essential {
            return None;
        }
        let rule = self.rules.get(app);
        let changed_at = rule.map_or(0, |r| r.updated_at);
        let allowed = self.grants.app_allowed(app, now.millis, changed_at);
        // "Close apps" gives way only to time given for this app after it was pressed.
        let lifted = if self.focus.closed_at(now.millis) {
            self.grants
                .app_allowed(app, now.millis, changed_at.max(self.focus.closed_since))
        } else {
            allowed || self.grants.focus_lifted(now.millis)
        };
        if let Some(kind) = self.focus.active(now)
            && !lifted
            && !self.focus.allows(app, now)
        {
            return Some(Reason::Focus(kind));
        }
        if allowed {
            return None;
        }
        match rule {
            Some(rule) => evaluate(rule, used_minutes, now).map(Reason::Rule),
            None => (self.block_new_apps && self.pending.contains(app)).then_some(Reason::Review),
        }
    }

    /// Minutes until [app]'s daily limit, when it has one and no extra time is running.
    pub fn minutes_left(&self, app: &str, used_minutes: u32) -> Option<u32> {
        self.rules
            .get(app)?
            .daily_limit_minutes
            .map(|limit| limit.saturating_sub(used_minutes))
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::grants::AskKind;
    use crate::grants::tests::approved;
    use crate::rules::tests::on;

    const GAME: &str = "win.game";

    fn supervised() -> Inputs {
        Inputs {
            supervised: true,
            ..Default::default()
        }
    }

    fn with_rule(rule: AppRule) -> Inputs {
        Inputs {
            rules: BTreeMap::from([(GAME.to_string(), rule)]),
            ..supervised()
        }
    }

    #[test]
    fn nothing_closes_without_a_parent_and_essentials_never_do() {
        let mut inputs = with_rule(AppRule {
            blocked: true,
            ..Default::default()
        });
        assert_eq!(
            inputs.decide(GAME, false, 0, &on(1, 600)),
            Some(Reason::Rule(RuleBlock::Blocked))
        );
        assert_eq!(inputs.decide(GAME, true, 0, &on(1, 600)), None);
        inputs.supervised = false;
        assert_eq!(inputs.decide(GAME, false, 0, &on(1, 600)), None);
    }

    #[test]
    fn extra_time_opens_a_used_up_app_until_the_rule_changes() {
        let mut inputs = with_rule(AppRule {
            daily_limit_minutes: Some(10),
            ..Default::default()
        });
        assert_eq!(
            inputs.decide(GAME, false, 10, &on(1, 600)),
            Some(Reason::Rule(RuleBlock::Limit))
        );
        inputs.grants = Grants::from_asks(&[approved(AskKind::MoreTime, GAME, 15, 999_000)]);
        assert_eq!(inputs.decide(GAME, false, 10, &on(1, 600)), None);
        inputs.rules.get_mut(GAME).unwrap().updated_at = 999_500;
        assert_eq!(
            inputs.decide(GAME, false, 10, &on(1, 600)),
            Some(Reason::Rule(RuleBlock::Limit))
        );
    }

    #[test]
    fn close_apps_gives_way_only_to_a_later_answer() {
        let mut inputs = supervised();
        inputs.focus.closed_until = 2_000_000;
        inputs.focus.closed_since = 900_000;
        let now = on(1, 600);
        assert_eq!(
            inputs.decide(GAME, false, 0, &now),
            Some(Reason::Focus(FocusKind::Closed))
        );
        inputs.grants = Grants::from_asks(&[
            approved(AskKind::MoreTime, GAME, 60, 800_000),
            approved(AskKind::ExtendBedtime, "", 60, 950_000),
        ]);
        assert_eq!(
            inputs.decide(GAME, false, 0, &now),
            Some(Reason::Focus(FocusKind::Closed))
        );
        inputs.grants = Grants::from_asks(&[approved(AskKind::MoreTime, GAME, 60, 950_000)]);
        assert_eq!(inputs.decide(GAME, false, 0, &now), None);
    }

    #[test]
    fn a_kept_open_app_still_has_its_limit_at_bedtime() {
        let mut inputs = with_rule(AppRule {
            daily_limit_minutes: Some(10),
            ..Default::default()
        });
        inputs.focus.bedtime.enabled = true;
        let night = on(1, 22 * 60);
        assert_eq!(
            inputs.decide(GAME, false, 0, &night),
            Some(Reason::Focus(FocusKind::Bedtime))
        );
        inputs.focus.bedtime.allowed.insert(GAME.into());
        assert_eq!(inputs.decide(GAME, false, 0, &night), None);
        assert_eq!(
            inputs.decide(GAME, false, 10, &night),
            Some(Reason::Rule(RuleBlock::Limit))
        );
    }

    #[test]
    fn staying_up_does_not_open_a_blocked_app() {
        let mut inputs = with_rule(AppRule {
            blocked: true,
            ..Default::default()
        });
        inputs.focus.bedtime.enabled = true;
        inputs.grants = Grants::from_asks(&[approved(AskKind::ExtendBedtime, "", 30, 999_000)]);
        assert_eq!(
            inputs.decide(GAME, false, 0, &on(1, 22 * 60)),
            Some(Reason::Rule(RuleBlock::Blocked))
        );
        assert_eq!(inputs.decide("win.notes", false, 0, &on(1, 22 * 60)), None);
    }

    #[test]
    fn a_new_app_waits_only_when_a_parent_chose_so() {
        let mut inputs = supervised();
        inputs.pending.insert(GAME.into());
        assert_eq!(inputs.decide(GAME, false, 0, &on(1, 600)), None);
        inputs.block_new_apps = true;
        assert_eq!(inputs.decide(GAME, false, 0, &on(1, 600)), Some(Reason::Review));
        inputs.rules.insert(GAME.into(), AppRule::default());
        assert_eq!(inputs.decide(GAME, false, 0, &on(1, 600)), None);
    }
}
