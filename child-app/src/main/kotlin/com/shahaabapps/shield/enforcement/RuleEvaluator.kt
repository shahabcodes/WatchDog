package com.shahaabapps.shield.enforcement

import com.shahaabapps.core.model.AppRule
import com.shahaabapps.core.model.BlockAttemptReason
import java.util.Calendar

/**
 * Pure decision logic for whether an app should currently be blocked.
 */
object RuleEvaluator {

    /** [kind]: why, for the parent's blocked-app alert (set whenever [block]). */
    data class Decision(val block: Boolean, val reason: String?, val kind: BlockAttemptReason? = null)

    private val ALLOWED = Decision(block = false, reason = null)

    fun evaluate(
        rule: AppRule?,
        usedMinutesToday: Int,
        now: Calendar = Calendar.getInstance(),
    ): Decision {
        if (rule == null) return ALLOWED

        if (rule.blocked) return Decision(true, "This app is blocked", BlockAttemptReason.BLOCKED)

        if (rule.lockedHours.isNotEmpty()) {
            val minuteOfDay = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
            val isoDayOfWeek = toIsoDayOfWeek(now.get(Calendar.DAY_OF_WEEK))
            if (rule.lockedHours.any { it.contains(isoDayOfWeek, minuteOfDay) }) {
                return Decision(true, "Blocked at this time", BlockAttemptReason.HOURS)
            }
        }
        if (rule.lockedAllowedHours.isNotEmpty()) {
            val minuteOfDay = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
            val isoDayOfWeek = toIsoDayOfWeek(now.get(Calendar.DAY_OF_WEEK))
            if (rule.lockedAllowedHours.any { !it.contains(isoDayOfWeek, minuteOfDay) }) {
                return Decision(true, "Outside allowed hours", BlockAttemptReason.HOURS)
            }
        }

        if (rule.schedule.isNotEmpty()) {
            val minuteOfDay = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
            val isoDayOfWeek = toIsoDayOfWeek(now.get(Calendar.DAY_OF_WEEK))
            val insideAnyWindow = rule.schedule.any { it.contains(isoDayOfWeek, minuteOfDay) }
            if (rule.scheduleBlocks) {
                if (insideAnyWindow) return Decision(true, "Blocked at this time", BlockAttemptReason.HOURS)
            } else if (!insideAnyWindow) {
                return Decision(true, "Outside allowed hours", BlockAttemptReason.HOURS)
            }
        }

        val limit = rule.dailyLimitMinutes
        if (limit != null && usedMinutesToday >= limit) {
            return Decision(true, "Daily time limit reached", BlockAttemptReason.LIMIT)
        }

        return ALLOWED
    }

    /** Calendar.SUNDAY=1..SATURDAY=7 -> ISO Monday=1..Sunday=7. */
    private fun toIsoDayOfWeek(calendarDayOfWeek: Int): Int =
        when (calendarDayOfWeek) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            else -> 7 // Sunday
        }
}
