package com.shahaabapps.shield.feature.rules

import com.shahaabapps.core.model.ChildLock
import com.shahaabapps.core.model.ChildLockKind
import com.shahaabapps.core.model.InstalledApp
import com.shahaabapps.core.model.MultiWindowBlock
import com.shahaabapps.core.model.ProtectionLock
import com.shahaabapps.core.model.ProtectionSettings
import com.shahaabapps.core.model.TimeWindow

/** One choice on the "Add a restriction" list: the kind, its title and its subtitle. */
internal typealias KindChoice = Triple<ChildLockKind, String, String>

/**
 * The line under "Add a restriction". [linked] is null while it isn't known whether
 * a parent is linked: that says "Checking…", never "Link a parent first".
 */
internal fun addRestrictionHint(linked: Boolean?): String? = when (linked) {
    null -> "Checking…"
    true -> null
    false -> "Link a parent first: only they can remove it"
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
        "Apps" to listOf(
            Triple(ChildLockKind.APP_BLOCK, "Block an app", "It won't open at all"),
            Triple(ChildLockKind.APP_LIMIT, "Limit an app", "A set amount of time each day"),
            Triple(ChildLockKind.APP_HOURS, "Block an app at set hours", "For example during homework"),
            Triple(ChildLockKind.APP_ALLOWED_HOURS, "Allow an app only at set hours", "Closed the rest of the day"),
            Triple(ChildLockKind.APP_SUPERVISE, "Supervise an app", "Your parent sees screenshots while you use it"),
            Triple(ChildLockKind.APP_NO_FLOATING, "Turn off an app's floating player", "No small video window over other apps"),
            Triple(ChildLockKind.APP_CHECK_PICTURES, "Check pictures in an app", "Okiddo Kids closes it when an explicit picture is on " +
                "screen"),
            Triple(ChildLockKind.APP_NO_HIDDEN, "Turn off private browsing in an app", "For browsers: no private (incognito) tabs"),
        ),
        "Focus times" to listOf(
            Triple(ChildLockKind.QUIET_TIME, "Add a focus time", "Bedtime, School or quiet time: all apps pause, except calls"),
        ),
        "App installs" to listOf(
            Triple(
                ChildLockKind.INSTALL_ALL,
                "Stop new apps from outside the Play Store",
                "No app can be installed or updated from anywhere else",
            ),
            Triple(ChildLockKind.INSTALL_BLOCK, "Block installing one app", "From outside the Play Store, updates included"),
        ).filter { it.first != ChildLockKind.INSTALL_ALL || locks.none { l -> l.kind == ChildLockKind.INSTALL_ALL } },
        "Protection" to listOf(
            Triple(ChildLockKind.PROTECTION, "Turn on a protection", "Uninstall, Settings, pop-ups or new apps"),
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
