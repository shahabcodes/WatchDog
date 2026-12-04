package com.shahaabapps.shield.enforcement

import com.shahaabapps.core.model.AppRule
import kotlin.random.Random

/**
 * When a watched app's next screenshot is due: one random moment in each interval,
 * never sooner than [MIN_GAP_MS] after the last one. Times are elapsed-realtime millis.
 */
internal class WatchSchedule(private val random: (bound: Long) -> Long = { Random.nextLong(it) }) {

    /** When the next screenshot is due. */
    var shotAt = 0L
        private set

    private var slotStart = 0L

    /** A new visit: the first interval starts [now]. */
    fun startVisit(now: Long, intervalMs: Long) {
        slotStart = now
        shotAt = now + random(intervalMs)
    }

    fun isDue(now: Long): Boolean = now >= shotAt

    /** A shot was due at [now]: pick one random moment in the next interval. */
    fun advance(now: Long, intervalMs: Long) {
        slotStart += intervalMs
        if (slotStart + intervalMs <= now) slotStart = now
        shotAt = maxOf(slotStart + random(intervalMs), now + MIN_GAP_MS)
    }

    /** How long to sleep before looking again. */
    fun waitMs(now: Long): Long = (shotAt - now).coerceIn(MIN_TICK_MS, ACTIVE_TICK_MS)

    companion object {
        const val ACTIVE_TICK_MS = 2_000L
        const val MIN_GAP_MS = 5_000L

        /** Shortest sleep between looks, so a due shot isn't busy-waited on. */
        const val MIN_TICK_MS = 200L
    }
}

/**
 * Seconds between screenshots of [rule]'s app; 0 when it isn't watched. A new app
 * awaiting review ([pending], no rule yet) is watched every [newAppSeconds] until the
 * parent decides, unless the parent chose to block new apps instead.
 */
internal fun watchIntervalSeconds(
    supervised: Boolean,
    rule: AppRule?,
    pending: Boolean,
    newAppsBlocked: () -> Boolean,
    newAppSeconds: Int,
): Int = when {
    !supervised -> 0
    rule != null && rule.watched -> rule.watchEverySeconds
    rule == null && pending && !newAppsBlocked() -> newAppSeconds
    else -> 0
}
