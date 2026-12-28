package com.shahaabapps.shield.location

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import com.shahaabapps.core.common.Diag
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.firebase.child.ChildRepository
import com.shahaabapps.core.firebase.device.DeviceRepository
import com.shahaabapps.core.firebase.e2ee.E2eeManager
import com.shahaabapps.core.firebase.geofence.GeofenceRepository
import com.shahaabapps.core.firebase.tracking.TrackingRepository
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.MILLIS_PER_SECOND
import com.shahaabapps.shield.MainActivity
import com.shahaabapps.shield.R
import com.shahaabapps.shield.data.PendingTrailDao
import com.shahaabapps.shield.enforcement.ChildPermissions
import com.shahaabapps.shield.enforcement.PhoneLocks
import com.shahaabapps.shield.enforcement.ProtectionLocalStore
import com.shahaabapps.shield.enforcement.ProtectionReminder
import com.shahaabapps.shield.enforcement.TrustedClock
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Foreground service that keeps the child's geofences registered, publishes the
 * device's live location to the parent, and plays the "ring device" alarm.
 *
 * Location sampling is tuned by [LocationSampler]; fixes are filtered and
 * published by [LocationPublisher]; geofence enter/exit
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

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var started = false
    private var lastRingNonce: String? = null

    /** When one of Shield's tasks was last removed from recents (0 = never). */
    @Volatile private var taskRemovedAt = 0L
    private val status by lazy { LocationStatusRecorder(scope, deviceRepository) }
    private val geofences by lazy { GeofenceTransitionChecker(this, scope, geofenceRepository) }
    private val publisher by lazy { LocationPublisher(this, scope, deviceRepository, pendingTrailDao, status, geofences) }
    private val samplerLazy = lazy { LocationSampler(this, publisher, status) }
    private val sampler by samplerLazy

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
        runCatching { startForegroundCompat() }.onFailure { t ->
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
        startKeySync(childId)
        startGeofenceSync(childId)
        startRingSync(childId)
        // Presence heartbeat: keep lastSeen fresh so the parent shows "Online",
        // and report battery level, charging state and recent drain rate.
        scope.launch {
            while (true) {
                heartbeat(childId)
                delay(HEARTBEAT_MS)
            }
        }
        startParentRequests(childId)
        sampler.start(childId)
        // Register the periodic backstop so location keeps flowing even if this
        // foreground service is later killed by the OS.
        runCatching { LocationSyncWorker.schedule(this) }
        // Backstop that uploads any buffered breadcrumbs when the network returns.
        runCatching { LocationFlushWorker.schedulePeriodic(this) }
    }

    /**
     * Establish E2EE readiness in this (possibly Activity-less) process so that
     * location/trail writes here are encrypted once every parent is wrapped.
     */
    private fun startKeySync(childId: String) {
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
    }

    private fun startGeofenceSync(childId: String) {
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
    }

    private fun startRingSync(childId: String) {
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
    }

    /** Unlinking, on-demand fixes and the tracking accuracy the parent chose. */
    private fun startParentRequests(childId: String) {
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
            val gate = FreshRequestGate()
            deviceRepository.observeLocationRequests(childId)
                .retryWhen { _, attempt ->
                    delay(minOf(LISTEN_RETRY_MS shl attempt.coerceAtMost(LISTEN_RETRY_DOUBLINGS).toInt(), LISTEN_RETRY_MAX_MS))
                    true
                }
                .collectLatest { nonce ->
                    val now = TrustedClock.now()
                    if (gate.accept(nonce, now)) {
                        Diag.info("location", "locate request answered age=${(now - nonce) / MILLIS_PER_SECOND}s")
                        sampler.publishFreshFix(childId)
                    } else if (nonce > 0) {
                        Diag.info("location", "locate request skipped age=${(now - nonce) / MILLIS_PER_SECOND}s")
                    }
                }
        }
        // Parent-chosen tracking accuracy — re-tune sampling when it changes.
        scope.launch {
            trackingRepository.observe(childId).collectLatest { mode -> sampler.setTrackingMode(mode) }
        }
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

    private fun startForegroundCompat() {
        val channelId = "geofence_sync"
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(channelId) == null) {
            manager.createNotificationChannel(
                NotificationChannel(channelId, str(R.string.k_supervision), NotificationManager.IMPORTANCE_LOW),
            )
        }
        // Always shown while a parent supervises this phone, so whoever holds it
        // knows (it also keeps the service running). Opens Shield.
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification: Notification = Notification.Builder(this, channelId)
            .setContentTitle(SUPERVISED_TITLE)
            .setContentText(SUPERVISED_TEXT)
            .setStyle(Notification.BigTextStyle().bigText(SUPERVISED_DETAIL))
            .setSmallIcon(R.drawable.ic_notification)
            .setContentIntent(open)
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
        if (samplerLazy.isInitialized()) sampler.stop()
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

        const val SUPERVISED_TITLE = "This phone is supervised"
        const val SUPERVISED_TEXT = "A parent can see its location and app use"
        const val SUPERVISED_DETAIL = "A parent can see this phone's location, which apps are used and for how long, " +
            "and can block apps, set limits and ask for a picture of the screen. Open Okiddo Kids to see your rules."

        // Presence heartbeat interval.
        private const val HEARTBEAT_MS = 2 * 60_000L

        // Listening again for locate requests after an error: 5 s, doubling, up to 2 min.
        private const val LISTEN_RETRY_MS = 5_000L
        private const val LISTEN_RETRY_MAX_MS = 2 * 60_000L
        private const val LISTEN_RETRY_DOUBLINGS = 4L

        const val ACTION_RING_SNOOZE = "com.shahaabapps.shield.action.RING_SNOOZE"
        const val ACTION_RING_DISMISS = "com.shahaabapps.shield.action.RING_DISMISS"
        const val ACTION_RING_RESUME = "com.shahaabapps.shield.action.RING_RESUME"

        fun start(context: Context) {
            val intent = Intent(context, GeofenceSyncService::class.java)
            // Starting a foreground service can throw (e.g. background-start
            // restrictions on Android 12+); never let that crash the app.
            runCatching { context.startForegroundService(intent) }
        }
    }
}
