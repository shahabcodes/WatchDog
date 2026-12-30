package com.shahaabapps.watchdog.feature.alerts

import com.shahaabapps.core.ui.text.AppText
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.util.MINUTES_PER_HOUR
import com.shahaabapps.watchdog.util.MINUTE_MS
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.TimeZone

// Times and dates in the bell's words (no Compose), so they can be unit tested.

/** Asks answered within this many hours read "3 h ago"; older ones show the clock time. */
private const val AGO_HOURS = 6

internal fun millisToDate(millis: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate =
    Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

private val clockFmt: DateTimeFormatter get() = DateTimeFormatter.ofPattern("h:mm a", AppText.locale())
private val timeFmt: DateTimeFormatter get() = DateTimeFormatter.ofPattern("h:mm a", AppText.locale())
// Arabic puts the day first and has its own comma.
private val dateFmt: DateTimeFormatter
    get() {
        val locale = AppText.locale()
        return DateTimeFormatter.ofPattern(if (locale.language == AppText.ARABIC) "d MMM، h:mm a" else "MMM d, h:mm a", locale)
    }

internal fun clockLabel(minuteOfDay: Int): String =
    LocalTime.of(minuteOfDay / MINUTES_PER_HOUR, minuteOfDay % MINUTES_PER_HOUR).format(clockFmt)

/** A clock time as a chip says it: "7 PM" on the hour, "6:30 PM" otherwise. */
internal fun shortClockLabel(minuteOfDay: Int): String {
    val time = LocalTime.of(minuteOfDay / MINUTES_PER_HOUR % HOURS_PER_DAY, minuteOfDay % MINUTES_PER_HOUR)
    return time.format(DateTimeFormatter.ofPattern(if (time.minute == 0) "h a" else "h:mm a", AppText.locale()))
}

private const val HOURS_PER_DAY = 24

/** The next time today/tomorrow matching [minuteOfDay], as wall-clock millis. */
internal fun minuteOfDayToFutureMillis(
    minuteOfDay: Int,
    now: Long = System.currentTimeMillis(),
    zone: TimeZone = TimeZone.getDefault(),
): Long {
    val c = Calendar.getInstance(zone)
    c.timeInMillis = now
    c.set(Calendar.HOUR_OF_DAY, minuteOfDay / MINUTES_PER_HOUR)
    c.set(Calendar.MINUTE, minuteOfDay % MINUTES_PER_HOUR)
    c.set(Calendar.SECOND, 0)
    c.set(Calendar.MILLISECOND, 0)
    if (c.timeInMillis <= now) c.add(Calendar.DAY_OF_YEAR, 1)
    return c.timeInMillis
}

/** The minute of the day an hour from [now]: where the "until" time picker starts. */
internal fun minuteOfDayInAnHour(now: Long = System.currentTimeMillis(), zone: TimeZone = TimeZone.getDefault()): Int {
    val c = Calendar.getInstance(zone)
    c.timeInMillis = now
    c.add(Calendar.HOUR_OF_DAY, 1)
    return c.get(Calendar.HOUR_OF_DAY) * MINUTES_PER_HOUR + c.get(Calendar.MINUTE)
}

/** "2:09 PM" today, "Mar 3, 2:09 PM" on another day; blank when unknown. */
internal fun timeLabel(
    millis: Long,
    today: LocalDate = LocalDate.now(),
    zone: ZoneId = ZoneId.systemDefault(),
): String {
    if (millis <= 0) return ""
    val zdt = Instant.ofEpochMilli(millis).atZone(zone)
    return if (zdt.toLocalDate() == today) zdt.format(timeFmt) else zdt.format(dateFmt)
}

/** "just now", "2 min ago", "3 h ago", then the clock time. */
internal fun agoLabel(millis: Long, now: Long): String {
    if (millis <= 0) return ""
    val m = ((now - millis) / MINUTE_MS).coerceAtLeast(0)
    return when {
        m < 1 -> str(R.string.pb_just_now)
        m < MINUTES_PER_HOUR -> str(R.string.p_x_min_ago, m)
        m < AGO_HOURS * MINUTES_PER_HOUR -> str(R.string.p_x_h_ago, m / MINUTES_PER_HOUR)
        else -> timeLabel(millis)
    }
}
