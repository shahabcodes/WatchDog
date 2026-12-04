package com.shahaabapps.shield.location

import android.content.Context
import com.shahaabapps.core.common.Diag
import com.shahaabapps.core.firebase.geofence.GeofenceRepository
import com.shahaabapps.core.model.GeoMath
import com.shahaabapps.core.model.Geofence
import com.shahaabapps.core.model.GeofenceEvent
import com.shahaabapps.core.model.GeofenceShape
import com.shahaabapps.core.model.GeofenceTransition
import com.shahaabapps.core.model.GeofenceTrigger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/**
 * Enter/exit detection from the continuous location stream — a reliable
 * backstop to Play Services geofencing (which often drops transitions). Shares
 * [GeofenceStateStore] with [GeofenceBroadcastReceiver], so whichever observes
 * a transition first flips the state and the other won't double-report.
 *
 * Arrival requires dwelling [DWELL_DELAY_MS] inside (a pass-by doesn't count);
 * departure requires moving beyond the radius + [EXIT_BUFFER_METERS] after a
 * recorded arrival (hysteresis avoids boundary flip-flop).
 */
internal class GeofenceTransitionChecker(
    private val context: Context,
    private val scope: CoroutineScope,
    private val geofenceRepository: GeofenceRepository,
) {
    // Active geofences + pending-arrival dwell timers, for stream-based
    // enter/exit detection (a reliable backup to Play Services geofencing).
    @Volatile
    var activeGeofences: List<Geofence> = emptyList()
    private val dwellSince = ConcurrentHashMap<String, Long>()

    /** When the device first went confidently beyond a place's exit buffer (for sustained-exit confirmation). */
    private val exitSince = ConcurrentHashMap<String, Long>()

    @Synchronized
    fun check(childId: String, lat: Double, lng: Double, acc: Float, now: Long) {
        if (acc > 0f && acc > GEO_ACCURACY_MAX_METERS) return
        for (g in activeGeofences) {
            if (!g.active || g.id.isBlank()) continue
            val wantsEnter = g.trigger == GeofenceTrigger.ENTER || g.trigger == GeofenceTrigger.ENTER_EXIT
            val wantsExit = g.trigger == GeofenceTrigger.EXIT || g.trigger == GeofenceTrigger.ENTER_EXIT
            val distToCenter = GeoMath.distanceMeters(lat, lng, g.latitude, g.longitude)
            val inside = if (g.shape == GeofenceShape.POLYGON && g.points.size >= 3) {
                GeoMath.containsPoint(g.points, lat, lng)
            } else {
                distToCenter <= g.radiusMeters
            }
            // Account for the fix's own uncertainty: only "beyond exit" when the
            // device is CONFIDENTLY past the buffer, so a single fuzzy overnight fix
            // can't trip a phantom departure.
            val beyondExit = distToCenter - acc.coerceAtLeast(0f) > g.radiusMeters + EXIT_BUFFER_METERS
            val wasInside = GeofenceStateStore.isInside(context, g.id)

            when {
                inside && !wasInside -> {
                    exitSince.remove(g.id)
                    val since = dwellSince.getOrPut(g.id) { now }
                    if (now - since >= DWELL_DELAY_MS) {
                        dwellSince.remove(g.id)
                        GeofenceStateStore.setInside(context, g.id, true)
                        if (wantsEnter) reportTransition(childId, g, GeofenceTransition.ENTER, lat, lng, now, acc, distToCenter)
                    }
                }
                inside -> { // confidently back inside → cancel any pending exit
                    dwellSince.remove(g.id)
                    exitSince.remove(g.id)
                }
                else -> {
                    dwellSince.remove(g.id) // left before dwelling → cancel pending arrival
                    if (wasInside && beyondExit) {
                        // Require staying beyond the buffer for a confirmation window
                        // (like the arrival dwell) before declaring a departure.
                        val since = exitSince.getOrPut(g.id) { now }
                        if (now - since >= EXIT_CONFIRM_MS) {
                            exitSince.remove(g.id)
                            GeofenceStateStore.setInside(context, g.id, false)
                            if (wantsExit) reportTransition(childId, g, GeofenceTransition.EXIT, lat, lng, now, acc, distToCenter)
                        }
                    }
                    // In the hysteresis band (not confidently beyond): keep any pending
                    // exit timer, report nothing — avoids boundary flip-flop.
                }
            }
        }
    }

    private fun reportTransition(
        childId: String,
        g: Geofence,
        transition: GeofenceTransition,
        lat: Double,
        lng: Double,
        now: Long,
        accuracy: Float,
        distanceMeters: Double,
    ) {
        // src=check: this backup check (not Android's geofencing) saw the move. The
        // place id, fix accuracy and distance from the centre explain a wrong alert;
        // the place name and coordinates are never logged.
        Diag.info(
            "geofence",
            "$transition place=${g.id} src=check acc=${accuracy.toInt()}m dist=${distanceMeters.toInt()}m radius=${g.radiusMeters.toInt()}m",
        )
        scope.launch {
            runCatching {
                geofenceRepository.reportEvent(
                    childId,
                    GeofenceEvent(
                        geofenceId = g.id,
                        geofenceName = g.name,
                        transition = transition,
                        latitude = lat,
                        longitude = lng,
                        timestampMillis = now,
                    ),
                )
            }.onFailure {
                Diag.warn("geofence", "$transition place=${g.id} not reported: ${it.message}")
            }
        }
    }

    private companion object {
        const val GEO_ACCURACY_MAX_METERS = 75f // max fix fuzziness for geofence enter/exit
        const val EXIT_CONFIRM_MS = 120_000L // must stay beyond the exit buffer this long to count as "left"
    }
}
