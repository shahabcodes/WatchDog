package com.shahaabapps.shield.location

import android.content.Context
import android.location.Location
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.firebase.device.DeviceRepository
import com.shahaabapps.core.model.ChildLocation
import com.shahaabapps.core.model.TrailPoint
import com.shahaabapps.core.model.TravelStop
import com.shahaabapps.shield.MILLIS_PER_SECOND
import com.shahaabapps.shield.data.PendingTrailDao
import com.shahaabapps.shield.data.PendingTrailPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

/**
 * Turns raw fixes into what the parent sees: the live marker, the trail, travel
 * stops and geofence transitions, after filtering out GPS jitter and fakes.
 */
internal class LocationPublisher(
    private val context: Context,
    private val scope: CoroutineScope,
    private val deviceRepository: DeviceRepository,
    private val pendingTrailDao: PendingTrailDao,
    private val status: LocationStatusRecorder,
    private val geofences: GeofenceTransitionChecker,
) {
    // Jitter filtering: the last accepted (trusted) position, a smoothing window
    // for a steady marker while stationary, and a tentative move awaiting confirmation.
    var accepted: Location? = null
        private set
    private var acceptedTime = 0L
    private val smoothWindow = ArrayDeque<Location>()
    private var tentativeMove: Location? = null

    // In-memory "stop" cluster for travel history.
    private var stopAnchor: Location? = null
    private var stopArrivalMillis = 0L
    private var stopLastMillis = 0L

    /**
     * Resets the jitter filter so the first fresh fix is trusted (no line drawn
     * from a stale position left over from a previous run).
     */
    fun reset() {
        accepted = null
        acceptedTime = 0L
        tentativeMove = null
        smoothWindow.clear()
    }

    /**
     * Filters out GPS jitter/drift so a stationary device (e.g. sleeping) doesn't
     * fake movement: drops low-accuracy and teleport fixes, holds the marker steady
     * (smoothed centroid) while within the accuracy noise, and only records real
     * movement to the trail after a one-fix confirmation.
     */
    fun publish(childId: String, loc: Location) {
        val now = System.currentTimeMillis()
        // A raw fix was delivered to the app (the OS/GPS is producing fixes).
        status.lastFixMillis = now
        status.lastAccuracy = loc.accuracy
        val prev = accepted
        val rejection = rejectionFor(loc, prev, now)
        when {
            rejection != null -> {
                status.outcome = rejection; status.outcomeMillis = now
                status.record(childId)
            }
            // First fix ever (or after a restart): trust it.
            prev == null -> commitAccepted(childId, loc, now)
            else -> followFix(childId, prev, loc, now)
        }
    }

    /** Why [loc] can't be used at all (the status outcome), or null when it can. */
    private fun rejectionFor(loc: Location, prev: Location?, now: Long): String? = when {
        // Fake GPS (a mock-location app): never publish it; the parent is alerted
        // via the gpsGenuine guard flag.
        MockLocationGuard.reject(context, loc) -> "rejected_mock"
        prev == null -> null
        // 1. Accuracy gate — ignore poor fixes. Relax it while the device is moving
        //    (travelling): a stricter gate drops valid highway fixes, leaving holes.
        loc.accuracy > maxAccuracyFor(loc) -> "rejected_low_accuracy"
        // 2. Teleport gate — ignore impossibly fast jumps.
        prev.distanceTo(loc) / secondsSinceAccepted(now) > MAX_SPEED_MPS -> "rejected_teleport"
        else -> null
    }

    private fun maxAccuracyFor(loc: Location): Float {
        val moving = loc.hasSpeed() && loc.speed > MOVING_SPEED_MPS
        return if (moving) ACCURACY_MAX_MOVING_METERS else ACCURACY_MAX_METERS
    }

    private fun secondsSinceAccepted(now: Long): Double =
        ((now - acceptedTime).coerceAtLeast(1L)) / MILLIS_PER_SECOND.toDouble()

    /** A usable fix after [prev]: hold still within the noise, or confirm a real move. */
    private fun followFix(childId: String, prev: Location, loc: Location, now: Long) {
        val dist = prev.distanceTo(loc)
        // 3. Jitter gate — within combined accuracy noise = still stationary.
        val noise = maxOf(prev.accuracy, loc.accuracy) + MOVE_MARGIN_METERS
        if (dist <= noise) {
            tentativeMove = null
            smoothWindow.addLast(loc)
            while (smoothWindow.size > SMOOTH_WINDOW) smoothWindow.removeFirst()
            val cLat = smoothWindow.map { it.latitude }.average()
            val cLng = smoothWindow.map { it.longitude }.average()
            publishLive(childId, cLat, cLng, loc.accuracy, now)
            return
        }
        // 4. Movement candidate — confirm with one more consistent fix before
        //    treating it as real (so a single bad fix can't start a fake trip).
        //    Hold the live marker at the last confirmed position until then, so an
        //    unconfirmed Wi-Fi/cell fix can't teleport it to a nearby place.
        val tent = tentativeMove
        when {
            tent == null -> {
                tentativeMove = loc
                publishLive(childId, prev.latitude, prev.longitude, prev.accuracy, now)
            }
            tent.distanceTo(loc) <= noise || prev.distanceTo(loc) > noise ->
                commitAccepted(childId, loc, now) // confirmed movement
            else -> {
                tentativeMove = null // bounced back — it was a blip
                publishLive(childId, prev.latitude, prev.longitude, prev.accuracy, now)
            }
        }
    }

    /** Accepts [loc] as the trusted position: updates live, trail and stop tracking. */
    private fun commitAccepted(childId: String, loc: Location, now: Long) {
        accepted = loc
        acceptedTime = now
        tentativeMove = null
        smoothWindow.clear()
        smoothWindow.addLast(loc)
        publishLive(childId, loc.latitude, loc.longitude, loc.accuracy, now)
        val point = TrailPoint(latitude = loc.latitude, longitude = loc.longitude, timestampMillis = now)
        scope.launch {
            // Primary: write the breadcrumb straight to Firestore. Online it lands
            // immediately; offline, Firestore's own on-disk queue holds it and syncs
            // on reconnect. (arrayUnion dedupes, so the Room backup below can't dupe.)
            runCatching { deviceRepository.appendTrailPoint(childId, today(now), point) }
            // Backup: also buffer durably on-device and let the flush worker upload
            // it, in case the direct write is ever lost (app killed mid-sync, etc.).
            runCatching {
                pendingTrailDao.insert(
                    PendingTrailPoint(childId = childId, lat = loc.latitude, lng = loc.longitude, timestampMillis = now),
                )
            }
            LocationFlushWorker.flushNow(context.applicationContext)
        }
        trackStop(childId, loc, now)
    }

    private fun publishLive(childId: String, lat: Double, lng: Double, acc: Float, now: Long) {
        scope.launch {
            val ok = runCatching {
                deviceRepository.updateLocation(
                    childId,
                    ChildLocation(latitude = lat, longitude = lng, accuracyMeters = acc, timestampMillis = now),
                )
            }.getOrNull()?.let { it is AppResult.Success } ?: false
            if (ok) {
                status.lastPublishMillis = System.currentTimeMillis(); status.outcome = "published"
                status.record(childId)
            } else {
                status.outcome = "write_failed"; status.outcomeMillis = System.currentTimeMillis()
                status.record(childId, force = true)
            }
        }
        geofences.check(childId, lat, lng, acc, now)
    }

    private fun today(millis: Long): String =
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
            .toLocalDate().toString()

    /**
     * Groups nearby fixes into a "stop". When the child leaves a spot they stayed
     * at for more than [STOP_MIN_MS], the completed stop is saved to travel history.
     */
    private fun trackStop(childId: String, loc: Location, now: Long) {
        val anchor = stopAnchor
        if (anchor == null) {
            stopAnchor = loc
            stopArrivalMillis = now
            stopLastMillis = now
            return
        }
        if (anchor.distanceTo(loc) <= STOP_RADIUS_METERS) {
            // Still at the same place — extend the stay.
            stopLastMillis = now
            return
        }
        // Moved away: record the previous stay if it was long enough. Use `now`
        // for departure because, with move-only updates, no fixes arrive while
        // stationary — so the stay lasts from arrival until this leaving fix.
        if (now - stopArrivalMillis > STOP_MIN_MS) {
            val stop = TravelStop(
                latitude = anchor.latitude,
                longitude = anchor.longitude,
                arrivalMillis = stopArrivalMillis,
                departureMillis = now,
            )
            scope.launch { runCatching { deviceRepository.addTravelStop(childId, stop) } }
        }
        stopAnchor = loc
        stopArrivalMillis = now
        stopLastMillis = now
    }

    companion object {
        // Travel-history "stop" detection.
        private const val STOP_RADIUS_METERS = 150f
        private const val STOP_MIN_MS = 15 * 60_000L // a stay of more than 15 minutes is a stop

        // Jitter filtering (Phase 1 + 2).
        private const val ACCURACY_MAX_METERS = 50f // drop fixes worse than this (stationary)
        private const val ACCURACY_MAX_MOVING_METERS = 120f // relaxed while travelling
        const val MOVING_SPEED_MPS = 2.5f // ~9 km/h: clearly moving
        private const val MOVE_MARGIN_METERS = 15f // movement must beat the accuracy noise by this
        private const val MAX_SPEED_MPS = 60f // ~216 km/h teleport ceiling
        private const val SMOOTH_WINDOW = 5 // fixes averaged for a steady marker
    }
}
