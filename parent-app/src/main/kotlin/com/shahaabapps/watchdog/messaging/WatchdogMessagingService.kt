package com.shahaabapps.watchdog.messaging

import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.firebase.blockattempt.BlockAttemptRepository
import com.shahaabapps.core.firebase.geofence.GeofenceNameCache
import com.shahaabapps.core.firebase.geofence.GeofenceRepository
import com.shahaabapps.core.firebase.messaging.MessagingTokenRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject
import android.graphics.BitmapFactory
import android.util.Base64
import com.shahaabapps.core.common.Diag
import com.shahaabapps.core.firebase.child.KidDirectory
import com.shahaabapps.core.firebase.rules.AppRulesRepository
import com.shahaabapps.core.model.RequestKind
import com.shahaabapps.watchdog.widget.WidgetRefreshWorker
import kotlinx.coroutines.withTimeoutOrNull

/** Receives geofence, request and blocked-app pushes and keeps the parent's FCM token in Firestore. */
@AndroidEntryPoint
class WatchdogMessagingService : FirebaseMessagingService() {

    @Inject lateinit var tokenRepository: MessagingTokenRepository
    @Inject lateinit var authRepository: AuthRepository
    @Inject lateinit var kidDirectory: KidDirectory
    @Inject lateinit var geofenceRepository: GeofenceRepository
    @Inject lateinit var blockAttemptRepository: BlockAttemptRepository
    @Inject lateinit var appRulesRepository: AppRulesRepository

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        val uid = authRepository.currentUserIdOrNull() ?: return
        scope.launch { tokenRepository.registerToken(uid, token) }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        Diag.info("push", "received type=${message.data["type"] ?: "notification"}")
        // Geofence alerts arrive data-only and content-free: the place name is
        // E2E-encrypted, so decrypt the event on-device, then post the notification.
        if (message.data["type"] == "geofence") {
            handleGeofencePush(message.data)
            return
        }
        // A child's "ask" (unlock an app, more time…): post an interactive
        // notification with Approve / Not now buttons that deep-link into the app.
        // An ask was answered or withdrawn somewhere else (the other parent,
        // another phone, a notification button, the child): clear it here too.
        if (message.data["type"] == "requestDone") {
            message.data["requestId"]?.ifBlank { null }?.let {
                RequestNotices.answered(this, it, message.data["childId"], message.data["appPackage"])
            }
            return
        }
        // A new app on a child's phone: shown here (tagged) so a review can clear it.
        if (message.data["type"] == "newApp") {
            val childId = message.data["childId"]?.ifBlank { null } ?: return
            val pkg = validPackageOrNull(message.data["package"]) ?: return
            WatchdogNotifications.showNewAppNotification(
                this, childId, pkg,
                message.data["title"]?.ifBlank { null } ?: "New app on your child's phone",
                message.data["body"]?.ifBlank { null } ?: "Tap to review it.",
            )
            WidgetRefreshWorker.refreshNow(this)
            return
        }
        if (message.data["type"] == "newAppDone") {
            val childId = message.data["childId"]?.ifBlank { null } ?: return
            val pkg = message.data["package"]?.ifBlank { null } ?: return
            RequestNotices.newAppReviewed(this, childId, pkg)
            return
        }
        if (message.data["type"] == "request") {
            // A child with several phones: say which phone asked, when it's known.
            val phone = message.data["childId"]?.let { kidDirectory.labelOf(it) }.orEmpty()
                .takeIf { message.data["multiPhone"] == "1" }.orEmpty()
            handleRequestPush(message.data, phone)
            RequestNotices.arrived(this, message.data)
            WidgetRefreshWorker.refreshNow(this)
            return
        }
        // The child tried a blocked app: also data-only and content-free (which
        // app is E2E-encrypted), so decrypt the attempt on-device like geofences.
        if (message.data["type"] == "blockAttempt") {
            handleBlockAttemptPush(message.data)
            return
        }
        // The child added a restriction in Shield (what it is stays sealed).
        if (message.data["type"] == "childLock") {
            val childId = message.data["childId"]?.ifBlank { null } ?: return
            val title = message.data["title"]?.ifBlank { null } ?: "A restriction was added"
            val body = message.data["body"]?.ifBlank { null } ?: "Tap to see it. Only you can remove it."
            WatchdogNotifications.showChildLockNotification(this, childId, title, body)
            return
        }
        // Anything else (a new app, a place alert…) may change what the widgets show.
        WidgetRefreshWorker.refreshNow(this)
        // Foreground messages (and other data-only messages) land here; post manually.
        val notif = message.notification
        val title = notif?.title ?: message.data["title"] ?: "Watch Dog"
        val body = notif?.body ?: message.data["body"] ?: return
        WatchdogNotifications.showNotification(this, title, body)
    }

    private fun handleRequestPush(data: Map<String, String>, phone: String) {
        val childId = data["childId"]?.ifBlank { null } ?: return
        val requestId = data["requestId"]?.ifBlank { null } ?: return
        val appPackage = validPackageOrNull(data["appPackage"])
        val kind = runCatching { RequestKind.valueOf(data["kind"].orEmpty()) }.getOrNull()
        val (title, body) = requestPushText(data, phone)
        if (kind == RequestKind.LIFT_HOURS && appPackage != null) {
            // Opens the app's rule sheet, where the hours are, with Remove / Keep.
            WatchdogNotifications.showLiftHoursNotification(this, childId, appPackage, requestId, title, body)
        } else {
            WatchdogNotifications.showRequestNotification(this, childId, requestId, title, body)
        }
        if (appPackage != null) addAppIcon(childId, requestId, appPackage)
    }

    /**
     * Puts the app's icon on the ask's notification once it's known (the child's
     * app list is read and decrypted after the notification is already up).
     * Skipped when the ask was answered meanwhile.
     */
    private fun addAppIcon(childId: String, requestId: String, appPackage: String) {
        scope.launch {
            val icon = withTimeoutOrNull(8_000L) {
                appRulesRepository.observeInstalledApps(childId).first { it.isNotEmpty() }
                    .firstOrNull { it.packageName == appPackage }?.icon
            } ?: return@launch
            val bitmap = runCatching {
                val bytes = Base64.decode(icon, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }.getOrNull() ?: return@launch
            val manager = getSystemService(NotificationManager::class.java) ?: return@launch
            val posted = runCatching { manager.activeNotifications }.getOrNull()
                ?.firstOrNull { it.id == requestId.hashCode() && it.tag == null } ?: return@launch
            val updated = NotificationCompat.Builder(this@WatchdogMessagingService, posted.notification)
                .setLargeIcon(bitmap)
                .setOnlyAlertOnce(true)
                .build()
            runCatching { NotificationManagerCompat.from(this@WatchdogMessagingService).notify(requestId.hashCode(), updated) }
        }
    }

    private fun handleGeofencePush(data: Map<String, String>) {
        val childId = data["childId"] ?: return
        val eventId = data["eventId"] ?: return
        val childName = data["childName"]?.ifBlank { null } ?: "Your child"
        val left = data["transition"] == "EXIT"
        scope.launch {
            val event = runCatching { geofenceRepository.getEvent(childId, eventId) }.getOrNull()
            val gid = (event?.geofenceId ?: data["geofenceId"])?.ifBlank { null }
            // Place names are E2E-encrypted and a cold push process can't always
            // decrypt them. Resolve the name in order of reliability:
            //  1) the on-device name cache (written when the app last decrypted it),
            //  2) the event's own (decrypted) name,
            //  3) a live lookup of the saved places by id,
            // then fall back to generic text.
            val place = gid?.let { GeofenceNameCache.get(this@WatchdogMessagingService, childId, it) }
                ?: event?.geofenceName?.ifBlank { null }
                ?: gid?.let { id ->
                    runCatching {
                        geofenceRepository.observeGeofences(childId).first()
                            .firstOrNull { it.id == id }?.name?.ifBlank { null }
                    }.getOrNull()
                }
                ?: "a saved place"
            val (title, body) = geofencePushText(childName, left, place)
            WatchdogNotifications.showNotification(this@WatchdogMessagingService, title, body)
        }
    }

    private fun handleBlockAttemptPush(data: Map<String, String>) {
        val childId = data["childId"]?.ifBlank { null } ?: return
        val eventId = data["eventId"]?.ifBlank { null } ?: return
        val childName = data["childName"]?.ifBlank { null } ?: "Your child"
        scope.launch {
            // getEvent warms the reader key first (a cold push process has none).
            val attempt = runCatching { blockAttemptRepository.getEvent(childId, eventId) }.getOrNull()
            val label = attempt?.label?.let(::cleanPushLabel)
            // The bell keeps a short history of these too ("Leo tried to open Chrome").
            BellLog.addAttempt(
                this@WatchdogMessagingService,
                BellLog.Attempt(
                    childId = childId,
                    appPackage = attempt?.packageName.orEmpty(),
                    label = label.orEmpty(),
                    reason = attempt?.let { blockReasonText(it.reason) }.orEmpty(),
                    atMillis = attempt?.atMillis?.takeIf { it > 0 } ?: System.currentTimeMillis(),
                    count = attempt?.count ?: 1,
                ),
            )
            if (attempt == null || label == null) {
                WatchdogNotifications.showBlockAttemptNotification(
                    this@WatchdogMessagingService, childId, null, eventId,
                    "$childName tried to open a blocked app", "Tap to see their app rules.",
                )
            } else {
                val (title, body) = blockAttemptPushText(childName, label, attempt.reason, attempt.count)
                WatchdogNotifications.showBlockAttemptNotification(
                    this@WatchdogMessagingService, childId, attempt.packageName.ifBlank { null }, eventId,
                    title, body,
                )
            }
            pruneOldAttempts(childId)
        }
    }

    /** Clears this child's attempts older than a week, at most once a day per child. */
    private suspend fun pruneOldAttempts(childId: String) {
        val prefs = getSharedPreferences("block_attempt_prune", MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (now - prefs.getLong(childId, 0L) < PRUNE_EVERY_MS) return
        prefs.edit().putLong(childId, now).apply()
        blockAttemptRepository.deleteOlderThan(childId, now - KEEP_ATTEMPTS_MS)
    }

    companion object {
        const val CHANNEL_ID = "geofence_alerts"
        const val REQUEST_CHANNEL_ID = "child_requests"
        const val BLOCKED_CHANNEL_ID = "blocked_apps"

        private const val KEEP_ATTEMPTS_MS = 7 * 24 * 60 * 60 * 1000L
        private const val PRUNE_EVERY_MS = 24 * 60 * 60 * 1000L

        // Intent extras read by MainActivity to deep-link into the right request.
        const val EXTRA_CHILD_ID = "deeplink_child_id"
        const val EXTRA_REQUEST_ID = "deeplink_request_id"
        const val EXTRA_ACTION = "deeplink_action"
        const val ACTION_VIEW = "VIEW"
        const val ACTION_APPROVE = "APPROVE"
        const val ACTION_REJECT = "REJECT"
        // A blocked-app alert: opens the child's Activity tab on that app's rule.
        const val ACTION_APP_RULES = "APP_RULES"
        const val EXTRA_APP_PACKAGE = "deeplink_app_package"
        // The map widget: opens the Map tab on that child.
        const val ACTION_OPEN_MAP = "OPEN_MAP"
        // The child added a restriction in Shield: opens "Added on the phone".
        const val ACTION_CHILD_LOCKS = "CHILD_LOCKS"

        fun ensureChannel(context: Context) = WatchdogNotifications.ensureChannel(context)

        /** Second line for an app updated from outside the Play Store despite the block. */
        const val UPDATED_OUTSIDE = "Updated from outside the Play Store (from a computer or another installer)"
    }
}
