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
 * "Syncing…". Only the parent's own changes (an action: a rule, a ring, a reply)
 * count, each until it and what was queued before it are sent: the app's housekeeping (diagnostics on leaving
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
            // Each action of the parent's own gets its own wait, started just after
            // its write was issued: it covers that change and what was already queued,
            // never the housekeeping written later (diagnostics, key and token
            // refreshes), which had kept "Syncing…" up long after the change was in.
            var seen = Diag.lastActionNanos
            while (true) {
                delay(TICK_MS)
                val action = Diag.lastActionNanos
                if (action != seen) {
                    seen = action
                    delay(ACTION_SETTLE_MS)
                    watchActionWrite(action)
                }
            }
        }
    }

    /**
     * Waits for the writes queued up to just after [action]; shows "Syncing…" once
     * they have waited longer than the patience. A newer action stops this wait
     * (the next one covers both changes).
     */
    private suspend fun watchActionWrite(action: Long) {
        val task = runCatching { firestore.waitForPendingWrites() }.getOrNull() ?: return
        val waitStart = SystemClock.elapsedRealtime()
        var done = false
        while (!done && Diag.lastActionNanos == action) {
            done = withTimeoutOrNull(TICK_MS) { runCatching { task.await() } } != null
            if (!done) {
                // Counted from the later of the change and the app coming on screen
                // (a change stuck in the background doesn't greet the parent on opening).
                val now = SystemClock.elapsedRealtime()
                _pending.value = now - maxOf(waitStart, openedAt) >= patienceMs(_online.value, now - openedAt)
            }
        }
        if (done) {
            _pending.value = false
            // How long the parent's change took to reach the server, to see slow sends.
            Diag.info("timing", "change sent after ${SystemClock.elapsedRealtime() - waitStart}ms")
        }
    }

    private fun isOnlineNow(): Boolean = runCatching {
        val caps = connectivity?.getNetworkCapabilities(connectivity.activeNetwork) ?: return@runCatching false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }.getOrDefault(false)

    companion object {
        private const val QUICK_MS = 2_500L
        private const val TICK_MS = 250L

        /**
         * Right after start the first write waits for the connection (App Check,
         * a fresh sign-in token, the stream), which on a phone can take seconds:
         * online, writes get this long from start before they count as unsent.
         */
        private const val STARTUP_GRACE_MS = 10_000L

        /** An action marks its change just before writing it: the wait starts after this. */
        private const val ACTION_SETTLE_MS = 300L

        /** How long to wait for unsent writes before saying "Syncing…" (pure, for tests). */
        fun patienceMs(online: Boolean, sinceStartMs: Long): Long =
            if (!online) QUICK_MS else maxOf(QUICK_MS, STARTUP_GRACE_MS - sinceStartMs)
    }
}
