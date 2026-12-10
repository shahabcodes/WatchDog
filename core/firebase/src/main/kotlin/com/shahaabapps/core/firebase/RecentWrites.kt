package com.shahaabapps.core.firebase

import android.content.Context

/**
 * What this install last wrote where, so a write that wouldn't change anything can
 * be skipped. Each launch used to rewrite the same public key and push token; every
 * such write sat in Firestore's queue and showed "Syncing…" for nothing.
 *
 * A value still counts as written for [REFRESH_MS], after which it's written again,
 * so a document removed on the server (a pruned token, say) comes back within a day.
 */
class RecentWrites(context: Context, name: String) {
    private val prefs = context.getSharedPreferences(name, Context.MODE_PRIVATE)

    /** Whether [value] was written under [key] within the last day. */
    fun isFresh(key: String, value: String, now: Long = System.currentTimeMillis()): Boolean =
        runCatching { isFresh(prefs.getString(key, null), value, now) }.getOrDefault(false)

    /** Records that [value] was written under [key] just now. */
    fun remember(key: String, value: String, now: Long = System.currentTimeMillis()) {
        runCatching { prefs.edit().putString(key, "$value$SEPARATOR$now").apply() }
    }

    /** Forgets [key], so the next write goes through. */
    fun forget(key: String) {
        runCatching { prefs.edit().remove(key).apply() }
    }

    companion object {
        /** How long a remembered write is trusted before it's written again. */
        const val REFRESH_MS = 24L * 60 * 60 * 1000
        private const val SEPARATOR = '|'

        /** The decision, on the stored "value|millis" (pure, for tests). */
        fun isFresh(saved: String?, value: String, now: Long): Boolean {
            if (saved == null) return false
            val at = saved.substringAfterLast(SEPARATOR, "").toLongOrNull() ?: return false
            val stored = saved.substringBeforeLast(SEPARATOR)
            return stored == value && now - at in 0 until REFRESH_MS
        }
    }
}
