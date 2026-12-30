package com.shahaabapps.shield.enforcement

import com.shahaabapps.core.model.AppRule
import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.R

/**
 * What changed between two reads of the parent's rules, in the child's words, so
 * the phone can say so ([RuleChangeNotifier]). Pure: no Android, no storage.
 */
internal object RuleChanges {
    /** The parts of an app's rule a change is told by. */
    data class Mark(val blocked: Boolean, val limitMinutes: Int?, val rest: String) {
        /** False for a rule that restricts nothing (it reads as no rule). */
        val restricts: Boolean get() = blocked || limitMinutes != null || rest != NO_REST
    }

    private val NO_REST = restOf(AppRule())

    private fun restOf(r: AppRule): String = listOf(
        r.schedule, r.scheduleBlocks, r.watchEverySeconds, r.noFloating,
        r.checkPictures, r.pictureLevel, r.pictureHoldMinutes, r.closeWhenHidden,
    ).toString()

    fun mark(rule: AppRule) = Mark(rule.blocked, rule.dailyLimitMinutes, restOf(rule))

    /** The parent's rules by package, without the ones that restrict nothing. */
    fun marks(rules: List<AppRule>): Map<String, Mark> =
        rules.associate { it.packageName to mark(it) }.filterValues { it.restricts }

    /** Bedtime, school and quiet times as one value to compare. */
    fun focusMark(focus: FocusSettings): String = listOf(focus.bedtime, focus.school, focus.quietTimes).toString()

    /** What a parent's "Close apps" did between two reads. */
    enum class Closing { CLOSED, OPENED }

    /**
     * What to tell of a parent's "Close apps", from when it ran until at the last read
     * ([beforeUntil]) and when it runs until now ([afterUntil]); null when a parent changed
     * nothing that still matters at [nowMillis]. A closing that only ran out is not told.
     * This only chooses words: what is closed, and until when, is decided elsewhere.
     */
    fun closing(beforeUntil: Long, afterUntil: Long, nowMillis: Long): Closing? = when {
        afterUntil == beforeUntil -> null
        afterUntil > nowMillis -> Closing.CLOSED
        beforeUntil > nowMillis -> Closing.OPENED
        else -> null
    }

    /** The headline for [what]: "Apps are closed for now" or "Screen time is back". */
    fun closingTitle(what: Closing): String = when (what) {
        Closing.CLOSED -> str(R.string.kw_apps_are_closed_for_now)
        Closing.OPENED -> str(R.string.kr_screen_time_is_back)
    }

    /** The sentence under it; [opensAt] is the time of day the apps open again, as text. */
    fun closingLine(what: Closing, opensAt: String): String = when (what) {
        Closing.CLOSED -> str(R.string.kr_they_open_again_at_x_calls_still_work, opensAt)
        Closing.OPENED -> str(R.string.kr_parent_opened_the_apps_again)
    }

    /** One sentence per app whose rule differs between [old] and [new], by app name. */
    fun describe(old: Map<String, Mark>, new: Map<String, Mark>, label: (String) -> String): List<String> =
        (old.keys + new.keys).mapNotNull { pkg -> change(old[pkg], new[pkg], label(pkg)) }.sorted()

    private fun change(before: Mark?, after: Mark?, app: String): String? = when {
        before == after -> null
        after == null ->
            if (before?.blocked == true) str(R.string.kw_parent_unblocked_x, app) else str(R.string.kw_parent_removed_the_rule_on_x, app)
        before == null -> when {
            after.blocked -> str(R.string.kw_parent_blocked_x, app)
            after.limitMinutes != null && after.rest == NO_REST ->
                str(R.string.kw_parent_set_a_limit_on_x, duration(after.limitMinutes), app)
            else -> str(R.string.kw_parent_set_a_rule_on_x, app)
        }
        before.blocked != after.blocked ->
            if (after.blocked) str(R.string.kw_parent_blocked_x, app) else str(R.string.kw_parent_unblocked_x, app)
        before.limitMinutes != after.limitMinutes ->
            if (after.limitMinutes == null) str(R.string.kw_parent_removed_the_daily_limit_on_x, app)
            else str(R.string.kw_parent_set_a_limit_on_x, duration(after.limitMinutes), app)
        else -> str(R.string.kw_parent_changed_the_rule_on_x, app)
    }

    private const val HOUR = 60

    internal fun duration(minutes: Int): String = when {
        minutes < HOUR -> str(R.string.kc_x_min, minutes)
        minutes % HOUR == 0 -> str(R.string.kw_x_hr, minutes / HOUR)
        else -> str(R.string.kw_x_hr_y_min, minutes / HOUR, minutes % HOUR)
    }
}
