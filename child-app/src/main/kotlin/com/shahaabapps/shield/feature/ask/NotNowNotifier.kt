package com.shahaabapps.shield.feature.ask

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.shahaabapps.core.model.RequestStatus
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.shield.MainActivity
import com.shahaabapps.shield.R

/**
 * Tells the child, kindly, when a parent answers an ask "Not now", so they
 * aren't left waiting. Each answer is announced once (a watermark of the
 * newest answer already shown survives restarts); old answers replayed by the
 * request feed are skipped.
 */
object NotNowNotifier {
    private const val CHANNEL_ID = "ask_answers"
    private const val NOTIFICATION_ID = 61
    private const val PREFS = "ask_answers"
    private const val KEY_SEEN = "denied_seen_until"
    private const val FRESH_MS = 60 * 60 * 1000L

    fun onRequests(context: Context, requests: List<TimeRequest>) {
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
        val mgr = context.getSystemService(NotificationManager::class.java) ?: return
        if (mgr.getNotificationChannel(CHANNEL_ID) == null) {
            mgr.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Answers to your asks", NotificationManager.IMPORTANCE_DEFAULT)
                    .apply { description = "When your parent answers something you asked for." },
            )
        }
        val tap = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle("Not right now")
            .setContentText("Your parent said not now when you asked ${kidAskSummary(r)}. You can ask again later.")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("Your parent said not now when you asked ${kidAskSummary(r)}. You can ask again later."),
            )
            .setAutoCancel(true)
            .setContentIntent(tap)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, n) }
    }
}
