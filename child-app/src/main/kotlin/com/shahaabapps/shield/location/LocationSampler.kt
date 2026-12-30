package com.shahaabapps.shield.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.shahaabapps.core.common.Diag
import com.shahaabapps.core.model.TrackingMode

/**
 * The fused-location subscription behind [GeofenceSyncService]: the parent-chosen
 * tracking mode, adaptive dense / light sampling while moving / settled, and
 * one-off fresh fixes. Every fix goes to [publisher].
 */
internal class LocationSampler(
    private val context: Context,
    private val publisher: LocationPublisher,
    private val status: LocationStatusRecorder,
) {
    private val fusedClient by lazy { LocationServices.getFusedLocationProviderClient(context) }
    private var locationCallback: LocationCallback? = null

    // Parent-chosen tracking accuracy + adaptive-sampling state.
    @Volatile
    private var trackingMode: TrackingMode = TrackingMode.DEFAULT
    @Volatile
    private var denseActive = false
    @Volatile
    private var lastMovementMillis = 0L

    private fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
        return fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED
    }

    /** Parent-chosen tracking accuracy changed: re-tune sampling. */
    fun setTrackingMode(mode: TrackingMode) {
        trackingMode = mode
        applyLocationRequest(desiredDense(System.currentTimeMillis()))
    }

    /** Parent pull-to-refresh: publish a fresh high-accuracy fix. */
    @SuppressLint("MissingPermission")
    fun publishFreshFix(childId: String) {
        if (!hasLocationPermission()) {
            Diag.warn("location", "fresh fix: no location permission")
            return
        }
        runCatching {
            // Ask for a new fix, never the rough one the phone already holds: that one is
            // dropped as too inaccurate and the parent would see nothing.
            val request = CurrentLocationRequest.Builder()
                .setPriority(Priority.PRIORITY_HIGH_ACCURACY)
                .setMaxUpdateAgeMillis(0)
                .setDurationMillis(FRESH_FIX_WAIT_MS)
                .build()
            fusedClient.getCurrentLocation(request, null)
                .addOnSuccessListener { loc ->
                    if (loc == null) Diag.warn("location", "fresh fix: none available") else publisher.publish(childId, loc)
                }
                .addOnFailureListener { Diag.warn("location", "fresh fix failed", it) }
        }
    }

    @SuppressLint("MissingPermission")
    fun start(childId: String) {
        if (!hasLocationPermission()) {
            status.state = "no_permission"
            status.record(childId, force = true)
            return
        }

        // Reset the jitter filter so the first fresh fix is trusted (no line drawn
        // from a stale position left over from a previous run).
        publisher.reset()

        // Publish the last-known location right away so the parent sees something
        // immediately (location callbacks only fire on a *new* computed fix).
        runCatching {
            fusedClient.lastLocation.addOnSuccessListener { loc -> loc?.let { publisher.publish(childId, it) } }
        }
        // Also actively request a fresh fix once, in case there is no cached one.
        runCatching {
            fusedClient.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null)
                .addOnSuccessListener { loc -> loc?.let { publisher.publish(childId, it) } }
        }

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val loc = result.lastLocation ?: return
                val now = System.currentTimeMillis()
                // Movement detection drives adaptive accuracy: speed, or a jump
                // beyond the move gate from the last trusted position.
                val moving = (loc.hasSpeed() && loc.speed > LocationPublisher.MOVING_SPEED_MPS) ||
                    (publisher.accepted?.let { it.distanceTo(loc) > MOVE_DISTANCE_METERS } ?: false)
                if (moving) lastMovementMillis = now
                val wantDense = desiredDense(now)
                if (wantDense != denseActive) applyLocationRequest(wantDense)
                publisher.publish(childId, loc)
            }
        }
        locationCallback = callback
        applyLocationRequest(desiredDense(System.currentTimeMillis()))
        status.state = "tracking"
        status.record(childId, force = true)
    }

    /** Stops location updates (the service is going away). */
    fun stop() {
        locationCallback?.let { runCatching { fusedClient.removeLocationUpdates(it) } }
    }

    /** Whether dense/high-accuracy sampling should be active right now. */
    private fun desiredDense(now: Long): Boolean = desiredDense(trackingMode, now, lastMovementMillis)

    private fun buildLocationRequest(dense: Boolean): LocationRequest =
        if (dense) {
            // High accuracy, frequent, no move gate → the trail hugs the route.
            LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, DENSE_INTERVAL_MS)
                .setMinUpdateIntervalMillis(DENSE_FASTEST_MS)
                .setMinUpdateDistanceMeters(0f)
                .build()
        } else {
            // Balanced + move-gated → light on battery while stationary.
            LocationRequest.Builder(Priority.PRIORITY_BALANCED_POWER_ACCURACY, LOCATION_INTERVAL_MS)
                .setMinUpdateIntervalMillis(LOCATION_FASTEST_MS)
                .setMinUpdateDistanceMeters(MOVE_DISTANCE_METERS)
                .build()
        }

    @SuppressLint("MissingPermission")
    private fun applyLocationRequest(dense: Boolean) {
        val cb = locationCallback ?: return
        denseActive = dense
        runCatching { fusedClient.removeLocationUpdates(cb) }
        runCatching { fusedClient.requestLocationUpdates(buildLocationRequest(dense), cb, Looper.getMainLooper()) }
    }

    companion object {
        private const val LOCATION_INTERVAL_MS = 60_000L
        private const val LOCATION_FASTEST_MS = 30_000L

        // Only report location after moving this far — the move-only optimization.
        private const val MOVE_DISTANCE_METERS = 40f

        // Adaptive high-accuracy sampling while moving (dense), vs balanced when still.
        private const val DENSE_INTERVAL_MS = 8_000L
        private const val DENSE_FASTEST_MS = 4_000L
        const val STILL_TIMEOUT_MS = 2 * 60_000L // drop to light after this with no movement

        // How long a parent's refresh waits for a new fix before giving up.
        private const val FRESH_FIX_WAIT_MS = 30_000L

        /** Whether dense sampling fits [mode] at [now], with the last movement at [lastMovementMillis]. */
        fun desiredDense(mode: TrackingMode, now: Long, lastMovementMillis: Long): Boolean = when (mode) {
            TrackingMode.SAVER -> false
            TrackingMode.HIGH -> true
            // Adaptive: dense while moving (and briefly after), light when settled.
            TrackingMode.ADAPTIVE -> (now - lastMovementMillis) < STILL_TIMEOUT_MS
        }
    }
}

/**
 * Which parent "fresh location" requests (nonces, in trusted-clock ms) to honour:
 * never the one already there when watching starts (a replay on restart), then
 * only newer ones made within [FRESH_REQUEST_MS].
 */
internal class FreshRequestGate {
    private var lastNonce = 0L
    private var firstEmit = true

    fun accept(nonce: Long, now: Long): Boolean {
        val recent = now - nonce < FRESH_REQUEST_MS
        if (firstEmit) {
            firstEmit = false
            lastNonce = nonce
            return false
        }
        if (nonce > lastNonce && recent) {
            lastNonce = nonce
            return true
        }
        return false
    }

    companion object {
        // Only honour a fresh-location request this recent (avoids replay on restart).
        const val FRESH_REQUEST_MS = 2 * 60_000L
    }
}
