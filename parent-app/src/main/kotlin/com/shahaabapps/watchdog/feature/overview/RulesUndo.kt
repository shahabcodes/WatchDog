package com.shahaabapps.watchdog.feature.overview

import com.shahaabapps.core.model.InstallGuard
import com.shahaabapps.core.model.ProtectionSettings

/*
 * Undo on Rules. A choice can be taken back from its note only when taking it back takes no protection
 * away: Undo writes the earlier value over the new one without asking, so it never does what the page
 * itself asks about first (a PIN or a lock switched off again, new apps let through again). Which alerts
 * a parent gets and the home time zone protect nothing, so those can always be taken back.
 */

/** How much the new-apps choice holds back: opens right away, opens with screenshots, waits for the parent. */
private const val NEW_APPS_OPEN = 0
private const val NEW_APPS_WATCHED = 1
private const val NEW_APPS_WAIT = 2

private fun newAppsLevel(settings: ProtectionSettings): Int = when {
    !settings.blockNewApps -> NEW_APPS_OPEN
    settings.newAppsBlocked -> NEW_APPS_WAIT
    else -> NEW_APPS_WATCHED
}

/** Whether one of the choices Rules saves (the PIN switch, the lock, new apps, pop-ups) differs between the two. */
internal fun protectionChanged(before: ProtectionSettings, after: ProtectionSettings): Boolean =
    before.uninstallBlocked != after.uninstallBlocked ||
        before.lockSettings != after.lockSettings ||
        before.blockNewApps != after.blockNewApps ||
        before.newAppsBlocked != after.newAppsBlocked ||
        before.multiWindowBlock != after.multiWindowBlock

/** True when [before] holds back at least as much as [after] in every part: writing it back takes nothing away. */
internal fun undoKeepsProtection(before: ProtectionSettings, after: ProtectionSettings): Boolean =
    (before.uninstallBlocked || !after.uninstallBlocked) &&
        (before.lockSettings || !after.lockSettings) &&
        newAppsLevel(before) >= newAppsLevel(after) &&
        before.multiWindowBlock.ordinal >= after.multiWindowBlock.ordinal

/**
 * Whether the note of a Protection save offers Undo: something changed, going back takes no protection away,
 * and no PIN was typed ([newPin]): the PIN it replaced is not known here, so it could not be put back.
 */
internal fun canUndoProtection(before: ProtectionSettings, after: ProtectionSettings, newPin: Boolean): Boolean =
    !newPin && protectionChanged(before, after) && undoKeepsProtection(before, after)

/**
 * What Undo saves: [now] (what is saved at that moment) with only the parts that went from [before] to
 * [after] set back to [before]. Anything else changed since stays as it is.
 */
internal fun protectionPutBack(now: ProtectionSettings, before: ProtectionSettings, after: ProtectionSettings): ProtectionSettings =
    now.copy(
        uninstallBlocked = if (before.uninstallBlocked != after.uninstallBlocked) before.uninstallBlocked else now.uninstallBlocked,
        lockSettings = if (before.lockSettings != after.lockSettings) before.lockSettings else now.lockSettings,
        blockNewApps = if (before.blockNewApps != after.blockNewApps) before.blockNewApps else now.blockNewApps,
        newAppsBlocked = if (before.newAppsBlocked != after.newAppsBlocked) before.newAppsBlocked else now.newAppsBlocked,
        multiWindowBlock = if (before.multiWindowBlock != after.multiWindowBlock) before.multiWindowBlock else now.multiWindowBlock,
    )

/**
 * Whether a change to the downloaded-files policy can be taken back from its note: only the guard switched
 * off, with the list as it was. Undo then switches it on again; any other change would open something up.
 */
internal fun guardUndoable(before: InstallGuard, after: InstallGuard): Boolean =
    before.enabled && !after.enabled && before.copy(enabled = false) == after
