package com.shahaabapps.watchdog.ui.shell

import com.shahaabapps.watchdog.util.MINUTE_MS

/** Plain text and checks for the Children screen. */

private const val ONLINE_WINDOW_MS = 5 * MINUTE_MS

/** A phone that checked in within the last 5 minutes shows as "Online". */
internal fun deviceOnline(lastSeenMillis: Long, nowMillis: Long): Boolean =
    lastSeenMillis > 0 && nowMillis - lastSeenMillis < ONLINE_WINDOW_MS

/** Title once a restore was accepted; [waitMinutes] > 0 when it waits for the other parents. */
internal fun restoreDoneTitle(waitMinutes: Int): String =
    if (waitMinutes > 0) "Restore waiting" else "Phone restored"

/** What happens next after a restore was accepted. */
internal fun restoreDoneMessage(waitMinutes: Int): String =
    if (waitMinutes > 0)
        "Another parent also supervises this child, so the restore waits about $waitMinutes minutes " +
            "in case they want to stop it. Keep Okiddo Kids open on the reinstalled phone; it restarts once when it's done."
    else
        "The reinstalled phone is becoming this child again, with all its places, rules and history. It takes a minute and Okiddo Kids " +
            "restarts once on that phone."

/** The line under a child's name on their Family card: one card for the child, however many devices they have. */
internal fun familyCardLine(devices: Int, online: Boolean, restoreWaiting: Boolean): String = when {
    restoreWaiting -> "Restore waiting"
    devices > 1 -> "$devices devices"
    online -> "Online"
    else -> "Offline"
}

/** A device's line on the child's Family page: "Online · 82%", "Offline". The battery is only said while it is reachable. */
internal fun deviceStateLine(online: Boolean, batteryPercent: Int): String = when {
    online && batteryPercent > 0 -> "Online · $batteryPercent%"
    online -> "Online"
    else -> "Offline"
}

/** The line under "Picture" on a child's page. */
internal fun pictureLine(hasPhoto: Boolean): String =
    if (hasPhoto) "A photo you chose. Shows on the map and in widgets" else "Shows on the map, on cards and in widgets"
