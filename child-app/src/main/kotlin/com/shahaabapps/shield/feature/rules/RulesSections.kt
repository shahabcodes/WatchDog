package com.shahaabapps.shield.feature.rules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.model.AppRule
import com.shahaabapps.core.model.ChildLock
import com.shahaabapps.core.model.ChildLockKind
import com.shahaabapps.core.model.ChildLocks
import com.shahaabapps.core.model.FocusName
import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.core.model.FocusWindow
import com.shahaabapps.core.model.InstallGuard
import com.shahaabapps.core.model.ProtectionSettings
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.LockWords
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.MINUTES_PER_DAY
import com.shahaabapps.shield.R
import com.shahaabapps.shield.feature.kid.KidAppIcon
import com.shahaabapps.shield.feature.kid.KidCard
import com.shahaabapps.shield.feature.kid.KidHues
import com.shahaabapps.shield.feature.kid.KidIconBox
import com.shahaabapps.shield.feature.kid.KidLabel
import com.shahaabapps.shield.feature.kid.KidLoadingCard
import com.shahaabapps.shield.feature.kid.KidNote
import com.shahaabapps.shield.feature.kid.KidRow
import com.shahaabapps.shield.feature.kid.MyAppsState
import com.shahaabapps.shield.feature.kid.scheduleLine

// The cards of "All my rules". A rule that hasn't loaded says "Loading…", never "off" or "allowed".

/** "Apps": every app that has a rule, with all of it in one sentence. */
@Composable
internal fun AppsRules(apps: MyAppsState, rules: Map<String, AppRule>?, locks: List<ChildLock>) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        KidLabel(str(R.string.kx_apps))
        if (apps.loading || rules == null) {
            KidLoadingCard(str(R.string.k_loading_your_apps))
        } else {
            val rows = appRuleRows(apps, rules, locks)
            KidCard {
                if (rows.isEmpty()) RuleHint(str(R.string.kt_no_app_has_a_rule), Modifier.padding(vertical = 14.dp))
                rows.forEachIndexed { i, row ->
                    KidRow(
                        title = row.app.label,
                        sub = row.text,
                        leading = { KidAppIcon(row.app.iconBase64, row.app.label, size = 46.dp) },
                        divider = i > 0,
                    )
                }
            }
            if (apps.supervised.isNotEmpty()) KidNote(OkIcons.Eye, KidHues.Green, str(R.string.kx_these_work_but_your_parent_sees))
        }
    }
}

/** A white card with its name at the top. */
@Composable
private fun RulesCard(title: String, content: @Composable () -> Unit) {
    KidCard {
        KidLabel(title, modifier = Modifier.padding(top = 4.dp))
        content()
    }
}

/**
 * "This phone": new apps, apps from files, pop-ups, and what keeps Okiddo Kids on.
 * Both are the rules in force, the child's own included; null while they load.
 */
@Composable
internal fun ThisPhoneCard(protection: ProtectionSettings?, guard: InstallGuard?, label: (String) -> String) {
    RulesCard(str(R.string.kx_protection)) { RuleRows(thisPhoneRows(protection, guard, label)) }
}

internal fun thisPhoneRows(protection: ProtectionSettings?, guard: InstallGuard?, label: (String) -> String): List<RuleRow> {
    val loading = str(R.string.k_loading)
    fun said(words: (ProtectionSettings) -> String) = protection?.let(words) ?: loading
    return listOf(
        RuleRow(RuleLook(OkIcons.Plus, KidHues.Blue), str(R.string.kx_new_apps), said(::newAppsText)),
        RuleRow(
            RuleLook(OkIcons.Box, KidHues.Yellow),
            str(R.string.kx_app_installs),
            guard?.let { installsText(it, label) } ?: loading,
        ),
        RuleRow(
            RuleLook(OkIcons.Popup, KidHues.Violet),
            str(R.string.kx_popup_and_split_screen_view),
            said { popupsText(it.multiWindowBlock) },
        ),
        // Only says that they are locked. It opens nothing: there is no way to an unlock from here.
        RuleRow(
            RuleLook(OkIcons.Settings, KidHues.Neutral),
            str(R.string.kt_settings_that_switch_this_off),
            said { str(if (it.lockSettings) R.string.kt_locked_pages else R.string.kt_not_locked) },
        ),
        RuleRow(
            RuleLook(OkIcons.Shield, KidHues.Green),
            str(R.string.kx_prevent_uninstall),
            said { str(if (it.uninstallBlocked) R.string.kx_cant_be_removed_without_pin else R.string.kx_off) },
        ),
    )
}

/** "Bedtime and school", with the rest times the child added. [focus] is null until they load. */
@Composable
internal fun RestTimesCard(focus: FocusSettings?, timeZone: String?, locks: List<ChildLock>, label: (String) -> String) {
    RulesCard(str(R.string.kz_bedtime_and_school)) {
        RuleRows(restRows(focus, locks, label))
        timeZone?.takeIf { it.isNotBlank() }?.let {
            RuleHint(str(R.string.kx_times_follow_x, it.replace('_', ' ')), Modifier.padding(bottom = 12.dp))
        }
    }
}

internal fun restRows(focus: FocusSettings?, locks: List<ChildLock>, label: (String) -> String): List<RuleRow> {
    val loading = str(R.string.k_loading)
    val moon = RuleLook(OkIcons.Moon, KidHues.Violet)
    val school = RuleLook(OkIcons.School, KidHues.Blue)
    val own = ChildLocks.rows(locks).map { it.lock }.filter { it.kind == ChildLockKind.QUIET_TIME }.map { lock ->
        val times = scheduleLine(lock.restWindow())
        when (lock.focusName) {
            FocusName.BEDTIME -> RuleRow(moon, str(R.string.kt_bedtime_yours), times)
            FocusName.SCHOOL -> RuleRow(school, str(R.string.kv_school_yours), times)
            FocusName.QUIET -> RuleRow(lookOf(lock.kind), str(R.string.kv_quiet_time_yours), times)
        }
    }
    return listOf(
        RuleRow(moon, str(R.string.k_bedtime), focus?.let { focusSubtitle(it.bedtime, label) } ?: loading),
        RuleRow(school, str(R.string.k_school), focus?.let { focusSubtitle(it.school, label) } ?: loading),
    ) + own
}

/** The child's own rest time in the shape the parent's have, only to say it in the same words. */
private fun ChildLock.restWindow() = FocusWindow(
    enabled = true,
    startMinute = window.startMinuteOfDay,
    endMinute = window.endMinuteOfDay % MINUTES_PER_DAY,
    days = window.daysOfWeek,
)

/** "Places and alerts": what the parent sees and is told, said openly. */
@Composable
internal fun PlacesAndAlertsCard(s: RulesState) {
    val loading = str(R.string.k_loading)
    RulesCard(str(R.string.kt_places_and_alerts)) {
        RuleRows(
            listOf(
                RuleRow(
                    RuleLook(OkIcons.Pin, KidHues.Coral),
                    str(R.string.kt_places_they_set),
                    s.places?.let(::placesText) ?: loading,
                ),
                RuleRow(
                    RuleLook(OkIcons.Siren, KidHues.Coral),
                    str(R.string.kt_they_are_told_when),
                    s.alerts?.let(::alertsText) ?: loading,
                ),
                RuleRow(
                    RuleLook(OkIcons.Map, KidHues.Green),
                    str(R.string.kt_location),
                    s.tracking?.let(::locationText) ?: loading,
                ),
            ),
        )
    }
}

/**
 * "Added on this phone": each rule the child made, that only a parent can take it away,
 * and the way to make another.
 */
@Composable
internal fun AddedOnPhoneCard(state: PhoneLocksState, onAdd: () -> Unit) {
    val rows = ChildLocks.rows(state.locks).map { it.lock }
    // Null = not known yet (see PhoneLocksState.supervised): "Checking…", never "Link a parent first".
    val linked = state.supervised
    RulesCard(str(R.string.kx_added_on_this_phone)) {
        RuleHint(str(R.string.kx_you_can_add_limits_yourself), Modifier.padding(bottom = 6.dp))
        RuleRows(
            rows.map { lock ->
                val (title, detail) = LockWords.describe(lock)
                RuleRow(lookOf(lock.kind), title, detail)
            },
        )
        KidRow(
            title = str(R.string.kx_add_a_restriction),
            sub = addRestrictionHint(linked),
            leading = { KidIconBox(OkIcons.Plus, KidHues.Blue) },
            divider = rows.isNotEmpty(),
            onClick = if (linked == true) onAdd else null,
        )
    }
}
