package com.shahaabapps.watchdog.feature.geofence

import com.shahaabapps.core.model.TrailPoint
import com.shahaabapps.watchdog.feature.travel.TravelStopItem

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
