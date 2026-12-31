package com.shahaabapps.watchdog.feature.focus

import androidx.compose.ui.graphics.Color
import com.shahaabapps.core.model.FocusWindow
import com.shahaabapps.core.ui.text.AppText
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.ui.AppLook
import com.shahaabapps.watchdog.util.DAYS_PER_WEEK
import com.shahaabapps.watchdog.util.HOURS_PER_DAY
import com.shahaabapps.watchdog.util.HOURS_PER_HALF_DAY
import com.shahaabapps.watchdog.util.MINUTES_PER_DAY
import com.shahaabapps.watchdog.util.MINUTES_PER_HOUR
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

internal val BEDTIME_TINT = Color(0xFF7C6FF0)
internal val SCHOOL_TINT = Color(0xFF2468EE)

/** Monday to Sunday in the app's language: "M", "Mon" and "Monday" in English. */
private fun dayNames(style: TextStyle): List<String> = DayOfWeek.entries.map { it.getDisplayName(style, AppText.locale()) }
internal val DAY_LABELS: List<String> get() = dayNames(TextStyle.NARROW)
private val DAY_SHORT: List<String> get() = dayNames(TextStyle.SHORT)
internal val DAY_NAMES: List<String> get() = dayNames(TextStyle.FULL)

internal fun clock(minute: Int): String {
    val h = (minute / MINUTES_PER_HOUR) % HOURS_PER_DAY
    val m = minute % MINUTES_PER_HOUR
    val ampm = str(if (h < HOURS_PER_HALF_DAY) R.string.time_am else R.string.time_pm)
    val h12 = when {
        h == 0 -> HOURS_PER_HALF_DAY
        h > HOURS_PER_HALF_DAY -> h - HOURS_PER_HALF_DAY
        else -> h
    }
    return "%d:%02d %s".format(Locale.US, h12, m, ampm)
}

/** Minutes a window lasts each day (crossing midnight counts through). Start == end is 0. */
internal fun windowMinutes(window: FocusWindow): Int =
    Math.floorMod(window.endMinute - window.startMinute, MINUTES_PER_DAY)

/** Longer than this, Save asks first: it blocks the phone most of the day. */
internal const val LONG_WINDOW_MINUTES = 16 * MINUTES_PER_HOUR

/** A window that's on and lasts longer than [LONG_WINDOW_MINUTES]. */
internal fun isLongWindow(window: FocusWindow): Boolean = window.enabled && windowMinutes(window) > LONG_WINDOW_MINUTES

/**
 * The window to show when the parent switches it on. A window that was never
 * really set (empty, near-24-hour, or no days, e.g. 12:01 AM to 12:00 AM) takes
 * [defaults]' times and days, so a quick Save doesn't block the phone around the
 * clock. One the parent set before keeps its times.
 */
internal fun switchedOn(window: FocusWindow, defaults: FocusWindow): FocusWindow {
    val unset = windowMinutes(window) == 0 || windowMinutes(window) > LONG_WINDOW_MINUTES || window.days.isEmpty()
    return if (unset) {
        window.copy(enabled = true, startMinute = defaults.startMinute, endMinute = defaults.endMinute, days = defaults.days)
    } else {
        window.copy(enabled = true)
    }
}

/** A window made longer than this by one move of an end is taken as that end passing the other. */
internal const val PUSH_MINUTES = 18 * MINUTES_PER_HOUR

/** An end moved by no more than this is a small step: it may lengthen an already long window. */
private const val SMALL_MOVE_MINUTES = 3 * MINUTES_PER_HOUR

/** The gap left when one end pushes the other along. */
private const val PUSHED_GAP_MINUTES = 30

/**
 * A window's two ends after one of them is set to [minute] in "Custom". Moving
 * an end onto or past the other pushes the other along, half an hour away, so
 * the two are never the same time and a window never turns into nearly the
 * whole day by one move. Returns the start and the end.
 */
internal fun pushedEnds(start: Int, end: Int, startMoved: Boolean, minute: Int): Pair<Int, Int> {
    val next = if (startMoved) minute to end else start to minute
    val length = Math.floorMod(next.second - next.first, MINUTES_PER_DAY)
    val was = Math.floorMod(end - start, MINUTES_PER_DAY)
    val half = MINUTES_PER_DAY / 2
    val moved = kotlin.math.abs(Math.floorMod(minute - (if (startMoved) start else end) + half, MINUTES_PER_DAY) - half)
    val past = length == 0 || (length > PUSH_MINUTES && !(was > PUSH_MINUTES && moved <= SMALL_MOVE_MINUTES))
    return when {
        !past -> next
        startMoved -> minute to Math.floorMod(minute + PUSHED_GAP_MINUTES, MINUTES_PER_DAY)
        else -> Math.floorMod(minute - PUSHED_GAP_MINUTES, MINUTES_PER_DAY) to minute
    }
}

/** [weekend] is the two days chosen in Settings (1 = Monday). */
internal fun daysSummary(days: Set<Int>, weekend: Set<Int> = AppLook.weekendDays()): String = when {
    days.size == DAYS_PER_WEEK -> str(R.string.p_every_day)
    days == (1..DAYS_PER_WEEK).toSet() - weekend -> str(R.string.p_weekdays)
    days == weekend -> str(R.string.p_weekends)
    days.isEmpty() -> str(R.string.p_no_days)
    // "M T T" was ambiguous (Tuesday or Thursday?).
    else -> days.sorted().joinToString(", ") { DAY_SHORT[it - 1] }
}

/** The week from Sunday, as a parent reads it here (1 = Monday). */
private val FROM_SUNDAY = listOf(DAYS_PER_WEEK) + (1 until DAYS_PER_WEEK)

/** Days in a row are said as "Mon to Fri" from this many on. */
private const val RUN_FROM = 3

/**
 * The days after a length of time, as the design writes them: "every day", "Mon to Fri", "Mon, Wed and Fri",
 * and one day by its whole name. Days in a row are found round the end of the week too: "Fri to Mon".
 */
internal fun daysAfter(days: Set<Int>): String {
    // Both go after "10 h, ", so in English they start small.
    if (days.size == DAYS_PER_WEEK) return str(R.string.p_every_day).replaceFirstChar { it.lowercase() }
    if (days.isEmpty()) return str(R.string.p_no_days).replaceFirstChar { it.lowercase() }
    if (days.size == 1) return DAY_NAMES[days.first() - 1]
    val starts = FROM_SUNDAY.filter { it in days && dayBefore(it) !in days }
    val from = FROM_SUNDAY.indexOf(starts.first())
    val ordered = (FROM_SUNDAY.drop(from) + FROM_SUNDAY.take(from)).filter { it in days }.map { DAY_SHORT[it - 1] }
    if (starts.size == 1 && days.size >= RUN_FROM) return str(R.string.pa_x_to_x, ordered.first(), ordered.last())
    return str(R.string.pr_x_and_x, ordered.dropLast(1).reduce { said, next -> str(R.string.px_x_comma_x, said, next) }, ordered.last())
}

/** The day before [day] (1 = Monday, whose day before is Sunday). */
private fun dayBefore(day: Int): Int = if (day == 1) DAYS_PER_WEEK else day - 1

internal fun zoneOffsetLabel(id: String): String {
    val off = zoneOffset(id) ?: return ""
    return if (off.totalSeconds == 0) "UTC" else "UTC" + off.id
}

/** A zone's distance from Greenwich as the design writes it: "GMT+5:30", "GMT-3", and "GMT" at none. Blank for an unknown zone. */
internal fun zoneGmtLabel(id: String): String {
    val seconds = (zoneOffset(id) ?: return "").totalSeconds
    val minutes = kotlin.math.abs(seconds) / SECONDS_PER_MINUTE
    val sign = if (seconds < 0) "-" else "+"
    val past = minutes % MINUTES_PER_HOUR
    return when {
        seconds == 0 -> "GMT"
        past == 0 -> "GMT$sign${minutes / MINUTES_PER_HOUR}"
        else -> "GMT$sign${minutes / MINUTES_PER_HOUR}:%02d".format(Locale.US, past)
    }
}

private const val SECONDS_PER_MINUTE = 60

/** Zone ids worth offering in the picker: real regions, no Etc/ or SystemV/, no old spellings; sorted. */
internal fun pickableZones(ids: Collection<String>): List<String> =
    ids.filter { it.contains('/') && !it.startsWith("Etc/") && !it.startsWith("SystemV/") && it !in OLD_ZONE_NAMES }
        .sorted()

/** The zones whose id or city name contains [query]; all of them when it is blank. */
internal fun filterZones(all: List<String>, query: String): List<String> {
    val q = query.trim()
    return if (q.isEmpty()) all else all.filter { it.contains(q, ignoreCase = true) || zoneCity(it).contains(q, ignoreCase = true) }
}

/**
 * Old spellings Android still lists beside the current one (Asmera and Asmara,
 * Calcutta and Kolkata…): shown once, under the current name.
 */
private val OLD_ZONE_NAMES = setOf(
    "Africa/Asmera", "Africa/Timbuktu", "America/Buenos_Aires", "America/Catamarca", "America/Cordoba",
    "America/Godthab", "America/Indianapolis", "America/Jujuy", "America/Louisville", "America/Mendoza",
    "America/Ensenada", "America/Fort_Wayne", "America/Knox_IN", "America/Porto_Acre", "America/Rosario",
    "America/Shiprock", "America/Virgin", "America/Coral_Harbour", "America/Atka", "Asia/Ashkhabad",
    "Asia/Calcutta", "Asia/Chongqing", "Asia/Chungking", "Asia/Dacca", "Asia/Harbin", "Asia/Istanbul",
    "Asia/Kashgar", "Asia/Katmandu", "Asia/Macao", "Asia/Rangoon", "Asia/Saigon", "Asia/Tel_Aviv",
    "Asia/Thimbu", "Asia/Ujung_Pandang", "Asia/Ulan_Bator", "Atlantic/Faeroe", "Atlantic/Jan_Mayen",
    "Australia/ACT", "Australia/Canberra", "Australia/LHI", "Australia/NSW", "Australia/North",
    "Australia/Queensland", "Australia/South", "Australia/Tasmania", "Australia/Victoria", "Australia/West",
    "Australia/Yancowinna", "Europe/Belfast", "Europe/Kiev", "Europe/Nicosia", "Europe/Tiraspol",
    "Pacific/Enderbury", "Pacific/Johnston", "Pacific/Ponape", "Pacific/Samoa", "Pacific/Truk", "Pacific/Yap",
)
