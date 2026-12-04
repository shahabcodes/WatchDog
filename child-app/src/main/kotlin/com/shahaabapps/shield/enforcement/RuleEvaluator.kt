package com.shahaabapps.shield.enforcement

import com.shahaabapps.core.model.AppRule
import com.shahaabapps.core.model.BlockAttemptReason
import com.shahaabapps.core.model.TimeWindow
import com.shahaabapps.shield.minuteOfDay
import java.time.DayOfWeek
import java.util.Calendar

/**
 * Pure decision logic for whether an app should currently be blocked.
 */
object RuleEvaluator {

    /** [kind]: why, for the parent's blocked-app alert (set whenever [block]). */
    data class Decision(val block: Boolean, val reason: String?, val kind: BlockAttemptReason? = null)

    private val ALLOWED = Decision(block = false, reason = null)
    private val BLOCKED_AT_THIS_TIME = Decision(true, "Blocked at this time", BlockAttemptReason.HOURS)
    private val OUTSIDE_ALLOWED_HOURS = Decision(true, "Outside allowed hours", BlockAttemptReason.HOURS)

    fun evaluate(
        rule: AppRule?,
        usedMinutesToday: Int,
        now: Calendar = Calendar.getInstance(),
    ): Decision {
        if (rule == null) return ALLOWED

        if (rule.blocked) return Decision(true, "This app is blocked", BlockAttemptReason.BLOCKED)

        return hoursDecision(rule, now) ?: limitDecision(rule, usedMinutesToday) ?: ALLOWED
    }

    /** Blocked by the rule's set hours (blocked hours, allowed hours or schedule) at [now], else null. */
    private fun hoursDecision(rule: AppRule, now: Calendar): Decision? {
        val minuteOfDay = minuteOfDay(now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE))
        val isoDayOfWeek = toIsoDayOfWeek(now.get(Calendar.DAY_OF_WEEK))
        val inside = { window: TimeWindow -> window.contains(isoDayOfWeek, minuteOfDay) }
        return when {
            rule.lockedHours.any(inside) -> BLOCKED_AT_THIS_TIME
            rule.lockedAllowedHours.any { !inside(it) } -> OUTSIDE_ALLOWED_HOURS
            rule.schedule.isEmpty() -> null
            rule.scheduleBlocks -> BLOCKED_AT_THIS_TIME.takeIf { rule.schedule.any(inside) }
            else -> OUTSIDE_ALLOWED_HOURS.takeIf { rule.schedule.none(inside) }
        }
    }

    private fun limitDecision(rule: AppRule, usedMinutesToday: Int): Decision? {
        val limit = rule.dailyLimitMinutes ?: return null
        return if (usedMinutesToday >= limit) Decision(true, "Daily time limit reached", BlockAttemptReason.LIMIT) else null
    }

    /** Calendar.SUNDAY=1..SATURDAY=7 -> ISO Monday=1..Sunday=7. */
    private fun toIsoDayOfWeek(calendarDayOfWeek: Int): Int =
        when (calendarDayOfWeek) {
            Calendar.MONDAY -> DayOfWeek.MONDAY
            Calendar.TUESDAY -> DayOfWeek.TUESDAY
            Calendar.WEDNESDAY -> DayOfWeek.WEDNESDAY
            Calendar.THURSDAY -> DayOfWeek.THURSDAY
            Calendar.FRIDAY -> DayOfWeek.FRIDAY
            Calendar.SATURDAY -> DayOfWeek.SATURDAY
            else -> DayOfWeek.SUNDAY
        }.value
}
