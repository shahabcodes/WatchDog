package com.shahaabapps.watchdog.feature.overview

import com.shahaabapps.core.model.TrackingMode

/** How many restriction names the "Added on the phone" row lists before "and more". */
private const val LOCKS_LISTED = 2

/** Title of the "Added on the phone" row, e.g. "2 restrictions added in Shield". */
internal fun addedLocksTitle(count: Int): String =
    if (count == 1) "1 restriction added in Okiddo Kids" else "$count restrictions added in Okiddo Kids"

/** Subtitle of the "Added on the phone" row: the first restriction names, then who can remove them. */
internal fun addedLocksSubtitle(names: List<String>): String =
    names.take(LOCKS_LISTED).joinToString(", ") +
        (if (names.size > LOCKS_LISTED) " and more" else "") +
        if (names.size == 1) ". Only you can remove it." else ". Only you can remove them."

/** One-line summary on the Dashboard's "Phone details" row: battery, tracking mode and permissions. */
internal fun phoneDetailsSummary(batteryPercent: Int, charging: Boolean, trackingMode: TrackingMode, missingPerms: Int): String =
    buildList {
        if (batteryPercent > 0) add("$batteryPercent% battery" + if (charging) ", charging" else "")
        add(trackingLabel(trackingMode) + " tracking")
        add(
            when (missingPerms) {
                0 -> "permissions OK"
                1 -> "1 permission missing"
                else -> "$missingPerms permissions missing"
            },
        )
    }.joinToString(" · ")

private fun trackingLabel(mode: TrackingMode): String = when (mode) {
    TrackingMode.SAVER -> "Saver"
    TrackingMode.ADAPTIVE -> "Balanced"
    TrackingMode.HIGH -> "High"
}
