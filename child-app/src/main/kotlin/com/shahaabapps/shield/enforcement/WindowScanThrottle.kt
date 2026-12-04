package com.shahaabapps.shield.enforcement

import android.os.Handler
import android.os.SystemClock

/**
 * Runs [scan] at most every [minIntervalMs]; a burst of requests ends with one
 * trailing scan posted on [handler]. Call from the [handler]'s thread.
 */
internal class WindowScanThrottle(
    private val handler: Handler,
    private val minIntervalMs: Long,
    private val scan: () -> Unit,
) {
    private var lastScanAt = 0L
    private var posted = false
    private val trailingScan = Runnable {
        posted = false
        scanNow()
    }

    /** Scans now if the last scan was long enough ago, else once when it is. */
    fun request() {
        if (posted) return
        val wait = scanDelayMs(lastScanAt, minIntervalMs, SystemClock.uptimeMillis())
        if (wait <= 0) {
            scanNow()
        } else {
            posted = true
            handler.postDelayed(trailingScan, wait)
        }
    }

    fun scanNow() {
        lastScanAt = SystemClock.uptimeMillis()
        scan()
    }
}

/** How long until a scan is allowed again (0 or less: now). */
internal fun scanDelayMs(lastScanAt: Long, minIntervalMs: Long, now: Long): Long = lastScanAt + minIntervalMs - now
