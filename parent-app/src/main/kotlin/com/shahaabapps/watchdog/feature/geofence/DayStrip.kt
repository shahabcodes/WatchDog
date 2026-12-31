package com.shahaabapps.watchdog.feature.geofence

import com.shahaabapps.watchdog.feature.travel.TravelStopItem
import java.time.LocalDate
import java.time.ZoneId

// The strip of one day, 6 AM to 11 PM: what it covers, and where a moment stands on it (no Compose).

/** The strip on a child's page shows the day from 6 AM to 11 PM. */
internal const val DAY_STRIP_FROM_MINUTE = 6 * 60
internal const val DAY_STRIP_TO_MINUTE = 23 * 60
internal const val MINUTE_MILLIS = 60_000L

/** A stretch of one day: when it starts, and how long it is. */
internal data class DaySpan(val startMs: Long, val rangeMs: Long) {
    val endMs: Long get() = startMs + rangeMs
}

/** 6 AM to 11 PM of [date] where the parent is: what the strip on a child's page covers. */
internal fun dayStrip(date: LocalDate, zone: ZoneId): DaySpan {
    val midnight = date.atStartOfDay(zone).toInstant().toEpochMilli()
    return DaySpan(midnight + DAY_STRIP_FROM_MINUTE * MINUTE_MILLIS, (DAY_STRIP_TO_MINUTE - DAY_STRIP_FROM_MINUTE) * MINUTE_MILLIS)
}

/**
 * What the strip under the map covers: 6 AM to 11 PM of [date], and more when they were out earlier or
 * later than that ([day]: from the first position to the last). After the last position it stays empty.
 */
internal fun stripSpan(date: LocalDate, day: DaySpan, zone: ZoneId): DaySpan {
    val usual = dayStrip(date, zone)
    if (day.rangeMs <= 0L) return usual
    val from = minOf(usual.startMs, day.startMs)
    return DaySpan(from, maxOf(usual.endMs, day.endMs) - from)
}

/** Where on the [strip] (0..1) the replay's face stands, at [progress] through the [day]. */
internal fun onStrip(progress: Float, day: DaySpan, strip: DaySpan): Float =
    momentIn(strip, playbackTime(day.startMs, progress, day.rangeMs))

/** Where in the [day] the replay stands (0..1) for a spot [at] (0..1) on the [strip]; it stops at the first and the last position. */
internal fun fromStrip(at: Float, day: DaySpan, strip: DaySpan): Float =
    stopProgress(playbackTime(strip.startMs, at, strip.rangeMs), day.startMs, day.rangeMs)

/**
 * The day's recorded stays that fall, at least partly, inside [span]. Where the child is right
 * now is not a stay until it has lasted, so it is left out: a day with only that has no places yet.
 */
internal fun staysWithin(stops: List<TravelStopItem>, span: DaySpan): List<TravelStopItem> =
    stops.filter { !it.current && it.stop.departureMillis > span.startMs && it.stop.arrivalMillis < span.endMs }
        .sortedBy { it.stop.arrivalMillis }
