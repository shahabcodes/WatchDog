package com.shahaabapps.watchdog.feature.geofence

import com.shahaabapps.core.model.GeoMath
import com.shahaabapps.core.model.TrailPoint
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.travel.TravelStopItem
import com.shahaabapps.watchdog.util.METERS_PER_KM
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.sqrt

// The Today view's playback maths (no Compose), so it can be unit tested.

/** A gap longer than this between consecutive fixes breaks the drawn path. */
internal const val TRAIL_GAP_MS = 5 * 60_000L

/** Playback runs at about this many times real time at 1x... */
private const val PLAYBACK_TIME_SCALE = 100f

/** ...but a full day at 1x always takes between these two lengths. */
private const val MIN_PLAYBACK_MS = 12_000f
private const val MAX_PLAYBACK_MS = 240_000f

/** Splits a trail into contiguous segments, breaking at dead-zone time gaps. */
internal fun splitTrailSegments(trail: List<TrailPoint>): List<List<TrailPoint>> {
    if (trail.isEmpty()) return emptyList()
    val segments = mutableListOf<MutableList<TrailPoint>>()
    var current = mutableListOf(trail.first())
    for (i in 1 until trail.size) {
        if (trail[i].timestampMillis - trail[i - 1].timestampMillis > TRAIL_GAP_MS) {
            segments.add(current)
            current = mutableListOf(trail[i])
        } else {
            current.add(trail[i])
        }
    }
    segments.add(current)
    return segments
}

/** Interpolated position along the trail at playback time [t]. */
internal fun positionAt(trail: List<TrailPoint>, t: Long): Pair<Double, Double>? {
    if (trail.isEmpty()) return null
    if (t <= trail.first().timestampMillis) return trail.first().latitude to trail.first().longitude
    if (t >= trail.last().timestampMillis) return trail.last().latitude to trail.last().longitude
    for (i in 0 until trail.size - 1) {
        val a = trail[i]
        val b = trail[i + 1]
        if (t in a.timestampMillis..b.timestampMillis) {
            val span = (b.timestampMillis - a.timestampMillis).coerceAtLeast(1L)
            val f = (t - a.timestampMillis).toDouble() / span
            return (a.latitude + (b.latitude - a.latitude) * f) to (a.longitude + (b.longitude - a.longitude) * f)
        }
    }
    return trail.last().latitude to trail.last().longitude
}

/** Total distance along the trail, in km. */
internal fun trailDistanceKm(trail: List<TrailPoint>): Double {
    var m = 0.0
    for (i in 1 until trail.size) {
        m += GeoMath.distanceMeters(
            trail[i - 1].latitude, trail[i - 1].longitude,
            trail[i].latitude, trail[i].longitude,
        )
    }
    return m / METERS_PER_KM
}

/** The middle of the trail (the mean of its points); null when empty. */
internal fun trailCenter(trail: List<TrailPoint>): Pair<Double, Double>? {
    if (trail.isEmpty()) return null
    return trail.sumOf { it.latitude } / trail.size to trail.sumOf { it.longitude } / trail.size
}

/** Chronological numbers for the day's recorded stops (map markers ↔ timeline list), by stop id. */
internal fun numberStops(stops: List<TravelStopItem>): Map<String, Int> =
    stops.filter { !it.current }
        .sortedBy { it.stop.arrivalMillis }
        .mapIndexed { i, item -> item.stop.id to (i + 1) }
        .toMap()

/** How far through the day (0..1) the replay stands when the child got to a stop, for a day [rangeMs] long from [startMs]. */
internal fun stopProgress(arrivalMillis: Long, startMs: Long, rangeMs: Long): Float =
    if (rangeMs <= 0L) 0f else ((arrivalMillis - startMs).toFloat() / rangeMs).coerceIn(0f, 1f)

/**
 * Where the replay stands after the child's face on the strip was dragged [dragPx] sideways from
 * [from] (0..1), on a strip [widthPx] wide: the face keeps its place under the finger from wherever
 * it was taken hold of, and stops at the day's two ends.
 */
internal fun draggedProgress(from: Float, dragPx: Float, widthPx: Float): Float =
    if (widthPx <= 0f) from.coerceIn(0f, 1f) else (from + dragPx / widthPx).coerceIn(0f, 1f)

/** A point of the day's route as the map shows it: where it is on the screen, in px, and when the child was there. */
internal data class RoutePoint(val x: Float, val y: Float, val timeMs: Long)

/** A spot on the route: how far it is from the finger, in px, and when the child was there. */
private class RouteSpot(val distancePx: Float, val timeMs: Long)

/** The spot nearest to ([x], [y]) on the straight way from [a] to [b], with its moment worked out between theirs. */
private fun nearestOnWay(a: RoutePoint, b: RoutePoint, x: Float, y: Float): RouteSpot {
    val wayX = b.x - a.x
    val wayY = b.y - a.y
    val length2 = wayX * wayX + wayY * wayY
    val along = if (length2 <= 0f) 0f else (((x - a.x) * wayX + (y - a.y) * wayY) / length2).coerceIn(0f, 1f)
    val gapX = x - (a.x + wayX * along)
    val gapY = y - (a.y + wayY * along)
    return RouteSpot(sqrt(gapX * gapX + gapY * gapY), a.timeMs + ((b.timeMs - a.timeMs) * along.toDouble()).toLong())
}

/**
 * Where the replay stands (0..1 through [day]) after the child's pin was dragged to ([x], [y]) on
 * the map: the moment of the point of [route] nearest to the finger, so the pin stays on the day's
 * path however far from it the finger wanders. Where the path passes one spot more than once (a
 * long stay, there and back along one road), of the spots within [slackPx] of the nearest the one
 * closest in time to where the replay stood ([from]) is taken, so the pin does not leap across the
 * day. Null when there is no path, or no day, to follow.
 */
internal fun routeProgress(route: List<RoutePoint>, x: Float, y: Float, from: Float, day: DaySpan, slackPx: Float): Float? {
    if (route.isEmpty() || day.rangeMs <= 0L) return null
    val spots = if (route.size == 1) {
        listOf(nearestOnWay(route.first(), route.first(), x, y))
    } else {
        route.zipWithNext { a, b -> nearestOnWay(a, b, x, y) }
    }
    val reach = spots.minOf { it.distancePx } + slackPx.coerceAtLeast(0f)
    val stood = playbackTime(day.startMs, from.coerceIn(0f, 1f), day.rangeMs)
    val spot = spots.filter { it.distancePx <= reach }.minBy { abs(it.timeMs - stood) }
    return stopProgress(spot.timeMs, day.startMs, day.rangeMs)
}

/** The days "Which day?" offers at a tap: today, yesterday and the two days before, newest first. */
internal fun quickDays(today: LocalDate): List<LocalDate> = (0L until QUICK_DAYS).map { today.minusDays(it) }

private const val QUICK_DAYS = 4L

/** Standing this near the end of the day, Play has nothing left to show: it plays the day again from its start. */
private const val PLAY_AGAIN_MS = 3 * 60_000f

/** ...or, on a short day, this near as a share of it. */
private const val PLAY_AGAIN_SHARE = 0.05f

/** Whether the replay, at [progress] through a day [rangeMs] long, stands at (or all but at) the day's end. */
internal fun atDayEnd(progress: Float, rangeMs: Long): Boolean =
    (1f - progress) * rangeMs <= minOf(PLAY_AGAIN_MS, rangeMs * PLAY_AGAIN_SHARE)

/** When the way they were on at [t] began: when they left the last stop before it; the day's very start when there was none. */
internal fun lastWayStart(stops: List<TravelStopItem>, t: Long): Long =
    stops.filter { !it.current && !it.stillThere && it.stop.departureMillis < t }.maxOfOrNull { it.stop.departureMillis } ?: Long.MIN_VALUE

/** Whether they were staying somewhere at [t], and not on their way. */
internal fun stayingAt(stops: List<TravelStopItem>, t: Long): Boolean =
    stops.any { t >= it.stop.arrivalMillis && (it.current || it.stillThere || t <= it.stop.departureMillis) }

/**
 * For how many minutes no position came in between [fromMs] and [toMs]: the parts of the trail's
 * breaks (see [splitTrailSegments]) that fall there.
 */
internal fun silentMinutes(trail: List<TrailPoint>, fromMs: Long, toMs: Long): Long =
    trail.zipWithNext { a, b ->
        val from = maxOf(a.timestampMillis, fromMs)
        val to = minOf(b.timestampMillis, toMs)
        if (b.timestampMillis - a.timestampMillis > TRAIL_GAP_MS) (to - from).coerceAtLeast(0L) else 0L
    }.sum() / MINUTE_MILLIS

/** What TalkBack says for a playback speed: "Normal speed", "2 times speed". */
internal fun speedDescription(speed: Float): String =
    if (speed == 1f) str(R.string.p_normal_speed) else str(R.string.p_x_times_speed, speed.toInt())

/** The playback moment for a 0..1 [progress] through the day's [rangeMs]. */
internal fun playbackTime(startMs: Long, progress: Float, rangeMs: Long): Long =
    startMs + (progress * rangeMs).toLong()

/**
 * How long playing the rest of the day takes. The run tracks the day's ACTUAL
 * elapsed time (~100x real time at 1x — a 1 h window ≈ 36 s), clamped to a
 * watchable range, so a short errand plays quickly and a long day takes longer.
 */
internal fun playbackDurationMs(rangeMs: Long, remaining: Float, speed: Float): Int {
    val base1x = (rangeMs / PLAYBACK_TIME_SCALE).coerceIn(MIN_PLAYBACK_MS, MAX_PLAYBACK_MS)
    return (base1x * remaining / speed).toInt().coerceAtLeast(1)
}

/**
 * One stay on the day strip: where it starts and ends (0..1), whether it is a saved place, that
 * place's [icon], and the colour it is drawn in ([tone]; null for a stay at no saved place).
 */
internal data class StopSpan(val from: Float, val to: Float, val saved: Boolean, val icon: String? = null, val tone: PlaceTone? = null)

/** The colours a saved place's stays are drawn in on the day strip. */
internal enum class PlaceTone { BLUE, AMBER, GREEN, CORAL, VIOLET, PINK, TEAL, ORANGE }

/** The colours a place that is not home, a school or a park takes one of, by its name. */
private val OTHER_TONES = listOf(PlaceTone.CORAL, PlaceTone.VIOLET, PlaceTone.PINK, PlaceTone.TEAL, PlaceTone.ORANGE)

/**
 * The colour of a saved place on the day strip, the same every day: home is blue, a school amber
 * and a park green, as in the design; any other place keeps one of the remaining colours, picked
 * by its name. A place has no colour of its own in what is saved, so it is worked out here.
 */
internal fun placeTone(name: String, icon: String?): PlaceTone {
    val plain = name.trim().lowercase()
    // A place saved before places had pictures has none: its name then says what it is.
    val kind = icon?.takeIf { it.isNotBlank() && it != "place" } ?: plain
    return when {
        kind == "home" || plain == "home" -> PlaceTone.BLUE
        kind == "school" -> PlaceTone.AMBER
        kind == "park" -> PlaceTone.GREEN
        else -> OTHER_TONES[Math.floorMod(plain.hashCode(), OTHER_TONES.size)]
    }
}

/** The day's recorded stays as spans along the strip, earliest first. */
internal fun stopSpans(stops: List<TravelStopItem>, startMs: Long, rangeMs: Long): List<StopSpan> =
    if (rangeMs <= 0L) emptyList()
    else stops.filter { !it.current }
        .sortedBy { it.stop.arrivalMillis }
        .map {
            val from = ((it.stop.arrivalMillis - startMs).toFloat() / rangeMs).coerceIn(0f, 1f)
            val to = ((it.stop.departureMillis - startMs).toFloat() / rangeMs).coerceIn(from, 1f)
            StopSpan(from, to, it.placeName != null, it.placeIcon, it.placeName?.let { name -> placeTone(name, it.placeIcon) })
        }

/** The day a moment falls on, where the parent is. */
internal fun dayOf(millis: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

/** [at] when it falls on [date], else the last minute of that date: a moment that asks for the right day. */
internal fun dayMoment(date: LocalDate, at: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
    if (dayOf(at, zone) == date) at else date.atTime(LocalTime.MAX).atZone(zone).toInstant().toEpochMilli()

/** How far through [span] the moment [nowMs] is, from 0 to 1. */
internal fun momentIn(span: DaySpan, nowMs: Long): Float =
    if (span.rangeMs <= 0L) 0f else ((nowMs - span.startMs).toFloat() / span.rangeMs).coerceIn(0f, 1f)

/** The playback speeds, in the order the speed button steps through them. */
internal val PLAYBACK_SPEEDS = listOf(1f, 2f, 4f)

/** The speed after [speed] when the speed button is tapped: 1, 2, 4, then 1 again. */
internal fun nextSpeed(speed: Float): Float =
    PLAYBACK_SPEEDS[(PLAYBACK_SPEEDS.indexOf(speed) + 1).mod(PLAYBACK_SPEEDS.size)]

/** The day's stops in the order they happened, with where the child is now last. */
internal fun chronologicalStops(stops: List<TravelStopItem>): List<TravelStopItem> =
    stops.sortedWith(compareBy({ it.current }, { it.stop.arrivalMillis }))
