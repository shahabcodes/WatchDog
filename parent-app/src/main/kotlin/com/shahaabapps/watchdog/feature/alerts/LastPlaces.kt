package com.shahaabapps.watchdog.feature.alerts

import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

/** Where a device was seen: the saved place it was at ([saved]), or else the street or landmark it was near, by [name]. */
internal data class SeenAt(val saved: Boolean, val name: String)

/** A position older or newer than this, against the moment asked about, says nothing of where they were then. */
internal const val SEEN_FRESH_MS = 10 * 60_000L

/**
 * Where a device was at [atMillis], from the last position known of it (taken at [fixMillis]): the
 * saved [place] it was in, else what it was [near]. Null when neither is known, or when the
 * position is not from about that moment: an old place under "needs help" would mislead.
 */
internal fun seenAt(place: String?, near: String?, fixMillis: Long, atMillis: Long): SeenAt? {
    if (fixMillis <= 0L || abs(atMillis - fixMillis) > SEEN_FRESH_MS) return null
    val saved = place?.trim().orEmpty()
    val street = near?.trim().orEmpty()
    return when {
        saved.isNotEmpty() -> SeenAt(saved = true, name = saved)
        street.isNotEmpty() -> SeenAt(saved = false, name = street)
        else -> null
    }
}

/**
 * Where each device was last seen, in the words Home's cards use ("At School", "Near Al Sadd St"):
 * Home tells it as it reads each position, and the banner over the pages reads it back for
 * "needs help", so nothing more is read from the server. Memory only; cleared on sign-out.
 */
internal object LastPlaces {
    private class Seen(val place: String?, val near: String?, val fixMillis: Long)

    private val seen = ConcurrentHashMap<String, Seen>()

    fun remember(phoneId: String, place: String?, near: String?, fixMillis: Long) {
        seen[phoneId] = Seen(place, near, fixMillis)
    }

    /** Where [phoneId] was at [atMillis], when its last position is from about then. */
    fun at(phoneId: String, atMillis: Long): SeenAt? = seen[phoneId]?.let { seenAt(it.place, it.near, it.fixMillis, atMillis) }

    fun clear() = seen.clear()
}
