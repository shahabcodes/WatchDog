package com.shahaabapps.shield.feature.ask

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.shahaabapps.core.model.RequestStatus
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.MainActivity
import com.shahaabapps.shield.R
import com.shahaabapps.shield.SafeNotify

/**
 * Tells the child, kindly, when a parent answers an ask "Not now", so they
 * aren't left waiting. Each answer is announced once (a watermark of the
 * newest answer already shown survives restarts); old answers replayed by the
 * request feed are skipped. The same feed tells a yes, time given unasked and
 * time taken back ([YesNotifier]), on the same channel.
 */
object NotNowNotifier {
    private const val CHANNEL_ID = "ask_answers"
    private const val NOTIFICATION_ID = 61
    private const val PREFS = "ask_answers"
    private const val KEY_SEEN = "denied_seen_until"
    private const val FRESH_MS = 60 * 60 * 1000L

    fun onRequests(context: Context, requests: List<TimeRequest>) {
        // Only words: a failure here must never reach the feed this is called from.
        runCatching { YesNotifier.onRequests(context, requests) }
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val seen = prefs.getLong(KEY_SEEN, 0L).takeIf { it > 0L } ?: (now - FRESH_MS)
        val newest = requests
            .filter { it.status == RequestStatus.DENIED && it.respondedAtMillis > seen }
            .maxByOrNull { it.respondedAtMillis } ?: return
        prefs.edit().putLong(KEY_SEEN, newest.respondedAtMillis).apply()
        if (now - newest.respondedAtMillis > FRESH_MS) return
        show(context, newest)
    }

    private fun show(context: Context, r: TimeRequest) {
        post(context, NOTIFICATION_ID, str(R.string.k_not_right_now), str(R.string.k_your_parent_said_not_now_when_you, kidAskSummary(r)))
    }

    /** Shows [title] and [text] on the "Answers to your asks" channel; a tap opens Okiddo Kids. */
    internal fun post(context: Context, id: Int, title: String, text: String) {
        val mgr = context.getSystemService(NotificationManager::class.java) ?: return
        // Made again every time: an existing channel only takes the new name and description (the app's language).
        mgr.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, str(R.string.k_answers_to_your_asks), NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = str(R.string.k_when_your_parent_answers_something) },
        )
        val tap = PendingIntent.getActivity(
            context,
            id,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(tap)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        SafeNotify.show(context, id, n)
    }
}
