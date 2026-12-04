package com.shahaabapps.watchdog.feature.focus

import androidx.compose.ui.graphics.Color
import com.shahaabapps.watchdog.util.DAYS_PER_WEEK
import com.shahaabapps.watchdog.util.HOURS_PER_DAY
import com.shahaabapps.watchdog.util.HOURS_PER_HALF_DAY
import com.shahaabapps.watchdog.util.MINUTES_PER_HOUR

internal val BEDTIME_TINT = Color(0xFF7C6FF0)
internal val SCHOOL_TINT = Color(0xFFF59E0B)
internal val DAY_LABELS = listOf("M", "T", "W", "T", "F", "S", "S")
private val DAY_SHORT = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
internal val DAY_NAMES = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
private val WEEKDAYS = setOf(1, 2, 3, 4, 5)
private val WEEKEND = setOf(6, 7)

internal fun clock(minute: Int): String {
    val h = (minute / MINUTES_PER_HOUR) % HOURS_PER_DAY
    val m = minute % MINUTES_PER_HOUR
    val ampm = if (h < HOURS_PER_HALF_DAY) "AM" else "PM"
    val h12 = when {
        h == 0 -> HOURS_PER_HALF_DAY
        h > HOURS_PER_HALF_DAY -> h - HOURS_PER_HALF_DAY
        else -> h
    }
    return "%d:%02d %s".format(h12, m, ampm)
}

internal fun daysSummary(days: Set<Int>): String = when {
    days.size == DAYS_PER_WEEK -> "Every day"
    days == WEEKDAYS -> "Weekdays"
    days == WEEKEND -> "Weekends"
    days.isEmpty() -> "No days"
    // "M T T" was ambiguous (Tuesday or Thursday?).
    else -> days.sorted().joinToString(", ") { DAY_SHORT[it - 1] }
}

internal fun zoneOffsetLabel(id: String): String {
    val off = zoneOffset(id) ?: return ""
    return if (off.totalSeconds == 0) "UTC" else "UTC" + off.id
}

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
