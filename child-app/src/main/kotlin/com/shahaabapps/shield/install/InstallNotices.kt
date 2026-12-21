package com.shahaabapps.shield.install

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.shahaabapps.shield.R

/**
 * The install guard's notifications to the child. The guard itself needs no file
 * access: it stops Android's install screen and keeps a blocked sideloaded app
 * closed (enforcement/InstallGuardController.kt, BlockDecider.installGuardBlock).
 */
internal object InstallNotices {
    private const val CHANNEL_ID = "install_guard"

    /** A blocked app was installed from outside the Play Store: it stays closed; the child can ask. */
    fun installedButClosed(context: Context, label: String, pkg: String) {
        val ask = PendingIntent.getBroadcast(
            context,
            pkg.hashCode(),
            Intent(context, InstallAskReceiver::class.java)
                .putExtra(InstallAskReceiver.EXTRA_PACKAGE, pkg)
                .putExtra(InstallAskReceiver.EXTRA_LABEL, label),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val text = "$label was installed from outside the Play Store, so it stays closed. Ask your parent to allow it."
        post(
            context, pkg,
            builder(context)
                .setContentTitle("Install blocked")
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .addAction(0, "Ask to allow it", ask),
        )
    }

    /** Posts (or replaces) the install-guard notification for [pkg]. */
    fun post(context: Context, pkg: String, builder: NotificationCompat.Builder) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        ensureChannel(context)
        val n = builder
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(pkg.hashCode(), n) }
    }

    fun builder(context: Context) = NotificationCompat.Builder(context, CHANNEL_ID)

    private fun ensureChannel(context: Context) {
        val mgr = context.getSystemService(NotificationManager::class.java) ?: return
        if (mgr.getNotificationChannel(CHANNEL_ID) == null) {
            mgr.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Install guard", NotificationManager.IMPORTANCE_DEFAULT)
                    .apply { description = "Tells you when a blocked app install is stopped." },
            )
        }
    }
}
