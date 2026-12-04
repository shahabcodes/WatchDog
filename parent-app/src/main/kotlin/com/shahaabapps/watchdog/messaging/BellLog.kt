package com.shahaabapps.watchdog.messaging

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * The bell's short memory of blocked-app attempts ("Leo tried to open Chrome").
 * They arrive only as pushes (the attempt itself is sealed in Firestore and
 * there's no feed to read back), so the push handler notes each one here, in
 * Watch Dog's private storage on this phone. Kept for a week, at most [MAX].
 * Also holds when the parent last cleared the bell, per child.
 */
object BellLog {
    data class Attempt(
        /** The phone the attempt came from. */
        val childId: String,
        val appPackage: String,
        val label: String,
        /** Why it was blocked, in plain words ("Daily limit reached"). */
        val reason: String,
        val atMillis: Long,
        val count: Int,
    )

    /** Bumped on every change, so an open bell updates. */
    val changes = MutableStateFlow(0L)

    private const val PREFS = "bell_log"
    private const val KEY_ATTEMPTS = "attempts"
    private const val KEY_CLEARED = "cleared:"
    private const val MAX = 60
    private const val KEEP_MS = 7 * 24 * 60 * 60 * 1000L

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    @Synchronized
    fun addAttempt(context: Context, attempt: Attempt) {
        val cutoff = System.currentTimeMillis() - KEEP_MS
        // One row per phone and app, like the notification: a later try replaces it.
        val kept = load(context).filterNot {
            it.atMillis < cutoff || (it.childId == attempt.childId && it.appPackage.isNotBlank() && it.appPackage == attempt.appPackage)
        }
        save(context, (listOf(attempt) + kept).sortedByDescending { it.atMillis }.take(MAX))
    }

    /** This child's attempts (any of [phones]) since the bell was last cleared. */
    fun attempts(context: Context, phones: Collection<String>, since: Long): List<Attempt> {
        val cutoff = maxOf(since, System.currentTimeMillis() - KEEP_MS)
        return load(context).filter { it.childId in phones && it.atMillis > cutoff }
    }

    /** When the parent last tapped "Clear all" on [childId]'s bell (0 if never). */
    fun clearedAt(context: Context, childId: String): Long = prefs(context).getLong(KEY_CLEARED + childId, 0L)

    fun markCleared(context: Context, childId: String) {
        prefs(context).edit().putLong(KEY_CLEARED + childId, System.currentTimeMillis()).apply()
        changes.value = changes.value + 1
    }

    /** Signed out: forget it all. */
    fun clear(context: Context) {
        prefs(context).edit().clear().apply()
        changes.value = changes.value + 1
    }

    @Synchronized
    private fun load(context: Context): List<Attempt> = runCatching {
        val arr = JSONArray(prefs(context).getString(KEY_ATTEMPTS, null) ?: return emptyList())
        (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }.map {
            Attempt(
                childId = it.optString("c"),
                appPackage = it.optString("p"),
                label = it.optString("l"),
                reason = it.optString("r"),
                atMillis = it.optLong("t"),
                count = it.optInt("n", 1),
            )
        }
    }.getOrDefault(emptyList())

    private fun save(context: Context, list: List<Attempt>) {
        val arr = JSONArray(
            list.map {
                JSONObject().put("c", it.childId).put("p", it.appPackage).put("l", it.label)
                    .put("r", it.reason).put("t", it.atMillis).put("n", it.count)
            },
        )
        prefs(context).edit().putString(KEY_ATTEMPTS, arr.toString()).apply()
        changes.value = changes.value + 1
    }
}
