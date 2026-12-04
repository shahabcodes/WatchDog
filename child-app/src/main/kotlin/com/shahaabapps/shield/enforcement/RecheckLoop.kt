package com.shahaabapps.shield.enforcement

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Re-checks the app in front every [RECHECK_MS] (limits/bedtime mid-use, Settings
 * pages), on the main thread. Skips a round when nothing is known to be in front.
 */
internal class RecheckLoop(
    private val scope: CoroutineScope,
    private val frontPackage: () -> String?,
    private val onRecheck: (front: String) -> Unit,
) {
    private var job: Job? = null

    fun start() {
        job?.cancel()
        job = scope.launch(Dispatchers.Main) {
            while (true) {
                delay(RECHECK_MS)
                runCatching { TrustedClock.syncIfStale() }
                val front = frontPackage() ?: continue
                onRecheck(front)
            }
        }
    }

    fun stop() {
        job?.cancel()
    }

    companion object {
        /** How often the app in front is re-checked while it stays open. */
        const val RECHECK_MS = 20_000L
    }
}
