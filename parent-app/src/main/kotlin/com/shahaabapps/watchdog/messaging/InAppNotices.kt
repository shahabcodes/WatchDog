package com.shahaabapps.watchdog.messaging

import java.util.concurrent.atomic.AtomicInteger

/**
 * Whether the app is on screen and says what arrives in its own banner over the pages. A push
 * that comes in meanwhile is told there, so its notification goes to the shade without a sound
 * or a banner of its own: one notice, not two. "Needs help" never asks this: it always rings.
 */
internal object InAppNotices {
    private val watchers = AtomicInteger(0)

    /** Something else has the screen (the walk-through): the banner is held back, so the notification speaks. */
    @Volatile
    var quiet = false

    /** True while the app's own banner is up to say what arrives. */
    val showing: Boolean get() = watchers.get() > 0 && !quiet

    /** The banner began to watch what arrives; [stopped] when it no longer does. */
    fun started() {
        watchers.incrementAndGet()
    }

    fun stopped() {
        watchers.updateAndGet { (it - 1).coerceAtLeast(0) }
    }
}
