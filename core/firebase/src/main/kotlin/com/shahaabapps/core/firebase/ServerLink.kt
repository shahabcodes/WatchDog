package com.shahaabapps.core.firebase

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.SystemClock
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import com.shahaabapps.core.common.Diag
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.net.InetAddress
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Gets a stuck connection to the server going again. After a failed try both Firestore and the
 * connection under it ([ServerChannel]) wait longer and longer before the next: on a phone with working internet a "See screen"
 * once took 86 seconds to leave. [nudge] ends both waits. Nothing saved is lost: what waits to be
 * sent stays in Firestore's queue.
 */
@Singleton
class ServerLink @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth,
    @ApplicationContext private val context: Context,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var tries = 0
    private var lastTryAt = 0L

    /** Called while something has waited [stuckMs] for the server on a phone with internet; tries again when it is time to. */
    @Synchronized
    fun nudge(what: String, stuckMs: Long) {
        val now = SystemClock.elapsedRealtime()
        if (!nudgeDue(stuckMs, tries, now - lastTryAt)) return
        tries++
        lastTryAt = now
        val woken = ServerChannel.connectNow()
        Diag.info("link", "$what stuck for ${stuckMs}ms; connecting again, try $tries channel=$woken")
        // Queued one after the other: the network is never left off.
        firestore.disableNetwork()
        firestore.enableNetwork()
        if (tries == 1) scope.launch { logWhy() }
    }

    /** The server answered: the next time something is stuck starts from the first try. */
    @Synchronized
    fun answered() {
        tries = 0
    }

    /**
     * Completes when the server itself (not the phone's saved copy) has answered about the signed-in
     * parent's own document, which the app watches anyway; null when nobody is signed in.
     */
    internal fun firstAnswer(): Pair<CompletableDeferred<Unit>, ListenerRegistration>? {
        val uid = auth.currentUser?.uid ?: return null
        val answer = CompletableDeferred<Unit>()
        val listener = firestore.collection("users").document(uid)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                // An error is the server's answer too (signed out meanwhile): nothing to wait for.
                if (error != null || snapshot?.metadata?.isFromCache == false) answer.complete(Unit)
            }
        return answer to listener
    }

    /** What the connection needs, each timed, so the log says which part is slow. No token is ever written. */
    private suspend fun logWhy() {
        val name = scope.async { timed { InetAddress.getByName(HOST) } }
        val signIn = scope.async { timed { auth.currentUser?.getIdToken(false)?.await() } }
        val appCheck = scope.async {
            if (FirebaseEmulators.enabled) "skipped" else timed { FirebaseAppCheck.getInstance().getAppCheckToken(false).await() }
        }
        Diag.warn("link", "why: net=${network()} name=${name.await()} signIn=${signIn.await()} appCheck=${appCheck.await()}")
    }

    private suspend fun timed(work: suspend () -> Unit): String {
        val from = SystemClock.elapsedRealtime()
        // In its own job: a name lookup can't be interrupted, only left behind.
        val job = scope.async { runCatching { work() }.exceptionOrNull()?.javaClass?.simpleName ?: "ok" }
        val result = withTimeoutOrNull(PART_TIMEOUT_MS) { job.await() } ?: "no answer"
        return "$result/${SystemClock.elapsedRealtime() - from}ms"
    }

    private fun network(): String = runCatching {
        val manager = context.getSystemService(ConnectivityManager::class.java)
        val caps = manager.getNetworkCapabilities(manager.activeNetwork) ?: return@runCatching "none"
        val kind = when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "vpn"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "wifi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "mobile"
            else -> "other"
        }
        "$kind validated=${caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)}"
    }.getOrDefault("unknown")

    companion object {
        private const val HOST = "firestore.googleapis.com"
        private const val PART_TIMEOUT_MS = 15_000L
        private const val STUCK_MS = 5_000L
        private const val GAP_MS = 8_000L
        private const val LONG_GAP_MS = 20_000L
        private const val QUICK_TRIES = 5

        /**
         * First after 5 s, then every 8 s; from the sixth try every 20 s, so a connection that is
         * only very slow gets the time to finish (pure, for tests).
         */
        fun nudgeDue(stuckMs: Long, tries: Int, sinceLastMs: Long): Boolean = when {
            tries == 0 -> stuckMs >= STUCK_MS
            tries < QUICK_TRIES -> sinceLastMs >= GAP_MS
            else -> sinceLastMs >= LONG_GAP_MS
        }
    }
}
