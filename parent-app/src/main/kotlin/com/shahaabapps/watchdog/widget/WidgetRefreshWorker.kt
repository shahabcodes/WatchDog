package com.shahaabapps.watchdog.widget

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.shahaabapps.core.common.Diag
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit

/** Refreshes the home-screen widgets: every 30 minutes, and on demand. */
class WidgetRefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    // Any failure (network, decryption, rendering) only skips this refresh; the
    // worker must still succeed so the periodic schedule keeps running.
    @Suppress("TooGenericExceptionCaught")
    override suspend fun doWork(): Result {
        try {
            WidgetRefresher.refresh(applicationContext)
        } catch (e: CancellationException) {
            // Stopped by the system (or a newer request): not a failure. It was
            // logged as "refresh failed" about every few hours, hiding real ones.
            throw e
        } catch (e: Exception) {
            Diag.warn("widget", "refresh failed", e)
        }
        return Result.success()
    }

    companion object {
        private const val PERIODIC = "widget_refresh"
        private const val NOW = "widget_refresh_now"
        private const val REFRESH_EVERY_MINUTES = 30L

        private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        /** Keeps the 30-minute refresh scheduled (only needed while widgets are placed). */
        fun schedule(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<WidgetRefreshWorker>(REFRESH_EVERY_MINUTES, TimeUnit.MINUTES).setConstraints(online).build(),
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(PERIODIC)
        }

        /** Refresh soon (a new request or install, a tap on the refresh button). */
        fun refreshNow(context: Context) {
            if (!Widgets.anyPlaced(context)) return
            WorkManager.getInstance(context).enqueueUniqueWork(
                NOW,
                // Queue after a refresh already running instead of cancelling it
                // halfway (bursts of pushes kept cutting refreshes short).
                ExistingWorkPolicy.APPEND_OR_REPLACE,
                OneTimeWorkRequestBuilder<WidgetRefreshWorker>().setConstraints(online).build(),
            )
        }
    }
}
