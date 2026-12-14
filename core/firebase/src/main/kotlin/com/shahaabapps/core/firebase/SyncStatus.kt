package com.shahaabapps.core.firebase

import android.app.Activity
import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Bundle
import android.os.SystemClock
import com.google.firebase.firestore.FirebaseFirestore
import com.shahaabapps.core.common.Diag
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Whether changes the parent made in the app have reached the server yet.
 *
 * Firestore saves offline straight away and sends the changes when the phone is
 * back online, so a parent's edit may not have reached the child's phone yet.
 * This watches for unsent writes and for connectivity, so the UI can say
 * "Syncing…". Only a wait that holds one of the parent's own changes (an action:
 * a rule, a ring, a reply) counts: the app's housekeeping (diagnostics on leaving
 * the screen, a viewed screenshot's delete, key and token refreshes) had shown it
 * on every switch in and out of the app.
 */
@Singleton
class SyncStatus @Inject constructor(
    private val firestore: FirebaseFirestore,
    @ApplicationContext context: Context,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    /**
     * When the app last came on screen. Android often starts the process earlier in
     * the background (a push, a widget), so counting from process start had used
     * up the startup grace before the parent ever opened the app.
     */
    @Volatile private var openedAt = SystemClock.elapsedRealtime()
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)

    private val _online = MutableStateFlow(isOnlineNow())
    /** The phone has a working internet connection. */
    val online: StateFlow<Boolean> = _online.asStateFlow()

    private val _pending = MutableStateFlow(false)
    /** Some saved changes haven't reached the server yet. */
    val pending: StateFlow<Boolean> = _pending.asStateFlow()

    init {
        (context.applicationContext as? Application)?.registerActivityLifecycleCallbacks(
            object : Application.ActivityLifecycleCallbacks {
                private var started = 0
                override fun onActivityStarted(a: Activity) {
                    if (started++ == 0) openedAt = SystemClock.elapsedRealtime()
                }
                override fun onActivityStopped(a: Activity) { started = (started - 1).coerceAtLeast(0) }
                override fun onActivityCreated(a: Activity, b: Bundle?) = Unit
                override fun onActivityResumed(a: Activity) = Unit
                override fun onActivityPaused(a: Activity) = Unit
                override fun onActivitySaveInstanceState(a: Activity, b: Bundle) = Unit
                override fun onActivityDestroyed(a: Activity) = Unit
            },
        )
        runCatching {
            connectivity?.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                    _online.value = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                }
                override fun onLost(network: Network) { _online.value = isOnlineNow() }
            })
        }
        scope.launch {
            // Writes made before this were all acknowledged.
            var clearedNanos = System.nanoTime()
            while (true) {
                // waitForPendingWrites() completes at once when nothing is unsent,
                // otherwise when everything written so far is acknowledged.
                val task = runCatching { firestore.waitForPendingWrites() }.getOrNull()
                if (task == null) {
                    delay(POLL_MS)
                    continue
                }
                // Re-checked every tick: "Syncing…" shows once the writes have waited
                // longer than the patience, counted from the later of the wait's start
                // and the app coming on screen (writes stuck while it was in the
                // background don't greet the parent on opening).
                val waitStart = SystemClock.elapsedRealtime()
                val waitStartNanos = System.nanoTime()
                while (withTimeoutOrNull(TICK_MS) { runCatching { task.await() } } == null) {
                    val now = SystemClock.elapsedRealtime()
                    val action = Diag.lastActionNanos
                    val sinceAction = if (action == Long.MIN_VALUE) 0L else (System.nanoTime() - action) / NANOS_PER_MS
                    val since = minOf(now - maxOf(waitStart, openedAt), sinceAction)
                    _pending.value = ownChangeUnsent(action, clearedNanos) &&
                        since >= patienceMs(_online.value, now - openedAt)
                }
                _pending.value = false
                // Everything written before this wait began is on the server now.
                clearedNanos = waitStartNanos
                delay(POLL_MS)
            }
        }
    }

    private fun isOnlineNow(): Boolean = runCatching {
        val caps = connectivity?.getNetworkCapabilities(connectivity.activeNetwork) ?: return@runCatching false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }.getOrDefault(false)

    companion object {
        private const val QUICK_MS = 2_500L
        private const val POLL_MS = 1_000L
        private const val TICK_MS = 250L

        /**
         * Right after start the first write waits for the connection (App Check,
         * a fresh sign-in token, the stream), which on a phone can take seconds:
         * online, writes get this long from start before they count as unsent.
         */
        private const val STARTUP_GRACE_MS = 10_000L

        private const val NANOS_PER_MS = 1_000_000L

        /** An action marks its change just before writing it: this much leeway. */
        private const val ACTION_LEAD_NANOS = 2_000L * NANOS_PER_MS

        /**
         * A change of the parent's own may be among the unsent writes: an action came
         * after the last time everything had reached the server (pure, for tests).
         */
        fun ownChangeUnsent(lastActionNanos: Long, clearedNanos: Long): Boolean =
            lastActionNanos != Long.MIN_VALUE && lastActionNanos > clearedNanos - ACTION_LEAD_NANOS

        /** How long to wait for unsent writes before saying "Syncing…" (pure, for tests). */
        fun patienceMs(online: Boolean, sinceStartMs: Long): Long =
            if (!online) QUICK_MS else maxOf(QUICK_MS, STARTUP_GRACE_MS - sinceStartMs)
    }
}
