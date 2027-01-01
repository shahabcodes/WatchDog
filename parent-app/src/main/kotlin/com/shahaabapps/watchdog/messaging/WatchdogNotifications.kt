package com.shahaabapps.watchdog.messaging

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Bundle
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.shahaabapps.core.ui.text.str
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

    /** New channel for "I need help"; the older channels keep their ids. */
    private const val HELP_CHANNEL_ID = "help_calls"

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        // Made again every time: on a channel that is already there Android only
        // takes the new name and description, so they follow the app's language.
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                str(R.string.p_place_alerts),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply { description = str(R.string.p_alerts_when_your_child_enters_or) },
        )
        // "I need help" rings like a call. (Do Not Disturb still silences it unless the parent allows this channel.)
        val ring = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        manager.createNotificationChannel(
            NotificationChannel(HELP_CHANNEL_ID, str(R.string.msg_help_channel), NotificationManager.IMPORTANCE_HIGH).apply {
                description = str(R.string.msg_help_channel_note)
                setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE), ring)
                enableVibration(true)
            },
        )
        manager.createNotificationChannel(
            NotificationChannel(
                BLOCKED_CHANNEL_ID,
                str(R.string.p_closed_apps),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply { description = str(R.string.p_when_your_child_tries_to_open_a_2) },
        )
        // With the others, so its name is also fresh when the app starts in a new language.
        ensureRequestChannel(context)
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
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pending)
            .build()
        SafeNotify.show(context, 0, notification, tag = RequestNotices.newAppTag(childId, appPackage))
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
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()
        SafeNotify.show(context, intent.action.hashCode(), notification)
    }

    /** Flagged-site alert; a tap opens [childId]'s Websites page. One per alert. */
    fun showSiteAlarmNotification(
        context: Context,
        childId: String,
        alertId: String,
        title: String,
        body: String,
        quiet: Boolean = false,
    ) {
        ensureChannel(context)
        val intent = Intent(context, MainActivity::class.java)
            .setAction("${WatchdogMessagingService.ACTION_WEBSITES}:$childId")
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(EXTRA_CHILD_ID, childId)
            .putExtra(EXTRA_ACTION, WatchdogMessagingService.ACTION_WEBSITES)
        val pending = PendingIntent.getActivity(
            context,
            intent.action.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, BLOCKED_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setSilent(quiet)
            .setContentIntent(pending)
            .build()
        // One notification per alert: distinct sites don't overwrite each other.
        SafeNotify.show(context, 0, notification, tag = "site:$childId:$alertId")
    }

    /** Blocked-app alert; a tap opens [childId]'s Activity tab on [appPackage]'s rule. */
    fun showBlockAttemptNotification(
        context: Context,
        childId: String,
        appPackage: String?,
        eventId: String,
        title: String,
        body: String,
        quiet: Boolean = false,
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
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setSilent(quiet)
            .setContentIntent(pending)
            .build()
        // One notification per child and app: a later attempt replaces it.
        SafeNotify.show(context, 0, notification, tag = blockedTag(childId, appPackage ?: eventId))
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
        quiet: Boolean = false,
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
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setSilent(quiet)
            .setContentIntent(pending)
            .addExtras(askExtras(childId, appPackage))
            .build()
        SafeNotify.show(context, requestId.hashCode(), notification)
    }

    private fun ensureRequestChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(
                REQUEST_CHANNEL_ID,
                str(R.string.p_child_requests),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply { description = str(R.string.p_when_your_child_asks_to_unlock_an) },
        )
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
        quiet: Boolean = false,
    ) {
        ensureRequestChannel(context)
        val notification = NotificationCompat.Builder(context, REQUEST_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setSilent(quiet)
            .setContentIntent(requestIntent(context, childId, requestId, ACTION_VIEW))
            .addAction(0, str(R.string.p_approve), requestIntent(context, childId, requestId, ACTION_APPROVE))
            .addAction(0, str(R.string.p_not_now), requestIntent(context, childId, requestId, ACTION_REJECT))
            .addExtras(askExtras(childId, appPackage))
            .build()
        SafeNotify.show(context, requestId.hashCode(), notification)
    }

    /** "Leo needs help": rings until it is opened or swiped away. A tap opens that child on the Map. */
    fun showHelp(context: Context, childId: String, title: String, body: String) {
        ensureChannel(context)
        val intent = Intent(context, MainActivity::class.java)
            .setAction("help:$childId")
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        if (childId.isNotBlank()) {
            intent.putExtra(WatchdogMessagingService.EXTRA_CHILD_ID, childId)
            intent.putExtra(WatchdogMessagingService.EXTRA_ACTION, WatchdogMessagingService.ACTION_OPEN_MAP)
        }
        val pending = PendingIntent.getActivity(
            context,
            ("help:$childId").hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, HELP_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()
        // Keep ringing until a parent looks.
        notification.flags = notification.flags or Notification.FLAG_INSISTENT
        SafeNotify.show(context, ("help:$childId").hashCode(), notification)
    }

    /**
     * [quiet]: the app is on screen and says this in its own banner ([InAppNotices]), so this one
     * goes to the shade with no sound and no banner of its own. Never asked of [showHelp].
     */
    fun showNotification(context: Context, title: String, body: String, quiet: Boolean = false) {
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
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setSilent(quiet)
            .setContentIntent(pending)
            .build()
        SafeNotify.show(context, title.hashCode(), notification)
    }
}
