package com.shahaabapps.watchdog.feature.home

import com.shahaabapps.watchdog.util.snapshotHalfSpanDegrees
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.roundToInt

// Where Home's still map looks, and where each child's face goes on it.

/** A point on the map. */
internal data class MapPoint(val lat: Double, val lng: Double)

/** The middle of the map and how far in it is zoomed. */
internal data class MapCamera(val lat: Double, val lng: Double, val zoom: Double)

/** A place on the picture, in pixels from its top left corner. */
internal data class PinSpot(val x: Float, val y: Float)

/**
 * A camera that shows every one of [points] inside the middle [innerW] x [innerH]
 * pixels of the picture. One point, or several at one spot, gets street level
 * ([MAX_ZOOM]). The result is rounded, so a few metres of GPS drift between two
 * fixes gives the same camera and the picture is not drawn again.
 */
internal fun fitCamera(points: List<MapPoint>, innerW: Int, innerH: Int): MapCamera? {
    if (points.isEmpty()) return null
    val lat = (points.maxOf { it.lat } + points.minOf { it.lat }) / 2
    val lng = (points.maxOf { it.lng } + points.minOf { it.lng }) / 2
    val halfLat = points.maxOf { abs(it.lat - lat) }
    val halfLng = points.maxOf { abs(it.lng - lng) }
    // What the inner area covers at zoom 0; each zoom level halves it.
    val (lat0, lng0) = snapshotHalfSpanDegrees(lat, 0.0, innerW.coerceAtLeast(1), innerH.coerceAtLeast(1))
    val zoomLat = if (halfLat > 0) log2(lat0 / halfLat) else MAX_ZOOM
    val zoomLng = if (halfLng > 0) log2(lng0 / halfLng) else MAX_ZOOM
    val zoom = minOf(zoomLat, zoomLng, MAX_ZOOM).coerceAtLeast(MIN_ZOOM)
    return MapCamera(round(lat, POSITION_STEP), round(lng, POSITION_STEP), round(zoom, ZOOM_STEP))
}

/** Where [point] falls on a [widthPx] x [heightPx] picture taken with [camera]. */
internal fun spotOf(point: MapPoint, camera: MapCamera, widthPx: Int, heightPx: Int): PinSpot {
    val (halfLat, halfLng) = snapshotHalfSpanDegrees(camera.lat, camera.zoom, widthPx, heightPx)
    val x = widthPx / 2f + ((point.lng - camera.lng) / halfLng * widthPx / 2).toFloat()
    val y = heightPx / 2f - ((point.lat - camera.lat) / halfLat * heightPx / 2).toFloat()
    return PinSpot(x, y)
}

/**
 * Children at the same place share one pin: [spots] closer than [within] pixels
 * are grouped, in order, and each group sits at the middle of its members.
 */
internal fun <T> groupPins(spots: List<Pair<T, PinSpot>>, within: Float): List<Pair<List<T>, PinSpot>> {
    val groups = mutableListOf<MutableList<Pair<T, PinSpot>>>()
    for (entry in spots) {
        val near = groups.firstOrNull { group ->
            group.any { hypot(it.second.x - entry.second.x, it.second.y - entry.second.y) < within }
        }
        if (near != null) near += entry else groups += mutableListOf(entry)
    }
    return groups.map { group ->
        val x = group.map { it.second.x }.average().toFloat()
        val y = group.map { it.second.y }.average().toFloat()
        group.map { it.first } to PinSpot(x, y)
    }
}

private fun log2(value: Double): Double = ln(value) / ln(2.0)

private fun round(value: Double, step: Double): Double = (value / step).roundToInt() * step

/** Street level: close enough to tell one house from the next. */
internal const val MAX_ZOOM = 15.5
private const val MIN_ZOOM = 2.0

/** About 20 metres. */
private const val POSITION_STEP = 0.0002
private const val ZOOM_STEP = 0.25
