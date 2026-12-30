package com.shahaabapps.shield.enforcement

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.shahaabapps.core.model.AppRule
import com.shahaabapps.core.model.ChildLock
import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.MainActivity
import com.shahaabapps.shield.R
import com.shahaabapps.shield.SafeNotify
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.text.DateFormat
import java.util.Date

/**
 * Tells the child when a parent sets, changes or removes a restriction: an app's
 * rule, the focus times, "Close apps" (and opening them again), or a restriction
 * the child added themself. The phone shouldn't change how it behaves without
 * saying so. It only tells: nothing here decides what is closed or when.
 *
 * Each read is compared with the last one this phone saw (kept in preferences, so
 * a change made while Shield wasn't running is still told). The first read after
 * install or pairing only sets that baseline. Reads are settled for a few seconds
 * first, so a list that is still loading isn't taken for a removal.
 */
@OptIn(FlowPreview::class)
internal class RuleChangeNotifier(
    private val context: Context,
    private val scope: CoroutineScope,
    private val phoneLocks: PhoneLocks,
    private val appLabel: (String) -> String,
) {
    private val prefs get() = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Packages whose rule change was just told: their removed phone restrictions aren't told again. */
    private val justTold = HashMap<String, Long>()

    fun start(childId: String) {
        scope.launch { phoneLocks.parentRules(childId).debounce(SETTLE_MS).collect { onRules(childId, it) } }
        scope.launch { phoneLocks.parentFocus(childId).debounce(SETTLE_MS).collect { onFocus(childId, it) } }
        scope.launch { phoneLocks.locks(childId).debounce(SETTLE_MS).collect { onLocks(childId, it) } }
    }

    private fun onRules(childId: String, rules: List<AppRule>) {
        val key = "rules_$childId"
        val now = RuleChanges.marks(rules)
        val before = prefs.getString(key, null)?.let(::decodeMarks)
        prefs.edit().putString(key, encodeMarks(now)).apply()
        if (before == null) return
        val lines = RuleChanges.describe(before, now) { pkg ->
            rules.firstOrNull { it.packageName == pkg }?.appLabel?.ifBlank { null } ?: appLabel(pkg)
        }
        if (lines.isEmpty()) return
        val at = System.currentTimeMillis()
        (before.keys + now.keys).filter { before[it] != now[it] }.forEach { justTold[it] = at }
        show(RULES_ID, lines)
    }

    private fun onFocus(childId: String, focus: FocusSettings) {
        val key = "focus_$childId"
        val now = RuleChanges.focusMark(focus)
        val before = prefs.getString(key, null)
        // Until when a parent's "Close apps" ran at the last read; not known on the first one.
        val closedKey = "closed_$childId"
        val closedBefore = if (prefs.contains(closedKey)) prefs.getLong(closedKey, 0L) else null
        prefs.edit().putString(key, now).putLong(closedKey, focus.closedUntilMillis).apply()
        if (before != null && before != now) show(FOCUS_ID, listOf(str(R.string.kw_parent_changed_focus_times)))
        val closing = closedBefore?.let { RuleChanges.closing(it, focus.closedUntilMillis, System.currentTimeMillis()) } ?: return
        // The time of day, written as the closed app's own page writes it.
        val opensAt = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(focus.closedUntilMillis))
        show(CLOSED_ID, listOf(RuleChanges.closingLine(closing, opensAt)), RuleChanges.closingTitle(closing))
    }

    /** Only a parent can remove what the child added, so one that's gone was removed by them. */
    private fun onLocks(childId: String, locks: List<ChildLock>) {
        val key = "locks_$childId"
        val now = JSONObject().apply { locks.forEach { put(it.id, JSONObject().put("p", it.packageName).put("l", it.appLabel)) } }
        val before = prefs.getString(key, null)?.let { runCatching { JSONObject(it) }.getOrNull() }
        prefs.edit().putString(key, now.toString()).apply()
        if (before == null) return
        val at = System.currentTimeMillis()
        val lines = before.keys().asSequence().filter { !now.has(it) }.mapNotNull { id ->
            val gone = before.optJSONObject(id) ?: return@mapNotNull null
            val pkg = gone.optString("p")
            // The parent's rule for the app replaced it, and that was just told.
            if (pkg.isNotBlank() && at - (justTold[pkg] ?: 0L) < SAME_CHANGE_MS) return@mapNotNull null
            val app = gone.optString("l").ifBlank { if (pkg.isBlank()) "" else appLabel(pkg) }
            if (app.isBlank()) {
                str(R.string.kw_parent_removed_a_restriction)
            } else {
                str(R.string.kw_parent_removed_a_restriction_on_x, app)
            }
        }.distinct().toList()
        if (lines.isNotEmpty()) show(LOCKS_ID, lines)
    }

    private fun show(id: Int, lines: List<String>, title: String = str(R.string.kw_your_rules_changed)) {
        val mgr = context.getSystemService(NotificationManager::class.java) ?: return
        // Made again every time: an existing channel only takes the new name and description (the app's language).
        mgr.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, str(R.string.kw_rule_changes), NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = str(R.string.kw_rule_changes_about) },
        )
        val text = if (lines.size > MAX_LINES) {
            str(R.string.kw_parent_changed_x_rules, lines.size)
        } else {
            lines.joinToString("\n")
        }
        val tap = PendingIntent.getActivity(
            context,
            id,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(text.substringBefore('\n'))
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(tap)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        SafeNotify.show(context, id, n)
    }

    private fun encodeMarks(marks: Map<String, RuleChanges.Mark>): String = JSONObject().apply {
        marks.forEach { (pkg, m) ->
            put(pkg, JSONObject().put("b", m.blocked).put("l", m.limitMinutes ?: JSONObject.NULL).put("r", m.rest))
        }
    }.toString()

    private fun decodeMarks(json: String): Map<String, RuleChanges.Mark>? = runCatching {
        val o = JSONObject(json)
        o.keys().asSequence().associateWith { pkg ->
            val m = o.getJSONObject(pkg)
            RuleChanges.Mark(m.optBoolean("b"), if (m.isNull("l")) null else m.optInt("l"), m.optString("r"))
        }
    }.getOrNull()

    private companion object {
        const val PREFS = "rule_changes"
        const val CHANNEL_ID = "rule_changes"
        const val RULES_ID = 62
        const val FOCUS_ID = 63
        const val LOCKS_ID = 64
        const val CLOSED_ID = 65

        /** A read counts once it has stood this long (a list still loading isn't a removal). */
        const val SETTLE_MS = 5_000L

        /** A phone restriction that goes within this of its app's rule change is the same change. */
        const val SAME_CHANGE_MS = 30_000L

        /** More changes than this at once are told as a count. */
        const val MAX_LINES = 4
    }
}
