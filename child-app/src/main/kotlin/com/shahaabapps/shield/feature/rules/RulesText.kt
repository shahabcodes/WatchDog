package com.shahaabapps.shield.feature.rules

import com.shahaabapps.core.model.FocusWindow
import com.shahaabapps.core.model.GeofenceTrigger
import com.shahaabapps.core.model.ProtectionSettings
import com.shahaabapps.shield.DAYS_PER_WEEK
import com.shahaabapps.shield.HOURS_PER_DAY
import com.shahaabapps.shield.MINUTES_PER_HOUR
import java.time.DayOfWeek

/** Which "New apps" option the parent chose: 0 block, 1 supervise, 2 allow. */
internal fun newAppsChoice(p: ProtectionSettings): Int = when {
    !p.blockNewApps -> 2
    p.newAppsBlocked -> 0
    else -> 1
}

/** A focus time's subtitle: "Off", or its hours, days and the apps that stay open. */
internal fun focusSubtitle(w: FocusWindow, label: (String) -> String): String = if (!w.enabled) {
    "Off"
} else {
    buildString {
        append("${clock(w.startMinute)} – ${clock(w.endMinute)} · ${daysLabel(w.days)}")
        append("\nApps pause")
        if (w.allowedPackages.isNotEmpty()) {
            append(", except ")
            append(w.allowedPackages.map(label).sortedBy { it.lowercase() }.joinToString(", "))
        }
    }
}

internal fun placeDetail(active: Boolean, trigger: GeofenceTrigger): String = when {
    !active -> "Alerts off"
    trigger == GeofenceTrigger.ENTER -> "Your parent is told when you arrive"
    trigger == GeofenceTrigger.EXIT -> "Your parent is told when you leave"
    else -> "Your parent is told when you arrive and leave"
}

private const val HOURS_PER_HALF_DAY = 12

/** A minute of the day in 12-hour time, e.g. "7:05 AM". */
internal fun clock(minuteOfDay: Int): String {
    val h = (minuteOfDay / MINUTES_PER_HOUR) % HOURS_PER_DAY
    val m = minuteOfDay % MINUTES_PER_HOUR
    val h12 = if (h % HOURS_PER_HALF_DAY == 0) HOURS_PER_HALF_DAY else h % HOURS_PER_HALF_DAY
    return "%d:%02d %s".format(h12, m, if (h < HOURS_PER_HALF_DAY) "AM" else "PM")
}

/** ISO days of the week (Monday = 1) Monday to Friday. */
internal val WEEKDAYS = (DayOfWeek.MONDAY.value..DayOfWeek.FRIDAY.value).toSet()

/** ISO Saturday and Sunday. */
internal val WEEKEND = setOf(DayOfWeek.SATURDAY.value, DayOfWeek.SUNDAY.value)

/** Short day names by ISO day number (index 0 unused). */
internal val DAY_SHORT_NAMES = listOf("", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

internal fun daysLabel(days: Set<Int>): String = when {
    days.size == DAYS_PER_WEEK -> "Every day"
    days == WEEKDAYS -> "Weekdays"
    days == WEEKEND -> "Weekends"
    days.isEmpty() -> "No days"
    else -> days.sorted().joinToString(", ") { DAY_SHORT_NAMES.getOrElse(it) { "" } }
}
