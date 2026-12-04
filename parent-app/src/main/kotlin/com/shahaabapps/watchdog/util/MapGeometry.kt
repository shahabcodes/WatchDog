package com.shahaabapps.watchdog.util

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Fewest points that make a polygon (an area drawn on the map). */
internal const val MIN_POLYGON_POINTS = 3

/** Metres in a kilometre. */
internal const val METERS_PER_KM = 1000.0

/** Mean Earth radius, in metres. */
private const val EARTH_RADIUS_M = 6_371_000.0

/** Web-Mercator metres per pixel at zoom 0 on the equator (256 px tiles). */
internal const val MERCATOR_METERS_PER_PX_Z0 = 156543.03392

/** Metres in one degree of latitude. */
internal const val METERS_PER_DEGREE_LAT = 111_320.0

/** Floor for cos(latitude) so longitude spans stay finite near the poles. */
private const val MIN_COS_LAT = 1e-6

/** Great-circle distance in metres (haversine). */
internal fun distanceMeters(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
    val r = EARTH_RADIUS_M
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
    val metersPerPx = MERCATOR_METERS_PER_PX_Z0 * cos(latRad) / Math.pow(2.0, zoom)
    val halfWMeters = metersPerPx * widthPx / 2.0
    val halfHMeters = metersPerPx * heightPx / 2.0
    val dLat = halfHMeters / METERS_PER_DEGREE_LAT
    val dLng = halfWMeters / (METERS_PER_DEGREE_LAT * cos(latRad).coerceAtLeast(MIN_COS_LAT))
    return dLat to dLng
}
