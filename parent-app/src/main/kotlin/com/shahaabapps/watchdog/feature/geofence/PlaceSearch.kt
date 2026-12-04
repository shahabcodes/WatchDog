package com.shahaabapps.watchdog.feature.geofence

import android.content.Context
import android.location.Geocoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

/** Most results asked of the geocoder per search. */
private const val MAX_RESULTS = 5

/** Half the side of the "nearby" box searched first, in degrees (~50 km). */
private const val NEAR_BOX_DEGREES = 0.5

/**
 * Looks up an address or place name with Android's on-device [Geocoder] (no API
 * key; network-backed), preferring results within ~50 km of [near] when given.
 * Returns an empty list when there's no geocoder or nothing matches.
 */
suspend fun searchAddress(context: Context, query: String, near: Pair<Double, Double>?): List<AddressHit> =
    withContext(Dispatchers.IO) {
        if (query.isBlank() || !Geocoder.isPresent()) return@withContext emptyList()
        val geocoder = Geocoder(context, Locale.getDefault())
        runCatching {
            @Suppress("DEPRECATION")
            val nearby = near?.let { (lat, lng) ->
                geocoder.getFromLocationName(
                    query,
                    MAX_RESULTS,
                    lat - NEAR_BOX_DEGREES,
                    lng - NEAR_BOX_DEGREES,
                    lat + NEAR_BOX_DEGREES,
                    lng + NEAR_BOX_DEGREES,
                )
            }.orEmpty()
            @Suppress("DEPRECATION")
            val results = nearby.ifEmpty { geocoder.getFromLocationName(query, MAX_RESULTS).orEmpty() }
            results.map { a ->
                val line = a.getAddressLine(0)
                    ?: listOfNotNull(a.featureName, a.locality, a.countryName).joinToString(", ")
                AddressHit(line, a.latitude, a.longitude)
            }
        }.getOrDefault(emptyList())
    }
