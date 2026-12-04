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

    /** One location fix: where, how fuzzy (meters) and when. */
    private class Fix(val lat: Double, val lng: Double, val acc: Float, val now: Long)

    @Synchronized
    fun check(childId: String, lat: Double, lng: Double, acc: Float, now: Long) {
        if (acc > 0f && acc > GEO_ACCURACY_MAX_METERS) return
        val fix = Fix(lat, lng, acc, now)
        activeGeofences.filter { it.active && it.id.isNotBlank() }.forEach { checkPlace(childId, it, fix) }
    }

    private fun checkPlace(childId: String, g: Geofence, fix: Fix) {
        val distToCenter = GeoMath.distanceMeters(fix.lat, fix.lng, g.latitude, g.longitude)
        val inside = if (g.shape == GeofenceShape.POLYGON && g.points.size >= MIN_POLYGON_POINTS) {
            GeoMath.containsPoint(g.points, fix.lat, fix.lng)
        } else {
            distToCenter <= g.radiusMeters
        }
        val wasInside = GeofenceStateStore.isInside(context, g.id)
        when {
            inside && !wasInside -> onArriving(childId, g, fix, distToCenter)
            inside -> { // confidently back inside → cancel any pending exit
                dwellSince.remove(g.id)
                exitSince.remove(g.id)
            }
            else -> {
                dwellSince.remove(g.id) // left before dwelling → cancel pending arrival
                // Account for the fix's own uncertainty: only "beyond exit" when the
                // device is CONFIDENTLY past the buffer, so a single fuzzy overnight fix
                // can't trip a phantom departure.
                val beyondExit = distToCenter - fix.acc.coerceAtLeast(0f) > g.radiusMeters + EXIT_BUFFER_METERS
                if (wasInside && beyondExit) onLeaving(childId, g, fix, distToCenter)
                // In the hysteresis band (not confidently beyond): keep any pending
                // exit timer, report nothing — avoids boundary flip-flop.
            }
        }
    }

    /** Inside a place not yet recorded as entered: arrive once the dwell has passed. */
    private fun onArriving(childId: String, g: Geofence, fix: Fix, distToCenter: Double) {
        exitSince.remove(g.id)
        val since = dwellSince.getOrPut(g.id) { fix.now }
        if (fix.now - since < DWELL_DELAY_MS) return
        dwellSince.remove(g.id)
        GeofenceStateStore.setInside(context, g.id, true)
        val wantsEnter = g.trigger == GeofenceTrigger.ENTER || g.trigger == GeofenceTrigger.ENTER_EXIT
        if (wantsEnter) reportTransition(childId, g, GeofenceTransition.ENTER, fix, distToCenter)
    }

    /**
     * Confidently beyond an entered place's exit buffer: require staying there for a
     * confirmation window (like the arrival dwell) before declaring a departure.
     */
    private fun onLeaving(childId: String, g: Geofence, fix: Fix, distToCenter: Double) {
        val since = exitSince.getOrPut(g.id) { fix.now }
        if (fix.now - since < EXIT_CONFIRM_MS) return
        exitSince.remove(g.id)
        GeofenceStateStore.setInside(context, g.id, false)
        val wantsExit = g.trigger == GeofenceTrigger.EXIT || g.trigger == GeofenceTrigger.ENTER_EXIT
        if (wantsExit) reportTransition(childId, g, GeofenceTransition.EXIT, fix, distToCenter)
    }

    private fun reportTransition(childId: String, g: Geofence, transition: GeofenceTransition, fix: Fix, distanceMeters: Double) {
        // src=check: this backup check (not Android's geofencing) saw the move. The
        // place id, fix accuracy and distance from the centre explain a wrong alert;
        // the place name and coordinates are never logged.
        Diag.info(
            "geofence",
            "$transition place=${g.id} src=check acc=${fix.acc.toInt()}m dist=${distanceMeters.toInt()}m " +
                "radius=${g.radiusMeters.toInt()}m",
        )
        val lat = fix.lat
        val lng = fix.lng
        val now = fix.now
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
        const val MIN_POLYGON_POINTS = 3 // fewer points can't enclose an area: fall back to the radius
    }
}
