package com.shahaabapps.watchdog.messaging

import android.app.NotificationManager
import android.content.Context
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.core.app.NotificationCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.shahaabapps.core.common.Diag
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.firebase.blockattempt.BlockAttemptRepository
import com.shahaabapps.core.firebase.child.KidDirectory
import com.shahaabapps.core.firebase.geofence.GeofenceNameCache
import com.shahaabapps.core.firebase.geofence.GeofenceRepository
import com.shahaabapps.core.firebase.messaging.MessagingTokenRepository
import com.shahaabapps.core.firebase.rules.AppRulesRepository
import com.shahaabapps.core.firebase.sites.SitesRepository
import com.shahaabapps.core.model.HomeMessageKind
import com.shahaabapps.core.model.RequestKind
import com.shahaabapps.core.model.SiteConcern
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.kids.deviceNameOf
import com.shahaabapps.watchdog.widget.WidgetRefreshWorker
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

/** Receives geofence, request and blocked-app pushes and keeps the parent's FCM token in Firestore. */

/** How long a one-off read may take: a failed read is retried, not answered, so it needs a limit. */
private const val ONE_READ_MS = 8_000L
@AndroidEntryPoint
class WatchdogMessagingService : FirebaseMessagingService() {

    @Inject lateinit var tokenRepository: MessagingTokenRepository
    @Inject lateinit var authRepository: AuthRepository
    @Inject lateinit var kidDirectory: KidDirectory
    @Inject lateinit var geofenceRepository: GeofenceRepository
    @Inject lateinit var blockAttemptRepository: BlockAttemptRepository
    @Inject lateinit var appRulesRepository: AppRulesRepository
    @Inject lateinit var sitesRepository: SitesRepository

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        val uid = authRepository.currentUserIdOrNull() ?: return
        scope.launch { tokenRepository.registerToken(uid, token) }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val data = message.data
        Diag.info("push", "received type=${data["type"] ?: "notification"}")
        when (data["type"]) {
            // Geofence alerts arrive data-only and content-free: the place name is
            // E2E-encrypted, so decrypt the event on-device, then post the notification.
            "geofence" -> handleGeofencePush(data)
            // A child's "ask" (unlock an app, more time…): post an interactive
            // notification with Approve / Not now buttons that deep-link into the app.
            "request" -> handleAskPush(data)
            // A message home, or "I need help" (which rings). The push carries only
            // which of the fixed messages it is; the words are written here.
            "message", "help" -> handleMessagePush(data)
            // An ask was answered or withdrawn somewhere else (the other parent,
            // another phone, a notification button, the child): clear it here too.
            "requestDone" -> handleAskDonePush(data)
            // A new app on a child's phone: shown here (tagged) so a review can clear it.
            "newApp" -> handleNewAppPush(data)
            "newAppDone" -> handleNewAppDonePush(data)
            // The child tried a blocked app: also data-only and content-free (which
            // app is E2E-encrypted), so decrypt the attempt on-device like geofences.
            "blockAttempt" -> handleBlockAttemptPush(data)
            // The child added a restriction in Shield (what it is stays sealed).
            "childLock" -> handleChildLockPush(data)
            // A browser on the child's PC opened a proxy/anonymiser: the host is
            // E2E-encrypted, so decrypt the alert on-device, then post it.
            "siteAlarm" -> handleSiteAlarmPush(data)
            else -> handleOtherPush(message)
        }
    }

    private fun handleAskPush(data: Map<String, String>) {
        // A child with several phones: say which phone asked, when it's known.
        val phone = data["childId"]?.let { deviceNameOf(kidDirectory.labelOf(it)) }.orEmpty()
            .takeIf { data["multiPhone"] == "1" }.orEmpty()
        handleRequestPush(data, phone)
        RequestNotices.arrived(this, data)
        WidgetRefreshWorker.refreshNow(this)
    }

    private fun handleAskDonePush(data: Map<String, String>) {
        data["requestId"]?.ifBlank { null }?.let {
            RequestNotices.answered(this, it, data["childId"], data["appPackage"])
        }
    }

    private fun handleNewAppPush(data: Map<String, String>) {
        val childId = data["childId"]?.ifBlank { null } ?: return
        val pkg = validPackageOrNull(data["package"]) ?: return
        // In this phone's language when the server sent the facts; else the server's words.
        val (title, body) = ServerWords.newApp(data) ?: Pair(
            data["title"]?.ifBlank { null } ?: str(R.string.p_new_app_on_your_childs_phone),
            data["body"]?.ifBlank { null } ?: str(R.string.p_tap_to_review_it),
        )
        WatchdogNotifications.showNewAppNotification(this, childId, pkg, title, body)
        WidgetRefreshWorker.refreshNow(this)
    }

    private fun handleNewAppDonePush(data: Map<String, String>) {
        val childId = data["childId"]?.ifBlank { null } ?: return
        val pkg = data["package"]?.ifBlank { null } ?: return
        RequestNotices.newAppReviewed(this, childId, pkg)
    }

    private fun handleChildLockPush(data: Map<String, String>) {
        val childId = data["childId"]?.ifBlank { null } ?: return
        val (title, body) = ServerWords.childLock(data) ?: Pair(
            data["title"]?.ifBlank { null } ?: str(R.string.p_a_restriction_was_added),
            data["body"]?.ifBlank { null } ?: str(R.string.p_tap_to_see_it_only_you_can_remove),
        )
        WatchdogNotifications.showChildLockNotification(this, childId, title, body)
    }

    private fun handleOtherPush(message: RemoteMessage) {
        // Anything else (a new app, a place alert…) may change what the widgets show.
        WidgetRefreshWorker.refreshNow(this)
        // "Leo stopped the ring" about a ring this phone stopped itself a moment ago: the parent knows.
        if (message.data["kind"] == OwnRingStops.KIND && OwnRingStops.memory.isOwn(System.currentTimeMillis())) return
        // Foreground messages (and other data-only messages) land here; post manually.
        val notif = message.notification
        // An alert the server names by kind is said in this phone's language; any other keeps the server's words.
        val (title, body) = ServerWords.alert(message.data) ?: Pair(
            notif?.title ?: message.data["title"] ?: str(R.string.p_okiddo),
            notif?.body ?: message.data["body"] ?: return,
        )
        WatchdogNotifications.showNotification(this, title, body)
    }

    private fun handleRequestPush(data: Map<String, String>, phone: String) {
        val childId = data["childId"]?.ifBlank { null } ?: return
        val requestId = data["requestId"]?.ifBlank { null } ?: return
        val appPackage = validPackageOrNull(data["appPackage"])
        val kind = runCatching { RequestKind.valueOf(data["kind"].orEmpty()) }.getOrNull()
        val (title, body) = requestPushText(data, phone)
        // The app is open and says the ask in its own banner: this one waits in the shade, without a sound.
        val quiet = InAppNotices.showing
        if (kind == RequestKind.LIFT_HOURS && appPackage != null) {
            // Opens the app's rule sheet, where the hours are, with Remove / Keep.
            WatchdogNotifications.showLiftHoursNotification(this, childId, appPackage, requestId, title, body, quiet)
        } else {
            WatchdogNotifications.showRequestNotification(this, childId, requestId, title, body, appPackage, quiet)
        }
        if (appPackage != null) {
            // Asked from the block screen: the "tried to open" alert just before is part of this ask.
            WatchdogNotifications.foldAttemptIntoAsk(this, childId, appPackage)
            addAppIcon(childId, requestId, appPackage)
        }
    }

    /**
     * Puts the app's icon on the ask's notification once it's known (the child's
     * app list is read and decrypted after the notification is already up).
     * Skipped when the ask was answered meanwhile.
     */
    private fun addAppIcon(childId: String, requestId: String, appPackage: String) {
        scope.launch {
            val icon = withTimeoutOrNull(ICON_WAIT_MS) {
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
            SafeNotify.show(this@WatchdogMessagingService, requestId.hashCode(), updated)
        }
    }

    private fun handleGeofencePush(data: Map<String, String>) {
        val childId = data["childId"] ?: return
        val eventId = data["eventId"] ?: return
        val childName = data["childName"]?.ifBlank { null } ?: str(R.string.p_your_child)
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
                        withTimeout(ONE_READ_MS) { geofenceRepository.observeGeofences(childId).first() }
                            .firstOrNull { it.id == id }?.name?.ifBlank { null }
                    }.getOrNull()
                }
                ?: str(R.string.p_a_saved_place)
            val (title, body) = geofencePushText(childName, left, place)
            WatchdogNotifications.showNotification(this@WatchdogMessagingService, title, body, quiet = InAppNotices.showing)
        }
    }

    private fun handleMessagePush(data: Map<String, String>) {
        val kind = runCatching { HomeMessageKind.valueOf(data["kind"].orEmpty()) }.getOrNull() ?: return
        val childName = data["childName"]?.ifBlank { null } ?: str(R.string.p_your_child)
        val (title, body) = homeMessagePush(childName, kind)
        if (kind == HomeMessageKind.HELP) {
            // Always rings, whether the app is open or not.
            WatchdogNotifications.showHelp(this, data["childId"].orEmpty(), title, body)
        } else {
            WatchdogNotifications.showNotification(this, title, body, quiet = InAppNotices.showing)
        }
    }

    private fun handleBlockAttemptPush(data: Map<String, String>) {
        val childId = data["childId"]?.ifBlank { null } ?: return
        val eventId = data["eventId"]?.ifBlank { null } ?: return
        val childName = data["childName"]?.ifBlank { null } ?: str(R.string.p_your_child)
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
            // An ask from the block screen that arrived first already says it all.
            val pkg = attempt?.packageName?.ifBlank { null }
            val asked = pkg != null && WatchdogNotifications.askJustPosted(this@WatchdogMessagingService, childId, pkg)
            // The app is open and says it in its own banner: this one waits in the shade, without a sound.
            val quiet = InAppNotices.showing
            when {
                asked -> Unit
                attempt == null || label == null -> WatchdogNotifications.showBlockAttemptNotification(
                    this@WatchdogMessagingService, childId, null, eventId,
                    str(R.string.p_x_tried_to_open_a_closed_app, childName), str(R.string.p_tap_to_see_their_app_rules),
                    quiet,
                )
                else -> {
                    val (title, body) = blockAttemptPushText(childName, label, attempt.reason, attempt.count)
                    WatchdogNotifications.showBlockAttemptNotification(
                        this@WatchdogMessagingService, childId, attempt.packageName.ifBlank { null }, eventId,
                        title, body, quiet,
                    )
                }
            }
            pruneOldAttempts(childId)
        }
    }

    private fun handleSiteAlarmPush(data: Map<String, String>) {
        val childId = data["childId"]?.ifBlank { null } ?: return
        val alertId = data["alertId"]?.ifBlank { null } ?: return
        val childName = data["childName"]?.ifBlank { null } ?: str(R.string.p_your_child)
        val kind = SiteConcern.of(data["kind"]) ?: return
        scope.launch {
            // getAlert warms the reader key first (a cold push process has none).
            val alert = runCatching { sitesRepository.getAlert(childId, alertId) }.getOrNull()
            val site = alert?.host?.let(::cleanPushLabel)
            val browser = alert?.browser?.let(::cleanPushLabel)
            val (title, body) = siteAlarmPushText(childName, alert?.concern ?: kind, site, browser)
            WatchdogNotifications.showSiteAlarmNotification(
                this@WatchdogMessagingService, childId, alertId, title, body, quiet = InAppNotices.showing,
            )
            pruneOldAlerts(childId)
        }
    }

    /** Clears this child's flagged-site alerts older than a week, at most once a day per child. */
    private suspend fun pruneOldAlerts(childId: String) {
        val prefs = getSharedPreferences("site_alert_prune", MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (now - prefs.getLong(childId, 0L) < PRUNE_EVERY_MS) return
        prefs.edit().putLong(childId, now).apply()
        sitesRepository.deleteAlertsOlderThan(childId, now - KEEP_ATTEMPTS_MS)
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

        /** How long an ask's notification waits for the app's icon. */
        private const val ICON_WAIT_MS = 8_000L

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
        // A flagged site on the child's computer: opens their Websites page.
        const val ACTION_WEBSITES = "WEBSITES"

        fun ensureChannel(context: Context) = WatchdogNotifications.ensureChannel(context)

        /** Second line for an app updated from outside the Play Store despite the block. */
        const val UPDATED_OUTSIDE = "Updated from outside the Play Store (from a computer or another installer)"
    }
}
