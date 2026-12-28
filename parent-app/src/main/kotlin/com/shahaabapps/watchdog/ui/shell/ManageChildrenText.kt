package com.shahaabapps.watchdog.ui.shell

import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.util.MINUTE_MS

/** Plain text and checks for the Children screen. */

private const val ONLINE_WINDOW_MS = 5 * MINUTE_MS

/** A phone that checked in within the last 5 minutes shows as "Online". */
internal fun deviceOnline(lastSeenMillis: Long, nowMillis: Long): Boolean =
    lastSeenMillis > 0 && nowMillis - lastSeenMillis < ONLINE_WINDOW_MS

/** Title once a restore was accepted; [waitMinutes] > 0 when it waits for the other parents. */
internal fun restoreDoneTitle(waitMinutes: Int): String =
    if (waitMinutes > 0) str(R.string.p_restore_waiting) else str(R.string.p_phone_restored)

/** What happens next after a restore was accepted. */
internal fun restoreDoneMessage(waitMinutes: Int): String =
    if (waitMinutes > 0)
        str(R.string.p_another_parent_also_supervises, waitMinutes)
    else
        str(R.string.p_the_reinstalled_phone_is_becoming)

/** The line under a child's name on their Family card: one card for the child, however many devices they have. */
internal fun familyCardLine(devices: Int, online: Boolean, restoreWaiting: Boolean): String = when {
    restoreWaiting -> str(R.string.p_restore_waiting)
    devices > 1 -> "$devices devices"
    online -> str(R.string.p_online)
    else -> str(R.string.p_offline)
}

/** A device's line on the child's Family page: "Online · 82%", "Offline". The battery is only said while it is reachable. */
internal fun deviceStateLine(online: Boolean, batteryPercent: Int): String = when {
    online && batteryPercent > 0 -> "Online · $batteryPercent%"
    online -> str(R.string.p_online)
    else -> str(R.string.p_offline)
}

/** The line under "Picture" on a child's page. */
internal fun pictureLine(hasPhoto: Boolean): String =
    if (hasPhoto) str(R.string.p_a_photo_you_chose_shows_on_the_map) else str(R.string.p_shows_on_the_map_on_cards_and_in)
