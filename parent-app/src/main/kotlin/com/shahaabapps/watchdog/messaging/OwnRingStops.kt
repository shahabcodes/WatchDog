package com.shahaabapps.watchdog.messaging

/**
 * Remembers, for a short while and only in memory, that this phone stopped a ring. The server
 * tells every parent "Leo stopped the ring" whenever a ring ends, whoever ended it: the parent
 * who ended it from here is not told that the child did. Each stop answers for one such notice,
 * and only for [quietMs] after it.
 */
internal class RingStopMemory(private val quietMs: Long = QUIET_MS) {
    private val stops = ArrayDeque<Long>()

    /** This phone stopped a ring at [nowMs]. */
    @Synchronized
    fun stopped(nowMs: Long) {
        stops.addLast(nowMs)
    }

    /** Whether a "stopped the ring" notice that arrives at [nowMs] is about a ring this phone stopped itself. */
    @Synchronized
    fun isOwn(nowMs: Long): Boolean {
        while (stops.isNotEmpty() && nowMs - stops.first() > quietMs) stops.removeFirst()
        return stops.removeFirstOrNull() != null
    }

    private companion object {
        const val QUIET_MS = 30_000L
    }
}

/** The rings this phone stopped lately, shared by the pages that stop one and the push that tells of it. */
internal object OwnRingStops {
    /** The server's name for the notice that a ring ended. */
    const val KIND = "ringStopped"

    val memory = RingStopMemory()
}
