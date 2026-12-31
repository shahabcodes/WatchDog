package com.shahaabapps.shield.location

import android.app.KeyguardManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.PowerManager
import com.shahaabapps.shield.MILLIS_PER_HOUR

/**
 * When somebody last used this phone, for the parent's "last used 12 min ago". Now, while the
 * screen is on and unlocked; otherwise when an app was last in front. A screen that only lights
 * up for a notification, and a parent ringing the phone, are not use. Read only.
 */
internal object LastUsed {

    /** The moment, or null when Android does not tell (Usage Access is off, or no use in the last week). */
    fun read(context: Context, now: Long = System.currentTimeMillis()): Long? = runCatching {
        if (inUse(context)) return now
        val manager = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return null
        // The last hours answer nearly always; the whole week is only read for a phone left alone longer.
        LOOK_BACK_HOURS.firstNotNullOfOrNull { hours -> latest(manager, now - hours * MILLIS_PER_HOUR, now) }
    }.getOrNull()

    private fun inUse(context: Context): Boolean {
        val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        return power?.isInteractive == true && keyguard?.isKeyguardLocked != true
    }

    private fun latest(manager: UsageStatsManager, from: Long, now: Long): Long? {
        val events = manager.queryEvents(from, now) ?: return null
        val event = UsageEvents.Event()
        var last: Long? = null
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (isUse(event.eventType, event.className)) last = maxOf(last ?: 0L, event.timeStamp)
        }
        return last
    }

    /** An app coming to the front or leaving it, except the page that rings the phone. */
    internal fun isUse(type: Int, className: String?): Boolean =
        (type == EVENT_RESUMED || type == EVENT_PAUSED) && className != RingActivity::class.java.name

    private const val EVENT_RESUMED = 1
    private const val EVENT_PAUSED = 2
    private val LOOK_BACK_HOURS = listOf(6L, 7 * 24L)
}
