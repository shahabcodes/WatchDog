package com.shahaabapps.shield.enforcement

import com.shahaabapps.core.model.AppRule
import com.shahaabapps.core.model.FocusSettings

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

    /** One sentence per app whose rule differs between [old] and [new], by app name. */
    fun describe(old: Map<String, Mark>, new: Map<String, Mark>, label: (String) -> String): List<String> =
        (old.keys + new.keys).mapNotNull { pkg -> change(old[pkg], new[pkg], label(pkg)) }.sorted()

    private fun change(before: Mark?, after: Mark?, app: String): String? = when {
        before == after -> null
        after == null -> if (before?.blocked == true) "Your parent unblocked $app." else "Your parent removed the rule on $app."
        before == null -> when {
            after.blocked -> "Your parent blocked $app."
            after.limitMinutes != null && after.rest == NO_REST ->
                "Your parent set a limit of ${duration(after.limitMinutes)} a day on $app."
            else -> "Your parent set a rule on $app."
        }
        before.blocked != after.blocked -> if (after.blocked) "Your parent blocked $app." else "Your parent unblocked $app."
        before.limitMinutes != after.limitMinutes ->
            if (after.limitMinutes == null) "Your parent removed the daily limit on $app."
            else "Your parent set a limit of ${duration(after.limitMinutes)} a day on $app."
        else -> "Your parent changed the rule on $app."
    }

    private const val HOUR = 60

    internal fun duration(minutes: Int): String = when {
        minutes < HOUR -> "$minutes min"
        minutes % HOUR == 0 -> "${minutes / HOUR} hr"
        else -> "${minutes / HOUR} hr ${minutes % HOUR} min"
    }
}
