package com.shahaabapps.shield.feature.rules

import com.shahaabapps.core.model.ChildLock
import com.shahaabapps.core.model.ChildLockKind
import com.shahaabapps.core.model.InstalledApp
import com.shahaabapps.core.model.MultiWindowBlock
import com.shahaabapps.core.model.ProtectionLock
import com.shahaabapps.core.model.ProtectionSettings
import com.shahaabapps.core.model.TimeWindow
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.R

/** One choice on the "Add a restriction" list: the kind, its title and its subtitle. */
internal typealias KindChoice = Triple<ChildLockKind, String, String>

/**
 * The line under "Add a restriction". [linked] is null while it isn't known whether
 * a parent is linked: that says "Checking…", never "Link a parent first".
 */
internal fun addRestrictionHint(linked: Boolean?): String? = when (linked) {
    null -> str(R.string.k_checking)
    true -> null
    false -> str(R.string.kx_link_a_parent_first)
}

/** Whether a kind of restriction is for one app (so an app is picked first). */
internal fun ChildLockKind?.needsApp() =
    this != null && this != ChildLockKind.QUIET_TIME && this != ChildLockKind.PROTECTION && this != ChildLockKind.INSTALL_ALL

/** Protection switches that aren't on yet. */
internal fun protectionChoices(p: ProtectionSettings, locks: List<ChildLock>): List<ProtectionLock> {
    val added = locks.filter { it.kind == ChildLockKind.PROTECTION }.map { it.protection }.toSet()
    return ProtectionLock.entries.filter { it !in added }.filter {
        when (it) {
            ProtectionLock.PREVENT_UNINSTALL -> !p.uninstallBlocked
            ProtectionLock.LOCK_SETTINGS -> !p.lockSettings
            ProtectionLock.BLOCK_POPUPS -> p.multiWindowBlock != MultiWindowBlock.ALWAYS
            ProtectionLock.BLOCK_POPUPS_FOCUS -> p.multiWindowBlock == MultiWindowBlock.OFF
            ProtectionLock.BLOCK_NEW_APPS -> !(p.blockNewApps && p.newAppsBlocked)
            ProtectionLock.SUPERVISE_NEW_APPS -> !p.blockNewApps
        }
    }
}

/**
 * The kinds of restriction that can still be added, by section. "Stop new apps"
 * goes once it's added; "Protection" goes once every switch is on.
 */
internal fun kindGroups(protection: ProtectionSettings, locks: List<ChildLock>): List<Pair<String, List<KindChoice>>> =
    listOf(
        str(R.string.kx_apps) to listOf(
            Triple(ChildLockKind.APP_BLOCK, str(R.string.kx_block_an_app), str(R.string.kx_it_wont_open_at_all)),
            Triple(ChildLockKind.APP_LIMIT, str(R.string.kx_limit_an_app), str(R.string.kx_a_set_amount_of_time_each_day)),
            Triple(ChildLockKind.APP_HOURS, str(R.string.kx_block_an_app_at_set_hours), str(R.string.kx_for_example_during_homework)),
            Triple(
                ChildLockKind.APP_ALLOWED_HOURS,
                str(R.string.kx_allow_an_app_only_at_set_hours),
                str(R.string.kx_closed_the_rest_of_the_day),
            ),
            Triple(
                ChildLockKind.APP_SUPERVISE,
                str(R.string.kx_supervise_an_app),
                str(R.string.kx_your_parent_sees_screenshots_while),
            ),
            Triple(
                ChildLockKind.APP_NO_FLOATING,
                str(R.string.kx_turn_off_an_apps_floating_player),
                str(R.string.kx_no_small_video_window),
            ),
            Triple(
                ChildLockKind.APP_CHECK_PICTURES,
                str(R.string.kx_check_pictures_in_an_app),
                str(R.string.kx_okiddo_kids_closes_it_when_explicit),
            ),
            Triple(
                ChildLockKind.APP_NO_HIDDEN,
                str(R.string.kx_turn_off_private_browsing_in_an_app),
                str(R.string.kx_for_browsers_no_private_tabs),
            ),
        ),
        str(R.string.kx_focus_times) to listOf(
            Triple(ChildLockKind.QUIET_TIME, str(R.string.kx_add_a_focus_time), str(R.string.kx_bedtime_school_or_quiet_time)),
        ),
        str(R.string.kx_app_installs) to listOf(
            Triple(
                ChildLockKind.INSTALL_ALL,
                str(R.string.kx_stop_new_apps_from_outside),
                str(R.string.kx_no_app_can_be_installed_or_updated),
            ),
            Triple(
                ChildLockKind.INSTALL_BLOCK,
                str(R.string.kx_block_installing_one_app),
                str(R.string.kx_from_outside_the_play_store_updates),
            ),
        ).filter { it.first != ChildLockKind.INSTALL_ALL || locks.none { l -> l.kind == ChildLockKind.INSTALL_ALL } },
        str(R.string.kx_protection) to listOf(
            Triple(ChildLockKind.PROTECTION, str(R.string.kx_turn_on_a_protection), str(R.string.kx_uninstall_settings_popups_or_new_apps)),
        ).filter { protectionChoices(protection, locks).isNotEmpty() },
    ).filter { it.second.isNotEmpty() }

/** Apps whose name or package contains the search [query] (all of them when it's blank). */
internal fun matchingApps(apps: List<InstalledApp>, query: String): List<InstalledApp> =
    apps.filter {
        query.isBlank() || it.label.contains(query.trim(), ignoreCase = true) || it.packageName.contains(query.trim(), ignoreCase = true)
    }

/** The picked hours as a window; an end at midnight means the end of the day. */
internal fun hoursWindow(start: Int, end: Int, days: Set<Int>): TimeWindow =
    TimeWindow(startMinuteOfDay = start, endMinuteOfDay = if (end == 0) 1440 else end, daysOfWeek = days)
