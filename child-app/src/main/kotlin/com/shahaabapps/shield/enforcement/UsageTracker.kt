package com.shahaabapps.shield.enforcement

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import com.shahaabapps.shield.MILLIS_PER_HOUR
import com.shahaabapps.shield.MILLIS_PER_MINUTE
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/**
 * Reads per-app foreground time for "today" from [UsageStatsManager].
 * Requires the user to have granted Usage Access.
 */
class UsageTracker @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val usageStatsManager: UsageStatsManager? =
        context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager

    fun todayForegroundMinutes(packageName: String): Int =
        ((todayMillisByPackage()[packageName] ?: 0L) / MILLIS_PER_MINUTE).toInt()

    /** Today's foreground minutes per package (only those with any usage). */
    fun todayUsageByPackage(): Map<String, Int> =
        todayMillisByPackage()
            .mapValues { (it.value / MILLIS_PER_MINUTE).toInt() }
            .filterValues { it > 0 }

    /**
     * Foreground time per package since the start of today, from open/close
     * events. Android's daily totals only count sessions that have ended (an app
     * open for an hour showed 0 until it was closed, so limits and the parent's
     * view lagged) and can include time from before midnight; events give the
     * app open right now, up to this moment, and clip to today.
     */
    private fun todayMillisByPackage(): Map<String, Long> {
        val manager = usageStatsManager ?: return emptyMap()
        val now = System.currentTimeMillis()
        // Enforcement asks on every window change; reading the day's events each time is wasteful.
        cached?.let { (at, value) -> if (now - at in 0 until CACHE_MS) return value }
        return readMillisByPackage(manager, now).also { cached = now to it }
    }

    @Volatile private var cached: Pair<Long, Map<String, Long>>? = null

    private fun readMillisByPackage(manager: UsageStatsManager, now: Long): Map<String, Long> {
        val start = startOfTodayMillis()
        // Look back a little so an app opened before the day began still counts from the start of it.
        val events = runCatching { manager.queryEvents(start - LOOKBACK_MS, now) }.getOrNull() ?: return emptyMap()
        val list = ArrayList<AppEvent>()
        val e = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            list += AppEvent(e.eventType, e.packageName, e.className, e.timeStamp)
        }
        return millisByPackage(list, start, now)
    }

    /**
     * Start of "today" — the child's home-zone day by trusted time — expressed on
     * the phone's clock (usage stats are stamped with the phone's clock). Using the
     * smallest clock offset seen today means moving the clock forward can't reset
     * the daily limit; a jump can only make usage count more, never less.
     */
    private fun startOfTodayMillis(): Long {
        val dayStart = ChildZone.startOfTodayMillis()
        return dayStart + TrustedClock.minPhoneOffsetForDay(ChildZone.today().toString())
    }

    /** One usage event: its [type] (UsageEvents.Event's eventType), app, activity class and time. */
    internal data class AppEvent(val type: Int, val packageName: String?, val className: String?, val timeStamp: Long)

    internal companion object {
        private const val LOOKBACK_MS = 6 * MILLIS_PER_HOUR
        private const val CACHE_MS = 3_000L
        const val EVENT_RESUMED = 1
        const val EVENT_PAUSED = 2
        const val EVENT_SCREEN_OFF = 16
        const val EVENT_STOPPED = 23
        const val EVENT_SHUTDOWN = 26
        const val EVENT_STARTUP = 27

        /**
         * Foreground time per package from [events] (in time order), counted from
         * [start] up to [now]: an app still open counts up to now.
         */
        fun millisByPackage(events: List<AppEvent>, start: Long, now: Long): Map<String, Long> {
            val tally = ForegroundTally(start)
            // The last moment the phone was known to be on, for a restart after it died.
            var lastSeen = 0L
            for (e in events) {
                val pkg = e.packageName ?: continue
                val before = lastSeen
                lastSeen = maxOf(lastSeen, e.timeStamp)
                tally.add(e, pkg, lastSeenBefore = before)
            }
            return tally.finish(now)
        }
    }

    /** Running foreground sessions and totals while [millisByPackage] walks the events. */
    private class ForegroundTally(private val start: Long) {
        private val total = HashMap<String, Long>()
        private val openClasses = HashMap<String, MutableSet<String>>()
        private val openSince = HashMap<String, Long>()
        private var lastResumed: String? = null

        fun add(e: AppEvent, pkg: String, lastSeenBefore: Long) {
            val ts = e.timeStamp
            when (e.type) {
                EVENT_RESUMED -> resume(pkg, e.className.orEmpty(), ts)
                EVENT_PAUSED, EVENT_STOPPED -> pause(pkg, e.className.orEmpty(), ts)
                // Screen off or a shutdown ends every session.
                EVENT_SCREEN_OFF, EVENT_SHUTDOWN -> closeAll(ts)
                // A start-up after the phone died (no shutdown logged): end what was open
                // when it was last seen on, not now, or the hours it was off counted.
                EVENT_STARTUP -> closeAll(lastSeenBefore)
            }
        }

        /**
         * Only the app last brought forward can still be open; an older one left
         * "open" lost its close event and must not keep counting.
         */
        fun finish(now: Long): Map<String, Long> {
            lastResumed?.let { pkg -> if (pkg in openSince) close(pkg, now) }
            return total
        }

        private fun resume(pkg: String, cls: String, ts: Long) {
            val classes = openClasses.getOrPut(pkg) { HashSet() }
            if (classes.isEmpty()) openSince[pkg] = ts
            classes += cls
            lastResumed = pkg
        }

        private fun pause(pkg: String, cls: String, ts: Long) {
            val classes = openClasses[pkg] ?: return
            classes -= cls
            if (classes.isEmpty()) close(pkg, ts)
        }

        private fun closeAll(at: Long) = openSince.keys.toList().forEach { close(it, at) }

        private fun close(pkg: String, at: Long) {
            val since = openSince.remove(pkg) ?: return
            openClasses.remove(pkg)
            val from = maxOf(since, start)
            if (at > from) total[pkg] = (total[pkg] ?: 0L) + (at - from)
        }
    }
}
