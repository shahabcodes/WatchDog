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
import kotlinx.coroutines.Job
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
 * Whether changes the parent made in the app wait for the phone to get internet back.
 *
 * Firestore saves offline straight away and sends the changes when the phone is
 * back online, so a parent's edit may not have reached the child's phone yet.
 * This watches for unsent writes and for connectivity, so the UI can say that a
 * change is saved but not there yet. With internet nothing is said: the change goes
 * out quietly, and [ServerLink] connects again when it is stuck. Only the parent's own changes (an action: a rule, a ring, a reply)
 * count, each until it and what was queued before it are sent: the app's housekeeping (diagnostics on leaving
 * the screen, a viewed screenshot's delete, key and token refreshes) had shown it
 * on every switch in and out of the app.
 */
@Singleton
class SyncStatus @Inject constructor(
    private val firestore: FirebaseFirestore,
    @ApplicationContext context: Context,
    private val link: ServerLink,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    /**
     * When the app last came on screen. Android often starts the process earlier in
     * the background (a push, a widget): waits are counted from here.
     */
    @Volatile private var openedAt = SystemClock.elapsedRealtime()
    @Volatile private var onScreen = true
    private var opening: Job? = null
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)

    private val _online = MutableStateFlow(isOnlineNow())
    /** The phone has a working internet connection. */
    val online: StateFlow<Boolean> = _online.asStateFlow()

    private val _pending = MutableStateFlow(false)
    /** Some saved changes haven't reached the server, and the phone has no internet. */
    val pending: StateFlow<Boolean> = _pending.asStateFlow()

    init {
        (context.applicationContext as? Application)?.registerActivityLifecycleCallbacks(
            object : Application.ActivityLifecycleCallbacks {
                private var started = 0
                override fun onActivityStarted(a: Activity) {
                    if (started++ > 0) return
                    openedAt = SystemClock.elapsedRealtime()
                    onScreen = true
                    watchOpening()
                }
                override fun onActivityStopped(a: Activity) {
                    started = (started - 1).coerceAtLeast(0)
                    if (started == 0) onScreen = false
                }
                override fun onActivityCreated(a: Activity, b: Bundle?) = Unit
                override fun onActivityResumed(a: Activity) = Unit
                override fun onActivityPaused(a: Activity) = Unit
                override fun onActivitySaveInstanceState(a: Activity, b: Bundle) = Unit
                override fun onActivityDestroyed(a: Activity) = Unit
            },
        )
        // This is made by the page on screen, after its own start went by.
        watchOpening()
        runCatching {
            connectivity?.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                    _online.value = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                }
                // No network has taken over, or this would not be called. Asking the phone here
                // can still answer with the network that just went, and "offline" was never seen.
                override fun onLost(network: Network) { _online.value = false }
            })
        }
        scope.launch {
            // Each action of the parent's own gets its own wait, started just after
            // its write was issued: it covers that change and what was already queued,
            // never the housekeeping written later (diagnostics, key and token
            // refreshes).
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
     * Waits for the writes queued up to just after [action]. Without internet they are
     * [pending] once they have waited longer than [QUICK_MS]; with it, a stuck connection is
     * tried again. A newer action stops this wait (the next one covers both changes).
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
                val waited = SystemClock.elapsedRealtime() - maxOf(waitStart, openedAt)
                _pending.value = !_online.value && waited >= QUICK_MS
                if (_online.value && onScreen) link.nudge("a change", waited)
            }
        }
        if (done) {
            _pending.value = false
            link.answered()
            // How long the parent's change took to reach the server, to see slow sends.
            Diag.info("timing", "change sent after ${SystemClock.elapsedRealtime() - waitStart}ms")
        }
    }

    /**
     * The app came on screen: until the server has answered, everything shown is the phone's saved
     * copy, so a connection that is stuck is tried again here too, without waiting for a change.
     */
    @Synchronized
    private fun watchOpening() {
        opening?.cancel()
        opening = scope.launch {
            val (answer, listener) = link.firstAnswer() ?: return@launch
            try {
                val from = SystemClock.elapsedRealtime()
                while (onScreen) {
                    val waited = SystemClock.elapsedRealtime() - from
                    if (withTimeoutOrNull(TICK_MS) { answer.await() } != null) {
                        link.answered()
                        Diag.info("timing", "server answered ${waited}ms after opening")
                        break
                    }
                    if (_online.value) link.nudge("opening", waited)
                }
            } finally {
                listener.remove()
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
        private const val TICK_MS = 250L

        /** An action marks its change just before writing it: the wait starts after this. */
        private const val ACTION_SETTLE_MS = 300L
    }
}
