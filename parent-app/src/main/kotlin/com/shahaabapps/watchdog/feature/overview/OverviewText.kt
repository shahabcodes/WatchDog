package com.shahaabapps.watchdog.feature.overview

import com.shahaabapps.core.model.TrackingMode
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.usage.commaJoined

/** How many restriction names the "Added on the phone" row lists before "and more". */
private const val LOCKS_LISTED = 2

/** Title of the "Added on the phone" row, e.g. "2 restrictions added in Shield". */
internal fun addedLocksTitle(count: Int): String =
    if (count == 1) str(R.string.p_t_1_restriction_added_in_okiddo_kids) else str(R.string.p_x_restrictions_added_in_okiddo, count)

/** Subtitle of the "Added on the phone" row: the first restriction names, then who can remove them. */
internal fun addedLocksSubtitle(names: List<String>): String =
    names.take(LOCKS_LISTED).commaJoined().let { if (names.size > LOCKS_LISTED) str(R.string.pa_x_and_more, it) else it } +
        if (names.size == 1) str(R.string.p_only_you_can_remove_it) else str(R.string.p_only_you_can_remove_them)

/** One-line summary on the Dashboard's "Phone details" row: battery, tracking mode and permissions. */
internal fun phoneDetailsSummary(batteryPercent: Int, charging: Boolean, trackingMode: TrackingMode, missingPerms: Int): String =
    buildList {
        if (batteryPercent > 0) add(str(R.string.pa_x_battery, batteryPercent) + if (charging) str(R.string.p_charging_2) else "")
        add(str(R.string.pa_x_tracking, trackingLabel(trackingMode)))
        add(
            when (missingPerms) {
                0 -> str(R.string.pa_permissions_ok)
                1 -> str(R.string.p_t_1_permission_missing)
                else -> str(R.string.p_x_permissions_missing, missingPerms)
            },
        )
    }.joinToString(" · ")

private fun trackingLabel(mode: TrackingMode): String = when (mode) {
    TrackingMode.SAVER -> str(R.string.p_saver)
    TrackingMode.ADAPTIVE -> str(R.string.p_balanced)
    TrackingMode.HIGH -> str(R.string.p_high)
}
