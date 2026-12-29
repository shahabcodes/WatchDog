package com.shahaabapps.watchdog.feature.geofence

import com.shahaabapps.core.model.TrailPoint
import com.shahaabapps.watchdog.feature.travel.TravelStopItem
import kotlin.math.abs

private val DEFAULT_CENTER = 25.2854 to 51.5310 // Doha fallback (lat, lng)

/** A live fix older than this is treated as stale (dot dims, chip shows age). */
internal const val STALE_FIX_MS = 5 * 60_000L

/** Where the map first opens: the child, else the first place, else the first event, else a fallback. */
internal fun initialMapCenter(
    child: Pair<Double, Double>?,
    firstPlace: Pair<Double, Double>?,
    firstEvent: Pair<Double, Double>?,
): Pair<Double, Double> = child ?: firstPlace ?: firstEvent ?: DEFAULT_CENTER

/** Every point of the day (trail, stops, then the live fix), for the "fit day" button. */
internal fun dayFitPoints(
    trail: List<TrailPoint>,
    stops: List<TravelStopItem>,
    child: Pair<Double, Double>?,
): List<Pair<Double, Double>> = buildList {
    trail.forEach { add(it.latitude to it.longitude) }
    stops.forEach { add(it.stop.latitude to it.stop.longitude) }
    child?.let { add(it) }
}

/** How old a fix taken at [timestampMillis] is, or null when unknown. */
internal fun fixAgeMs(timestampMillis: Long?, nowMillis: Long): Long? =
    timestampMillis?.let { if (it > 0) nowMillis - it else null }

/** Whether a fix of [ageMs] is stale (dims the dot and shows a chip). */
internal fun isStaleFix(ageMs: Long?): Boolean = ageMs != null && ageMs > STALE_FIX_MS

/** The letter on the child's map pin: their name's first letter, or "?". */
internal fun childInitialOf(name: String?): String =
    name?.trim()?.firstOrNull()?.uppercaseChar()?.toString() ?: "?"

/** A child's pin on the screen, in px: its middle and half the room it takes sideways (disc or name tag). */
internal data class PinSpot(val x: Float, val y: Float, val halfWidth: Float)

/**
 * Where to draw each pin so that children standing together don't cover each
 * other's faces and names (the prototype sets them side by side): pins on the
 * same line that would touch are laid out next to one another, [gap] apart,
 * around the middle of where they really are. Pins with room keep their place.
 * Returns each pin's x, in the order given.
 */
internal fun spreadPins(spots: List<PinSpot>, sameLine: Float, gap: Float): List<Float> {
    val xs = spots.map { it.x }.toMutableList()
    val order = spots.indices.sortedBy { spots[it].x }
    var group = mutableListOf<Int>()
    fun settle() {
        if (group.size > 1) {
            val width = group.sumOf { (spots[it].halfWidth * 2f).toDouble() }.toFloat() + gap * (group.size - 1)
            var left = group.map { spots[it].x }.average().toFloat() - width / 2f
            group.forEach { i ->
                xs[i] = left + spots[i].halfWidth
                left += spots[i].halfWidth * 2f + gap
            }
        }
        group = mutableListOf()
    }
    order.forEach { i ->
        val last = group.lastOrNull()?.let { spots[it] }
        val touches = last != null &&
            spots[i].x - last.x < last.halfWidth + spots[i].halfWidth + gap &&
            abs(spots[i].y - last.y) < sameLine
        if (!touches) settle()
        group.add(i)
    }
    settle()
    return xs
}
