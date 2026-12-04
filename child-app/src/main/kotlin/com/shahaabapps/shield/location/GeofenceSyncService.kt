package com.shahaabapps.shield.location

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.shahaabapps.core.common.Diag
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.firebase.child.ChildRepository
import com.shahaabapps.core.firebase.device.DeviceRepository
import com.shahaabapps.core.firebase.e2ee.E2eeManager
import com.shahaabapps.core.firebase.geofence.GeofenceRepository
import com.shahaabapps.core.firebase.tracking.TrackingRepository
import com.shahaabapps.core.model.TrackingMode
import com.shahaabapps.shield.data.PendingTrailDao
import com.shahaabapps.shield.enforcement.ChildPermissions
import com.shahaabapps.shield.enforcement.PhoneLocks
import com.shahaabapps.shield.enforcement.ProtectionLocalStore
import com.shahaabapps.shield.enforcement.ProtectionReminder
import com.shahaabapps.shield.enforcement.TrustedClock
import com.shahaabapps.shield.install.ApkInstallGuard
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Foreground service that keeps the child's geofences registered, publishes the
 * device's live location to the parent, and plays the "ring device" alarm.
 *
 * Fixes are filtered and published by [LocationPublisher]; geofence enter/exit
 * is checked by [GeofenceTransitionChecker]; the heartbeat's battery estimate
 * and permission diagnostics come from [BatteryDrainEstimator] and
 * [PermissionChangeLog].
 */
@AndroidEntryPoint
class GeofenceSyncService : Service() {

    @Inject lateinit var geofenceRepository: GeofenceRepository
    @Inject lateinit var deviceRepository: DeviceRepository
    @Inject lateinit var authRepository: AuthRepository
    @Inject lateinit var childRepository: ChildRepository
    @Inject lateinit var registrar: GeofenceRegistrar
    @Inject lateinit var ringController: RingController
    @Inject lateinit var pendingTrailDao: PendingTrailDao
    @Inject lateinit var trackingRepository: TrackingRepository
    @Inject lateinit var e2eeManager: E2eeManager
    @Inject lateinit var phoneLocks: PhoneLocks

    private var apkInstallGuard: ApkInstallGuard? = null

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val fusedClient by lazy { LocationServices.getFusedLocationProviderClient(this) }
    private var locationCallback: LocationCallback? = null
    private var started = false
    private var lastRingNonce: String? = null

    /** When one of Shield's tasks was last removed from recents (0 = never). */
    @Volatile private var taskRemovedAt = 0L
    private val status by lazy { LocationStatusRecorder(scope, deviceRepository) }
    private val geofences by lazy { GeofenceTransitionChecker(this, scope, geofenceRepository) }
    private val publisher by lazy { LocationPublisher(this, scope, deviceRepository, pendingTrailDao, status, geofences) }

    // Parent-chosen tracking accuracy + adaptive-sampling state.
    @Volatile
    private var trackingMode: TrackingMode = TrackingMode.DEFAULT
    @Volatile
    private var denseActive = false
    @Volatile
    private var lastMovementMillis = 0L

    private val battery by lazy { BatteryReadings(this) }
    private val drain = BatteryDrainEstimator()
    private val batteryTracker by lazy { BatteryStatsTracker(applicationContext) }
    private val permissionLog = PermissionChangeLog()

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Diag.info("service", "location service start")
        // Ring actions first: they don't need the foreground service, and Android
        // may refuse it from the background (then the alarm used to keep ringing).
        val ringAction = when (intent?.action) {
            ACTION_RING_SNOOZE -> { ringController.snooze(); true }
            ACTION_RING_RESUME -> { ringController.start(ringController.lastMessage()); true }
            ACTION_RING_DISMISS -> { ringController.dismiss(); true }
            else -> false
        }
        try {
            startForegroundCompat()
        } catch (t: Throwable) {
            Diag.warn("service", "location service couldn't start in the foreground", t)
            // Only give up when it isn't already running: a ring action on a live
            // service must not stop location sync.
            if (!started) stopSelf()
            return if (started) START_STICKY else START_NOT_STICKY
        }
        if (!ringAction) startSyncing()
        return START_STICKY
    }

    private fun startSyncing() {
        if (started) return
        started = true
        val childId = authRepository.currentUserIdOrNull() ?: return
        // Watch downloaded APKs and quarantine ones the parent's sideload policy blocks.
        apkInstallGuard = ApkInstallGuard(
            this, scope, phoneLocks, authRepository,
        ).also { it.start() }
        // Establish E2EE readiness in this (possibly Activity-less) process so that
        // location/trail writes here are encrypted once every parent is wrapped.
        scope.launch {
            // Run on each snapshot (not debounced) so a parent that publishes its
            // key after being linked is wrapped on the next heartbeat; E2eeManager
            // keeps repeat calls near-free.
            childRepository.observeChild(childId)
                .map { it?.linkedParents ?: emptyList() }
                .collect { parents -> runCatching { e2eeManager.syncChildKeys(childId, parents) } }
        }
        scope.launch {
            // A reader that can't decrypt asks us to re-wrap now — honor it immediately
            // instead of waiting for the periodic sync.
            e2eeManager.resyncRequests(childId).collect { uids ->
                uids.forEach { parentUid -> runCatching { e2eeManager.honorResync(childId, parentUid) } }
            }
        }
        scope.launch {
            geofenceRepository.observeGeofences(childId).collectLatest { list ->
                geofences.activeGeofences = list
                // Cache decrypted centres/radii locally so the OS geofence receiver
                // can verify a platform transition against the real geometry.
                runCatching {
                    GeofenceGeoCache.save(
                        this@GeofenceSyncService,
                        list.filter { it.id.isNotBlank() }.map {
                            Triple(it.id, it.latitude to it.longitude, it.radiusMeters.toDouble())
                        },
                    )
                }
                runCatching { registrar.register(list) }
            }
        }
        scope.launch {
            deviceRepository.observeRing(childId).collectLatest { ring ->
                when {
                    ring == null || !ring.active -> ringController.stop()
                    ring.nonce != lastRingNonce -> {
                        lastRingNonce = ring.nonce
                        ringController.start(ring.message)
                    }
                }
            }
        }
        // Presence heartbeat: keep lastSeen fresh so the parent shows "Online",
        // and report battery level, charging state and recent drain rate.
        scope.launch {
            while (true) {
                heartbeat(childId)
                delay(HEARTBEAT_MS)
            }
        }
        // Stop everything if the device is unlinked (no longer supervised).
        scope.launch {
            childRepository.observeChild(childId).collectLatest { child ->
                if (child != null && !child.isLinked) {
                    runCatching { registrar.register(emptyList()) }
                    stopSelf()
                }
            }
        }
        // Parent pull-to-refresh: publish a fresh high-accuracy fix on demand.
        scope.launch {
            var lastLocationNonce = 0L
            var firstEmit = true
            deviceRepository.observeLocationRequests(childId).collectLatest { nonce ->
                val recent = TrustedClock.now() - nonce < FRESH_REQUEST_MS
                if (firstEmit) {
                    firstEmit = false
                    lastLocationNonce = nonce
                    return@collectLatest
                }
                if (nonce > lastLocationNonce && recent) {
                    lastLocationNonce = nonce
                    publishFreshFix(childId)
                }
            }
        }
        // Parent-chosen tracking accuracy — re-tune sampling when it changes.
        scope.launch {
            trackingRepository.observe(childId).collectLatest { mode ->
                trackingMode = mode
                applyLocationRequest(desiredDense(System.currentTimeMillis()))
            }
        }
        startLocationUpdates(childId)
        // Register the periodic backstop so location keeps flowing even if this
        // foreground service is later killed by the OS.
        runCatching { LocationSyncWorker.schedule(this) }
        // Backstop that uploads any buffered breadcrumbs when the network returns.
        runCatching { LocationFlushWorker.schedulePeriodic(this) }
    }

    /** One heartbeat: battery, permissions and protection reminder, then the writes. */
    private suspend fun heartbeat(childId: String) {
        val pct = battery.percent()
        val charging = battery.isPlugged()
        val now = System.currentTimeMillis()
        drain.sample(pct, charging, now, battery::chargeCounterUah)
        // Record battery stats locally (persisted) every cycle — this must
        // run even when offline, so charge sessions and hourly samples are
        // captured and then uploaded on reconnect.
        val stats = runCatching { batteryTracker.record(pct, charging, now, battery.tempTenths()) }.getOrNull()
        runCatching { TrustedClock.syncIfStale() }
        val perms = ChildPermissions.snapshot(this@GeofenceSyncService)
        permissionLog.log(perms, pct, charging)
        ProtectionReminder.update(
            this@GeofenceSyncService,
            // Quiet while protection is off, or during a parent's PIN removal window.
            adminActive = perms.adminActive ||
                !ProtectionLocalStore.isBlocked(this@GeofenceSyncService) ||
                ProtectionLocalStore.isUnlocked(this@GeofenceSyncService),
        )
        val drainPerHour = drain.drainPerHour
        // Fire-and-forget the network writes so the sampling loop keeps its
        // 2-min cadence even offline (the writes queue in Firestore's offline
        // cache and sync on reconnect) instead of blocking on await().
        val tempTenths = battery.tempTenths()
        scope.launch {
            runCatching { childRepository.heartbeat(childId, Build.MODEL, pct, charging, drainPerHour, tempTenths) }
            runCatching { childRepository.updatePermissions(childId, perms) }
            if (stats != null) runCatching { childRepository.updateBatteryStats(childId, stats) }
        }
        // Keep the location diagnostic fresh so the parent can tell the
        // service is alive; if it goes stale, the service has stopped.
        status.record(childId, force = true)
    }

    @SuppressLint("MissingPermission")
    private fun publishFreshFix(childId: String) {
        val fine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
        if (fine != PackageManager.PERMISSION_GRANTED && coarse != PackageManager.PERMISSION_GRANTED) return
        runCatching {
            fusedClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                .addOnSuccessListener { loc -> loc?.let { publisher.publish(childId, it) } }
        }
    }

    @SuppressLint("MissingPermission")
    private fun startLocationUpdates(childId: String) {
        val fine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
        if (fine != PackageManager.PERMISSION_GRANTED && coarse != PackageManager.PERMISSION_GRANTED) {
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

    /** Whether dense/high-accuracy sampling should be active right now. */
    private fun desiredDense(now: Long): Boolean = when (trackingMode) {
        TrackingMode.SAVER -> false
        TrackingMode.HIGH -> true
        // Adaptive: dense while moving (and briefly after), light when settled.
        TrackingMode.ADAPTIVE -> (now - lastMovementMillis) < STILL_TIMEOUT_MS
    }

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

    private fun startForegroundCompat() {
        val channelId = "geofence_sync"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(channelId) == null) {
                manager.createNotificationChannel(
                    NotificationChannel(channelId, "Location protection", NotificationManager.IMPORTANCE_LOW),
                )
            }
        }
        val notification: Notification = Notification.Builder(this, channelId)
            .setContentTitle("Shield is active")
            .setContentText("Keeping your family's places up to date")
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onTaskRemoved(rootIntent: Intent?) {
        // A task of Shield's left recents. That's also the block and ring screens
        // closing themselves, so it isn't "swiped away" by itself: only note the
        // time, and name it the cause if the service stops right after.
        taskRemovedAt = SystemClock.elapsedRealtime()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        Diag.warn("service", "location service destroyed")
        super.onDestroy()
        locationCallback?.let { runCatching { fusedClient.removeLocationUpdates(it) } }
        apkInstallGuard?.stop()
        // Best-effort final status on a detached scope (the service scope is about
        // to be cancelled). If the process is killed outright this won't land — the
        // parent then infers "stopped" from the diagnostic going stale.
        authRepository.currentUserIdOrNull()?.let { childId ->
            val swiped = taskRemovedAt != 0L &&
                SystemClock.elapsedRealtime() - taskRemovedAt < SWIPE_STOP_WINDOW_MS
            val snap = status.snapshot().copy(state = if (swiped) "stopped_app_removed" else "stopped")
            CoroutineScope(Dispatchers.IO).launch {
                runCatching { deviceRepository.updateLocationStatus(childId, snap) }
            }
        }
        scope.cancel()
    }

    companion object {
        /** A stop this soon after a task left recents counts as "swiped away". */
        private const val SWIPE_STOP_WINDOW_MS = 10_000L
        private const val NOTIFICATION_ID = 42
        private const val LOCATION_INTERVAL_MS = 60_000L
        private const val LOCATION_FASTEST_MS = 30_000L

        // Only honour a fresh-location request this recent (avoids replay on restart).
        private const val FRESH_REQUEST_MS = 2 * 60_000L

        // Only report location after moving this far — the move-only optimization.
        private const val MOVE_DISTANCE_METERS = 40f

        // Adaptive high-accuracy sampling while moving (dense), vs balanced when still.
        private const val DENSE_INTERVAL_MS = 8_000L
        private const val DENSE_FASTEST_MS = 4_000L
        private const val STILL_TIMEOUT_MS = 2 * 60_000L // drop to light after this with no movement

        // Presence heartbeat interval.
        private const val HEARTBEAT_MS = 2 * 60_000L

        const val ACTION_RING_SNOOZE = "com.shahaabapps.shield.action.RING_SNOOZE"
        const val ACTION_RING_DISMISS = "com.shahaabapps.shield.action.RING_DISMISS"
        const val ACTION_RING_RESUME = "com.shahaabapps.shield.action.RING_RESUME"

        fun start(context: Context) {
            val intent = Intent(context, GeofenceSyncService::class.java)
            // Starting a foreground service can throw (e.g. background-start
            // restrictions on Android 12+); never let that crash the app.
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }
    }
}
