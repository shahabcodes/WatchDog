package com.shahaabapps.watchdog.feature.geofence

import com.shahaabapps.core.model.GeoMath
import com.shahaabapps.core.model.TrailPoint
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.travel.TravelStopItem
import com.shahaabapps.watchdog.util.METERS_PER_KM
import kotlin.math.abs

// The Today view's playback maths (no Compose), so it can be unit tested.

/** A gap longer than this between consecutive fixes breaks the drawn path. */
internal const val TRAIL_GAP_MS = 5 * 60_000L

/** How close (either side) a saved place's arrival must be for the scrubber to say "near" it. */
internal const val NEAR_STOP_MS = 10 * 60_000L

/** Fractions closer than this to the playhead count as "at" it when stepping between stops. */
private const val STEP_EPSILON = 0.001f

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

/** Where each recorded stop falls along the timeline (0..1, sorted), for ticks and stepping. */
internal fun stopTimelineFractions(stops: List<TravelStopItem>, startMs: Long, rangeMs: Long): List<Float> =
    if (rangeMs <= 0L) emptyList()
    else stops.filter { !it.current }
        .map { ((it.stop.arrivalMillis - startMs).toFloat() / rangeMs).coerceIn(0f, 1f) }
        .sorted()

/** The stop before the playhead at [current] (or the start). */
internal fun previousStopFraction(fractions: List<Float>, current: Float): Float =
    fractions.lastOrNull { it < current - STEP_EPSILON } ?: 0f

/** The stop after the playhead at [current] (or the end). */
internal fun nextStopFraction(fractions: List<Float>, current: Float): Float =
    fractions.firstOrNull { it > current + STEP_EPSILON } ?: 1f

/** "Previous stop" has somewhere to go: the playhead isn't at the start. */
internal fun hasStopBefore(fractions: List<Float>, current: Float): Boolean =
    fractions.isNotEmpty() && current > STEP_EPSILON

/** "Next stop" has somewhere to go: the playhead isn't at the end. */
internal fun hasStopAfter(fractions: List<Float>, current: Float): Boolean =
    fractions.isNotEmpty() && current < 1f - STEP_EPSILON

/** What TalkBack says for a playback speed: "Normal speed", "2 times speed". */
internal fun speedDescription(speed: Float): String =
    if (speed == 1f) str(R.string.p_normal_speed) else str(R.string.p_x_times_speed, speed.toInt())

/** The playback moment for a 0..1 [progress] through the day's [rangeMs]. */
internal fun playbackTime(startMs: Long, progress: Float, rangeMs: Long): Long =
    startMs + (progress * rangeMs).toLong()

/**
 * The saved place at the playback moment [tMs]: the one being visited then, else
 * the nearest arrival within [NEAR_STOP_MS]; null when none is close.
 */
internal fun nearPlaceName(stops: List<TravelStopItem>, tMs: Long): String? =
    stops.firstOrNull {
        !it.current && tMs in it.stop.arrivalMillis..it.stop.departureMillis
    }?.placeName ?: stops.filter { !it.current && it.placeName != null }
        .minByOrNull { abs(it.stop.arrivalMillis - tMs) }
        ?.takeIf { abs(it.stop.arrivalMillis - tMs) < NEAR_STOP_MS }
        ?.placeName

/**
 * How long playing the rest of the day takes. The run tracks the day's ACTUAL
 * elapsed time (~100x real time at 1x — a 1 h window ≈ 36 s), clamped to a
 * watchable range, so a short errand plays quickly and a long day takes longer.
 */
internal fun playbackDurationMs(rangeMs: Long, remaining: Float, speed: Float): Int {
    val base1x = (rangeMs / PLAYBACK_TIME_SCALE).coerceIn(MIN_PLAYBACK_MS, MAX_PLAYBACK_MS)
    return (base1x * remaining / speed).toInt().coerceAtLeast(1)
}

/** One stay on the day strip: where it starts and ends (0..1), and whether it is a saved place. */
internal data class StopSpan(val from: Float, val to: Float, val saved: Boolean)

/** The day's recorded stays as spans along the strip, earliest first. */
internal fun stopSpans(stops: List<TravelStopItem>, startMs: Long, rangeMs: Long): List<StopSpan> =
    if (rangeMs <= 0L) emptyList()
    else stops.filter { !it.current }
        .sortedBy { it.stop.arrivalMillis }
        .map {
            val from = ((it.stop.arrivalMillis - startMs).toFloat() / rangeMs).coerceIn(0f, 1f)
            val to = ((it.stop.departureMillis - startMs).toFloat() / rangeMs).coerceIn(from, 1f)
            StopSpan(from, to, it.placeName != null)
        }

/** The playback speeds, in the order the speed button steps through them. */
internal val PLAYBACK_SPEEDS = listOf(1f, 2f, 4f)

/** The speed after [speed] when the speed button is tapped: 1, 2, 4, then 1 again. */
internal fun nextSpeed(speed: Float): Float =
    PLAYBACK_SPEEDS[(PLAYBACK_SPEEDS.indexOf(speed) + 1).mod(PLAYBACK_SPEEDS.size)]

/** The day's stops in the order they happened, with where the child is now last. */
internal fun chronologicalStops(stops: List<TravelStopItem>): List<TravelStopItem> =
    stops.sortedWith(compareBy({ it.current }, { it.stop.arrivalMillis }))
