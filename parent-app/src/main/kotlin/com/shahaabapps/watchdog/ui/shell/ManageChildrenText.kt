package com.shahaabapps.watchdog.ui.shell

import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.dashboard.FamilyParent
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
    devices > 1 -> str(R.string.family_x_devices, devices)
    online -> str(R.string.p_online)
    else -> str(R.string.p_offline)
}

/** A device's line on the child's Family page: "Online · 82%", "Offline". The battery is only said while it is reachable. */
internal fun deviceStateLine(online: Boolean, batteryPercent: Int): String = when {
    online && batteryPercent > 0 -> str(R.string.pa_online_x, batteryPercent)
    online -> str(R.string.p_online)
    else -> str(R.string.p_offline)
}

/** The line under "Picture" on a child's page. */
internal fun pictureLine(hasPhoto: Boolean): String =
    if (hasPhoto) str(R.string.p_a_photo_you_chose_shows_on_the_map) else str(R.string.p_shows_on_the_map_on_cards_and_in)

/** The Family page's parent rows. [nameOf] names the child a phone belongs to; [open] opens that child's parents. */
internal fun parentLines(parents: List<FamilyParent>, nameOf: (String) -> String?, open: (String) -> Unit): List<ParentLine> =
    parents.map { p ->
        val names = p.phones.mapNotNull(nameOf).distinct()
        val whose = if (names.isEmpty()) "" else str(R.string.family_parent_of, joinNames(names))
        when {
            p.me -> ParentLine(str(R.string.family_you), p.email, null)
            else -> ParentLine(p.email.ifBlank { str(R.string.p_a_parent_account) }, whose) { open(p.phones.first()) }
        }
    }

/** "Emma", "Emma and Leo", "Emma, Leo and Max". */
internal fun joinNames(names: List<String>): String = when (names.size) {
    0 -> ""
    1 -> names[0]
    else -> str(R.string.family_x_and_y, names.dropLast(1).joinToString(str(R.string.family_comma)), names.last())
}
