package com.shahaabapps.watchdog.util

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Great-circle distance in metres (haversine). */
internal fun distanceMeters(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
    val r = 6_371_000.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLng = Math.toRadians(lng2 - lng1)
    val a = sin(dLat / 2).let { it * it } +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
        sin(dLng / 2).let { it * it }
    return 2 * r * asin(sqrt(a.coerceIn(0.0, 1.0)))
}

/**
 * Half the height and width, in degrees of latitude and longitude, of the area a
 * [widthPx] x [heightPx] Web-Mercator image covers at [zoom] around latitude [lat].
 */
internal fun snapshotHalfSpanDegrees(lat: Double, zoom: Double, widthPx: Int, heightPx: Int): Pair<Double, Double> {
    val latRad = Math.toRadians(lat)
    val metersPerPx = 156543.03392 * cos(latRad) / Math.pow(2.0, zoom)
    val halfWMeters = metersPerPx * widthPx / 2.0
    val halfHMeters = metersPerPx * heightPx / 2.0
    val dLat = halfHMeters / 111_320.0
    val dLng = halfWMeters / (111_320.0 * cos(latRad).coerceAtLeast(1e-6))
    return dLat to dLng
}
