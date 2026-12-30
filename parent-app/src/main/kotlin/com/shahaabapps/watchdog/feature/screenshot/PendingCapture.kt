package com.shahaabapps.watchdog.feature.screenshot

import java.util.concurrent.ConcurrentHashMap

/**
 * "See screen" on Home asks a device for a picture and then opens that device's page.
 * This remembers the asking for a short while, so the page knows to wait for the picture
 * and open it when it arrives.
 */
internal object PendingCapture {
    /** Longer ago than this, the picture is no longer waited for. */
    private const val FRESH_MS = 45_000L
    private val askedAt = ConcurrentHashMap<String, Long>()

    fun asked(phoneId: String) {
        askedAt[phoneId] = System.currentTimeMillis()
    }

    /** When [phoneId] was asked, if that was a moment ago; it is handed out once. */
    fun take(phoneId: String): Long? =
        askedAt.remove(phoneId)?.takeIf { System.currentTimeMillis() - it < FRESH_MS }
}
