package com.shahaabapps.shield.feature.rules

import com.shahaabapps.core.model.FocusWindow
import com.shahaabapps.core.model.GeofenceTrigger
import com.shahaabapps.core.model.ProtectionSettings
import com.shahaabapps.core.ui.text.AppText
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.DAYS_PER_WEEK
import com.shahaabapps.shield.HOURS_PER_DAY
import com.shahaabapps.shield.MINUTES_PER_HOUR
import com.shahaabapps.shield.R
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

/** Which "New apps" option the parent chose: 0 block, 1 supervise, 2 allow. */
internal fun newAppsChoice(p: ProtectionSettings): Int = when {
    !p.blockNewApps -> 2
    p.newAppsBlocked -> 0
    else -> 1
}

/** A focus time's subtitle: "Off", or its hours, days and the apps that stay open. */
internal fun focusSubtitle(w: FocusWindow, label: (String) -> String): String = if (!w.enabled) {
    str(R.string.kx_off)
} else {
    val hours = str(R.string.kx_focus_hours_days, clock(w.startMinute), clock(w.endMinute), daysLabel(w.days))
    val open = w.allowedPackages.map(label).sortedBy { it.lowercase() }
    val pause = if (open.isEmpty()) str(R.string.kx_apps_pause) else str(R.string.kx_apps_pause_except_x, listText(open))
    "$hours\n$pause"
}

/** A list in one line, with the comma of the app's language between its items. */
internal fun listText(items: List<String>): String = items.reduceOrNull { a, b -> str(R.string.kx_x_comma_x, a, b) }.orEmpty()

internal fun placeDetail(active: Boolean, trigger: GeofenceTrigger): String = when {
    !active -> str(R.string.kx_alerts_off)
    trigger == GeofenceTrigger.ENTER -> str(R.string.kx_told_when_you_arrive)
    trigger == GeofenceTrigger.EXIT -> str(R.string.kx_told_when_you_leave)
    else -> str(R.string.kx_told_when_you_arrive_and_leave)
}

private const val HOURS_PER_HALF_DAY = 12

/** A minute of the day in 12-hour time, e.g. "7:05 AM". */
internal fun clock(minuteOfDay: Int): String {
    val h = (minuteOfDay / MINUTES_PER_HOUR) % HOURS_PER_DAY
    val m = minuteOfDay % MINUTES_PER_HOUR
    val h12 = if (h % HOURS_PER_HALF_DAY == 0) HOURS_PER_HALF_DAY else h % HOURS_PER_HALF_DAY
    // Locale.US keeps the digits Latin in every language.
    return "%d:%02d %s".format(Locale.US, h12, m, str(if (h < HOURS_PER_HALF_DAY) R.string.kx_time_am else R.string.kx_time_pm))
}

/** ISO days of the week (Monday = 1) Monday to Friday. */
internal val WEEKDAYS = (DayOfWeek.MONDAY.value..DayOfWeek.FRIDAY.value).toSet()

/** ISO Saturday and Sunday. */
internal val WEEKEND = setOf(DayOfWeek.SATURDAY.value, DayOfWeek.SUNDAY.value)

/** Short day names by ISO day number (index 0 unused), in the app's language: "Mon" in English. */
internal val DAY_SHORT_NAMES: List<String>
    get() = listOf("") + DayOfWeek.entries.map { it.getDisplayName(TextStyle.SHORT, AppText.locale()) }

internal fun daysLabel(days: Set<Int>): String = when {
    days.size == DAYS_PER_WEEK -> str(R.string.k_every_day)
    days == WEEKDAYS -> str(R.string.k_weekdays)
    days == WEEKEND -> str(R.string.k_weekends)
    days.isEmpty() -> str(R.string.kx_no_days)
    else -> DAY_SHORT_NAMES.let { names -> listText(days.sorted().map { names.getOrElse(it) { "" } }) }
}
