package com.shahaabapps.watchdog.messaging

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.shahaabapps.watchdog.MainActivity
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.messaging.WatchdogMessagingService.Companion.ACTION_APPROVE
import com.shahaabapps.watchdog.messaging.WatchdogMessagingService.Companion.ACTION_APP_RULES
import com.shahaabapps.watchdog.messaging.WatchdogMessagingService.Companion.ACTION_CHILD_LOCKS
import com.shahaabapps.watchdog.messaging.WatchdogMessagingService.Companion.ACTION_REJECT
import com.shahaabapps.watchdog.messaging.WatchdogMessagingService.Companion.ACTION_VIEW
import com.shahaabapps.watchdog.messaging.WatchdogMessagingService.Companion.BLOCKED_CHANNEL_ID
import com.shahaabapps.watchdog.messaging.WatchdogMessagingService.Companion.CHANNEL_ID
import com.shahaabapps.watchdog.messaging.WatchdogMessagingService.Companion.EXTRA_ACTION
import com.shahaabapps.watchdog.messaging.WatchdogMessagingService.Companion.EXTRA_APP_PACKAGE
import com.shahaabapps.watchdog.messaging.WatchdogMessagingService.Companion.EXTRA_CHILD_ID
import com.shahaabapps.watchdog.messaging.WatchdogMessagingService.Companion.EXTRA_REQUEST_ID
import com.shahaabapps.watchdog.messaging.WatchdogMessagingService.Companion.REQUEST_CHANNEL_ID

/** Channels and notification builders for the pushes [WatchdogMessagingService] receives. */
internal object WatchdogNotifications {

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "Place alerts",
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply { description = "Alerts when your child enters or leaves a saved place." },
            )
        }
        if (manager.getNotificationChannel(BLOCKED_CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(
                    BLOCKED_CHANNEL_ID,
                    "Blocked apps",
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply { description = "When your child tries to open a blocked app." },
            )
        }
    }

    /** New app awaiting review; a tap opens that app's rule for [childId]. */
    fun showNewAppNotification(context: Context, childId: String, appPackage: String, title: String, body: String) {
        ensureChannel(context)
        val intent = Intent(context, MainActivity::class.java)
            .setAction("newapp:$childId:$appPackage")
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(EXTRA_CHILD_ID, childId)
            .putExtra(EXTRA_ACTION, ACTION_APP_RULES)
            .putExtra(EXTRA_APP_PACKAGE, appPackage)
        val pending = PendingIntent.getActivity(
            context, intent.action.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pending)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(RequestNotices.newAppTag(childId, appPackage), 0, notification) }
    }

    /** "Added on the phone" alert; a tap opens that list for [childId]. */
    fun showChildLockNotification(context: Context, childId: String, title: String, body: String) {
        ensureChannel(context)
        val intent = Intent(context, MainActivity::class.java)
            .setAction("$ACTION_CHILD_LOCKS:$childId")
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(EXTRA_CHILD_ID, childId)
            .putExtra(EXTRA_ACTION, ACTION_CHILD_LOCKS)
        val pending = PendingIntent.getActivity(
            context,
            intent.action.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, BLOCKED_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(intent.action.hashCode(), notification) }
    }

    /** Blocked-app alert; a tap opens [childId]'s Activity tab on [appPackage]'s rule. */
    fun showBlockAttemptNotification(
        context: Context,
        childId: String,
        appPackage: String?,
        eventId: String,
        title: String,
        body: String,
    ) {
        ensureChannel(context)
        val intent = Intent(context, MainActivity::class.java)
            .setAction("$ACTION_APP_RULES:$childId:${appPackage.orEmpty()}") // distinct PendingIntent per app
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(EXTRA_CHILD_ID, childId)
            .putExtra(EXTRA_ACTION, ACTION_APP_RULES)
            .apply { if (appPackage != null) putExtra(EXTRA_APP_PACKAGE, appPackage) }
        val pending = PendingIntent.getActivity(
            context,
            intent.action.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, BLOCKED_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()
        // One notification per child and app: a later attempt replaces it.
        runCatching { NotificationManagerCompat.from(context).notify(blockedTag(childId, appPackage ?: eventId), 0, notification) }
    }

    /** The tag of the blocked-app alert for [childId] and [appPackage]. */
    fun blockedTag(childId: String, appPackage: String) = "blocked:$childId:$appPackage"

    /** How close an ask and a blocked attempt on the same app must be to count as one. */
    private const val FOLD_MS = 60_000L

    private fun activeNotifications(context: Context) =
        runCatching { context.getSystemService(NotificationManager::class.java)?.activeNotifications }
            .getOrNull().orEmpty()

    /**
     * An ask sent from the block screen right after an attempt on the same app:
     * the "tried to open" alert gives way to the ask, so the parent gets one
     * notification, not two.
     */
    fun foldAttemptIntoAsk(context: Context, childId: String, appPackage: String) {
        val tag = blockedTag(childId, appPackage)
        val now = System.currentTimeMillis()
        if (activeNotifications(context).any { it.tag == tag && now - it.postTime <= FOLD_MS }) {
            runCatching { NotificationManagerCompat.from(context).cancel(tag, 0) }
        }
    }

    /** True when an ask about [appPackage] from [childId] was posted under a minute ago (the attempt is part of it). */
    fun askJustPosted(context: Context, childId: String, appPackage: String): Boolean {
        val now = System.currentTimeMillis()
        return activeNotifications(context).any {
            it.notification.extras.getString(EXTRA_APP_PACKAGE) == appPackage &&
                it.notification.extras.getString(EXTRA_CHILD_ID) == childId &&
                now - it.postTime <= FOLD_MS
        }
    }

    /** Marks an ask's notification with the phone and app it's about, for [askJustPosted]. */
    private fun askExtras(childId: String, appPackage: String?) = Bundle().apply {
        putString(EXTRA_CHILD_ID, childId)
        if (appPackage != null) putString(EXTRA_APP_PACKAGE, appPackage)
    }

    /**
     * A "remove the set hours" ask: a tap opens [childId]'s Activity tab on
     * [appPackage]'s rule sheet, which shows the ask with Remove / Keep.
     */
    fun showLiftHoursNotification(
        context: Context,
        childId: String,
        appPackage: String,
        requestId: String,
        title: String,
        body: String,
    ) {
        ensureRequestChannel(context)
        val intent = Intent(context, MainActivity::class.java)
            .setAction("$ACTION_APP_RULES:$childId:$appPackage:$requestId")
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(EXTRA_CHILD_ID, childId)
            .putExtra(EXTRA_ACTION, ACTION_APP_RULES)
            .putExtra(EXTRA_APP_PACKAGE, appPackage)
        val pending = PendingIntent.getActivity(
            context,
            intent.action.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, REQUEST_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pending)
            .addExtras(askExtras(childId, appPackage))
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(requestId.hashCode(), notification) }
    }

    private fun ensureRequestChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(REQUEST_CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(
                    REQUEST_CHANNEL_ID,
                    "Child requests",
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply { description = "When your child asks to unlock an app or for more time." },
            )
        }
    }

    /** PendingIntent that opens the app on the request, pre-selecting [action]. */
    private fun requestIntent(
        context: Context,
        childId: String,
        requestId: String,
        action: String,
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .setAction("$action:$requestId") // distinct action → distinct PendingIntent
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(EXTRA_CHILD_ID, childId)
            .putExtra(EXTRA_REQUEST_ID, requestId)
            .putExtra(EXTRA_ACTION, action)
        return PendingIntent.getActivity(
            context,
            (action + requestId).hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /** Interactive "child request" notification: tap to view, or Approve / Not now. */
    fun showRequestNotification(
        context: Context,
        childId: String,
        requestId: String,
        title: String,
        body: String,
        appPackage: String? = null,
    ) {
        ensureRequestChannel(context)
        val notification = NotificationCompat.Builder(context, REQUEST_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(requestIntent(context, childId, requestId, ACTION_VIEW))
            .addAction(0, "Approve", requestIntent(context, childId, requestId, ACTION_APPROVE))
            .addAction(0, "Not now", requestIntent(context, childId, requestId, ACTION_REJECT))
            .addExtras(askExtras(childId, appPackage))
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(requestId.hashCode(), notification)
        }
    }

    fun showNotification(context: Context, title: String, body: String) {
        ensureChannel(context)
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val pending = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pending)
            .build()
        runCatching {
            NotificationManagerCompat.from(context)
                .notify(title.hashCode(), notification)
        }
    }
}
