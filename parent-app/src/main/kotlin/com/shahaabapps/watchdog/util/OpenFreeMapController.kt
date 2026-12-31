package com.shahaabapps.watchdog.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import kotlin.math.abs

/**
 * Controls an [OpenFreeMap]: holds the live [MapLibreMap], exposes camera moves,
 * and projects geographic coordinates to screen pixels so overlays (markers,
 * geofence circles, paths) can be drawn in a Compose Canvas on top of the tiles.
 */
class OpenFreeMapController internal constructor(
    initialLat: Double,
    initialLng: Double,
    initialZoom: Double,
) {
    internal var map: MapLibreMap? = null
    /** Bumped on every camera move so overlays re-project. */
    internal val tick = mutableIntStateOf(0)
    internal val initial = Triple(initialLat, initialLng, initialZoom)

    fun hasMap(): Boolean = map != null

    fun moveTo(lat: Double, lng: Double, zoom: Double) {
        map?.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(lat, lng), zoom))
    }

    fun animateTo(lat: Double, lng: Double, zoom: Double, durationMs: Int = 700) {
        map?.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(lat, lng), zoom), durationMs)
    }

    /** Frame all [points] (route + stops) within the viewport with padding. */
    fun fitBounds(points: List<Pair<Double, Double>>, paddingPx: Int = 140, durationMs: Int = 700) {
        val m = map ?: return
        if (points.isEmpty()) return
        if (points.size == 1) {
            animateTo(points[0].first, points[0].second, SINGLE_POINT_ZOOM, durationMs)
            return
        }
        val builder = LatLngBounds.Builder()
        points.forEach { builder.include(LatLng(it.first, it.second)) }
        runCatching {
            val bounds = builder.build()
            // A day spent in one spot has next to no size: the box that just holds it is closer than any map is
            // drawn, and the tiles made for it there fill the phone's memory. Never closer than a single point.
            val around = m.getCameraForLatLngBounds(bounds, IntArray(SIDES) { paddingPx })
            val target = around?.target
            if (target != null && around.zoom > SINGLE_POINT_ZOOM) {
                animateTo(target.latitude, target.longitude, SINGLE_POINT_ZOOM, durationMs)
            } else {
                m.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, paddingPx), durationMs)
            }
        }
    }

    /**
     * Screen pixel position of a coordinate, or null before the map is ready or
     * when the point can't be shown. With the camera tilted (3D style), points
     * behind the camera project to bogus mirrored positions, which drew stray
     * route lines across the map; those are detected by projecting back and
     * checking we land near the original point.
     */
    fun toScreen(lat: Double, lng: Double): Offset? {
        val m = map ?: return null
        val proj = m.projection
        val p = proj.toScreenLocation(LatLng(lat, lng))
        if (!p.x.isFinite() || !p.y.isFinite()) return null
        // Far outside the viewport the coordinates get huge; nothing to draw there.
        if (abs(p.x) > MAX_SCREEN_COORD || abs(p.y) > MAX_SCREEN_COORD) return null
        if (m.cameraPosition.tilt > MIN_TILT_DEGREES) {
            val back = proj.fromScreenLocation(p)
            val err = distanceMeters(lat, lng, back.latitude, back.longitude)
            val target = m.cameraPosition.target
            val fromCenter = if (target != null) distanceMeters(lat, lng, target.latitude, target.longitude) else 0.0
            if (err > maxOf(MIN_REPROJECT_ERROR_M, fromCenter * MAX_REPROJECT_ERROR_SHARE)) return null
        }
        return Offset(p.x, p.y)
    }

    /** How many screen pixels a distance in metres spans at the given latitude. */
    fun pixelsForMeters(lat: Double, meters: Double): Float {
        val m = map ?: return 0f
        val metersPerPixel = m.projection.getMetersPerPixelAtLatitude(lat)
        if (metersPerPixel <= 0.0) return 0f
        return (meters / metersPerPixel).toFloat()
    }
}

@Composable
fun rememberOpenFreeMapController(
    lat: Double,
    lng: Double,
    zoom: Double,
): OpenFreeMapController = remember { OpenFreeMapController(lat, lng, zoom) }

private const val MAX_SCREEN_COORD = 100_000f

/** Zoom used to "fit" a single point. */
private const val SINGLE_POINT_ZOOM = 16.5

/** Left, top, right and bottom. */
private const val SIDES = 4

/** As close as the map goes, by hand or by itself: past this there is nothing more to see, only more memory used. */
internal const val CLOSEST_ZOOM = 20.0

/** Below this tilt the camera is treated as flat (no mirrored projections). */
private const val MIN_TILT_DEGREES = 0.5

/**
 * A tilted projection that round-trips further off than this is behind the camera:
 * at least [MIN_REPROJECT_ERROR_M], or this share of the distance from the centre.
 */
private const val MIN_REPROJECT_ERROR_M = 100.0
private const val MAX_REPROJECT_ERROR_SHARE = 0.1
