package com.shahaabapps.shield.feature.rules

import com.shahaabapps.core.model.ChildLock
import com.shahaabapps.core.model.ChildLockKind
import com.shahaabapps.core.model.FocusName
import com.shahaabapps.core.model.InstalledApp
import com.shahaabapps.core.model.ProtectionLock
import com.shahaabapps.core.model.ProtectionSettings
import com.shahaabapps.core.model.TimeWindow
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.R

// "Make my own rule" without its looks: what the list offers, and exactly what each page adds.

/** One line of "Make my own rule". With [protection] it is a whole rule by itself, else its [kind] has a page. */
internal class OwnRuleChoice(
    val kind: ChildLockKind,
    val title: String,
    val sub: String? = null,
    val protection: ProtectionLock? = null,
)

/**
 * The rules that can still be added, in the order of the list. [kindGroups] decides which those
 * are. The two kinds of set hours share a line (its page asks which), and "No pop-ups or split
 * screen" has a line of its own beside the other things to lock on this phone.
 */
internal fun ownRuleChoices(protection: ProtectionSettings, locks: List<ChildLock>): List<OwnRuleChoice> {
    val offered = kindGroups(protection, locks).flatMap { it.second }.associate { it.first to it.second }
    fun line(kind: ChildLockKind, sub: String? = null) = offered[kind]?.let { OwnRuleChoice(kind, it, sub) }
    val hours = OwnRuleChoice(ChildLockKind.APP_ALLOWED_HOURS, str(R.string.kt_set_hours_for_an_app))
    val popups = OwnRuleChoice(
        ChildLockKind.PROTECTION,
        str(R.string.kt_no_popups_or_split_screen),
        protection = ProtectionLock.BLOCK_POPUPS,
    )
    return listOfNotNull(
        line(ChildLockKind.APP_LIMIT),
        line(ChildLockKind.APP_BLOCK),
        hours.takeIf { it.kind in offered },
        line(ChildLockKind.APP_SUPERVISE),
        line(ChildLockKind.APP_CHECK_PICTURES),
        line(ChildLockKind.APP_NO_FLOATING),
        line(ChildLockKind.APP_NO_HIDDEN),
        line(ChildLockKind.QUIET_TIME, str(R.string.kt_a_rest_time_of_your_own)),
        line(ChildLockKind.INSTALL_ALL),
        line(ChildLockKind.INSTALL_BLOCK),
        popups.takeIf { ProtectionLock.BLOCK_POPUPS in protectionChoices(protection, locks) },
        line(ChildLockKind.PROTECTION, str(R.string.kx_uninstall_settings_popups_or_new_apps))
            ?.takeIf { otherProtections(protection, locks).isNotEmpty() },
    )
}

/** What "Lock something on this phone" offers: every protection not on yet, but the one that has its own line. */
internal fun otherProtections(protection: ProtectionSettings, locks: List<ChildLock>): List<ProtectionLock> =
    protectionChoices(protection, locks) - ProtectionLock.BLOCK_POPUPS

/** The name at the top of a rule's page. */
internal fun ownRuleTitle(kind: ChildLockKind?): String = str(
    when (kind) {
        ChildLockKind.APP_LIMIT -> R.string.kx_time_a_day
        ChildLockKind.APP_BLOCK -> R.string.kx_block_an_app
        ChildLockKind.APP_HOURS, ChildLockKind.APP_ALLOWED_HOURS -> R.string.kt_set_hours
        ChildLockKind.APP_SUPERVISE -> R.string.kt_screenshots
        ChildLockKind.APP_CHECK_PICTURES -> R.string.kt_check_pictures
        ChildLockKind.APP_NO_FLOATING -> R.string.kx_turn_off_an_apps_floating_player
        ChildLockKind.APP_NO_HIDDEN -> R.string.kx_turn_off_private_browsing_in_an_app
        ChildLockKind.QUIET_TIME -> R.string.kx_quiet_time
        ChildLockKind.INSTALL_BLOCK -> R.string.kx_block_installing_one_app
        ChildLockKind.PROTECTION -> R.string.kx_turn_on_a_protection
        ChildLockKind.INSTALL_ALL, null -> R.string.kx_add_a_restriction
    },
)

/** What a rule with nothing to set does to its app. */
internal fun plainRuleText(kind: ChildLockKind): String = str(
    when (kind) {
        ChildLockKind.APP_NO_FLOATING -> R.string.kt_the_small_video_closes
        ChildLockKind.APP_NO_HIDDEN -> R.string.kt_closes_when_it_hides
        ChildLockKind.INSTALL_BLOCK -> R.string.kt_not_from_outside_play
        else -> R.string.kt_it_stays_closed_all_day
    },
)

/** A rule with nothing to set: the app closed, no floating video, no private tabs, not from files. */
internal fun plainDraft(kind: ChildLockKind, app: InstalledApp) =
    ChildLock(kind = kind, packageName = app.packageName, appLabel = app.label.ifBlank { app.packageName })

internal fun limitDraft(app: InstalledApp, minutes: Int) =
    ChildLock(kind = ChildLockKind.APP_LIMIT, packageName = app.packageName, appLabel = app.label, dailyLimitMinutes = minutes)

/** [kind] says whether the app is closed in [window] or open only in it. */
internal fun hoursDraft(kind: ChildLockKind, app: InstalledApp, window: TimeWindow) = ChildLock(
    kind = kind,
    packageName = app.packageName,
    appLabel = app.label,
    window = window,
    // Means nothing for an app's hours, but it is saved and it is part of what makes two rules
    // the same one (ChildLocks.rows): it stays what this phone has always written.
    focusName = FocusName.BEDTIME,
)

internal fun quietDraft(window: TimeWindow, name: FocusName) =
    ChildLock(kind = ChildLockKind.QUIET_TIME, window = window, focusName = name)

internal fun screenshotsDraft(app: InstalledApp, seconds: Int) =
    ChildLock(kind = ChildLockKind.APP_SUPERVISE, packageName = app.packageName, appLabel = app.label, watchEverySeconds = seconds)

internal fun picturesDraft(app: InstalledApp, level: Int, holdMinutes: Int) = ChildLock(
    kind = ChildLockKind.APP_CHECK_PICTURES,
    packageName = app.packageName,
    appLabel = app.label,
    pictureLevel = level,
    holdMinutes = holdMinutes,
)

internal fun protectionDraft(protection: ProtectionLock) = ChildLock(kind = ChildLockKind.PROTECTION, protection = protection)
