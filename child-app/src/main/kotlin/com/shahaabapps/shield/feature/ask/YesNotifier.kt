package com.shahaabapps.shield.feature.ask

import android.content.Context
import android.content.SharedPreferences
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.MILLIS_PER_HOUR
import com.shahaabapps.shield.R
import org.json.JSONObject

/**
 * Tells the child, wherever they are, when a parent says yes to an ask, gives time unasked,
 * or takes minutes back from an app's extra time. Fed by the same request feed as
 * [NotNowNotifier] and told once in the same way: a watermark of the newest yes already shown
 * survives restarts, and the ends of the running extra time are kept to see one move earlier.
 * It only tells: what is open, and for how long, is decided elsewhere from the same list.
 */
internal object YesNotifier {
    private const val YES_ID = 66
    private const val LESS_ID = 67
    private const val PREFS = "ask_answers"
    private const val KEY_SEEN = "approved_seen_until"
    private const val KEY_ENDS = "grant_ends"
    private const val FRESH_MS = MILLIS_PER_HOUR

    fun onRequests(context: Context, requests: List<TimeRequest>) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        tellYes(context, prefs, requests, now)
        tellLess(context, prefs, requests, now)
    }

    private fun tellYes(context: Context, prefs: SharedPreferences, requests: List<TimeRequest>, now: Long) {
        val seen = prefs.getLong(KEY_SEEN, 0L).takeIf { it > 0L } ?: (now - FRESH_MS)
        val newest = newestYes(requests, seen) ?: return
        prefs.edit().putLong(KEY_SEEN, newest.respondedAtMillis).apply()
        if (!yesIsNews(newest, now, FRESH_MS)) return
        NotNowNotifier.post(context, YES_ID, yesTitle(newest), yesLine(newest))
    }

    private fun tellLess(context: Context, prefs: SharedPreferences, requests: List<TimeRequest>, now: Long) {
        val after = grantEnds(requests)
        // Not known on the first read: that one only sets what later reads are compared with.
        val before = prefs.getString(KEY_ENDS, null)?.let(::decode)
        prefs.edit().putString(KEY_ENDS, encode(after.filterValues { it.untilMillis > now })).apply()
        if (before == null) return
        val cut = timeCuts(before, after, now).maxByOrNull { it.minutes } ?: return
        NotNowNotifier.post(context, LESS_ID, lessTitle(cut), str(R.string.kr_a_parent_changed_today))
    }

    private fun encode(ends: Map<String, GrantEnd>): String = JSONObject().apply {
        ends.forEach { (id, end) -> put(id, JSONObject().put("p", end.appPackage).put("l", end.appLabel).put("u", end.untilMillis)) }
    }.toString()

    private fun decode(json: String): Map<String, GrantEnd>? = runCatching {
        val o = JSONObject(json)
        o.keys().asSequence().associateWith { id ->
            val end = o.getJSONObject(id)
            GrantEnd(end.optString("p"), end.optString("l"), end.optLong("u"))
        }
    }.getOrNull()
}
