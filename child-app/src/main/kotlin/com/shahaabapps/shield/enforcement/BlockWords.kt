package com.shahaabapps.shield.enforcement

import com.shahaabapps.core.model.AppRule
import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.core.model.RequestKind
import com.shahaabapps.core.model.RequestStatus
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.core.model.TimeWindow
import com.shahaabapps.core.ui.text.LockWords
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.R
import com.shahaabapps.shield.feature.ask.grantedMinutes
import com.shahaabapps.shield.feature.kid.longDur

// Words of the closed page that need a number (hours, a limit, how long ago), and the hour without ask
// buttons after "Not now". Nothing here decides what is closed or what an approval opens.

private const val MS_PER_MINUTE = 60_000L
private const val MINUTES_PER_HOUR = 60
private const val MINUTES_PER_DAY = 24 * MINUTES_PER_HOUR
private const val DAYS_PER_WEEK = 7

/** [QUIET_REASON] with the minute of the day the quiet time ends, for the page's words. */
internal fun quietReason(endMinute: Int): String = withFacts(QUIET_REASON, endMinute)

/**
 * A bedtime or school [reason] with the minute of the day apps open again. That is the first minute with no
 * window at all: where school follows straight on bedtime, it is the end of school. Without one in the next
 * day the reason stays as it is. Words only.
 */
internal fun untilOpen(reason: String, focus: FocusSettings, minute: Int, isoDayOfWeek: Int): String {
    val opens = (minute + 1..minute + MINUTES_PER_DAY).firstOrNull { at ->
        val day = if (at < MINUTES_PER_DAY) isoDayOfWeek else isoDayOfWeek % DAYS_PER_WEEK + 1
        !focus.anyActiveAt(at % MINUTES_PER_DAY, day)
    } ?: return reason
    return withFacts(reason, opens % MINUTES_PER_DAY)
}

/**
 * Numbers for the closed page's words ride at the end of a reason: " [960-1200]". Only the
 * words read them ([blockMessage]); what is closed, and what can be asked for, never does.
 */
internal fun withFacts(reason: String, vararg facts: Int): String = "$reason [${facts.joinToString("-")}]"

private val FACTS = Regex("""\[(\d+(?:-\d+)*)]$""")

private fun factsIn(reason: String): List<Int> =
    FACTS.find(reason)?.groupValues?.get(1)?.split('-')?.mapNotNull { it.toIntOrNull() }.orEmpty()

/**
 * A rule's block reason with the numbers its page says: the daily limit's minutes, or the hours
 * the app is open today. The reason still starts as it did, so it is matched as before.
 */
internal fun reasonWithFacts(reason: String?, rule: AppRule, isoDayOfWeek: Int): String? = when {
    reason == null -> null
    reason.startsWith(DAILY_LIMIT_REASON) -> rule.dailyLimitMinutes?.let { withFacts(reason, it) } ?: reason
    reason.startsWith(OUTSIDE_HOURS_REASON) ->
        openHoursToday(rule, isoDayOfWeek)?.let { withFacts(reason, it.startMinuteOfDay, it.endMinuteOfDay) } ?: reason
    else -> reason
}

/**
 * The one stretch the app is open today, where "Open 4 PM to 8 PM." would be the whole truth: a single
 * set of allowed hours, on today, not past midnight, and no closed hours beside it. Otherwise null.
 */
private fun openHoursToday(rule: AppRule, isoDayOfWeek: Int): TimeWindow? {
    val closedHours = rule.lockedHours.isNotEmpty() || rule.scheduleBlocks && rule.schedule.isNotEmpty()
    val open = rule.lockedAllowedHours + if (rule.scheduleBlocks) emptyList() else rule.schedule
    return open.singleOrNull()?.takeIf {
        !closedHours && isoDayOfWeek in it.daysOfWeek && it.startMinuteOfDay < it.endMinuteOfDay
    }
}

/** "Open 4 PM to 8 PM." where the reason carries the hours; the general sentence where it doesn't. */
internal fun openHoursMessage(label: String, reason: String): String {
    val hours = factsIn(reason)
    return if (hours.size == 2) {
        str(R.string.kc3_open_x_to_x, shortClock(hours[0]), shortClock(hours[1]))
    } else {
        str(R.string.kw_block_set_hours, label)
    }
}

/** "You used your 1 h. …" where the reason carries the limit; the general sentence where it doesn't. */
internal fun timeUsedMessage(reason: String): String {
    val limit = factsIn(reason).singleOrNull()?.takeIf { it > 0 } ?: return str(R.string.kv_block_time_used)
    return str(R.string.kc3_you_used_your_x, LockWords.minutes(limit))
}

/** "You set this one yourself. It ends at 6:40 PM.", or without the time where the reason carries none. */
internal fun quietMessage(reason: String): String {
    val end = factsIn(reason).singleOrNull() ?: return str(R.string.kc3_block_quiet)
    return str(R.string.kc3_block_quiet_ends_at_x, shortClock(end))
}

/** "Apps open again at 7 AM. Calls still work.", or without the time where the reason carries none. */
internal fun bedtimeMessage(reason: String): String {
    val opens = factsIn(reason).singleOrNull() ?: return str(R.string.kv_block_bedtime)
    return str(R.string.ks_block_bedtime_until_x, shortClock(opens))
}

/** "Apps open again at 2:45 PM.", or without the time where the reason carries none. */
internal fun schoolMessage(reason: String): String {
    val opens = factsIn(reason).singleOrNull() ?: return str(R.string.kv_block_school)
    return str(R.string.ks_block_school_until_x, shortClock(opens))
}

/** "4 PM", "6:40 PM": the clock without the minutes of a whole hour. */
private fun shortClock(minuteOfDay: Int): String = LockWords.clock(minuteOfDay).replace(":00", "")

/** After a parent's "Not now" the page has no ask buttons for this long. */
internal const val ASK_AGAIN_AFTER_MS = MINUTES_PER_HOUR * MS_PER_MINUTE

/**
 * When a parent last said "Not now" to an ask about this page, however long the page has been up: an ask for
 * this app, or on the Bedtime page ([bedtime]) an ask to stay up. 0 if they haven't. It is the parent's answer
 * time, which this phone cannot write.
 */
internal fun notNowForAskAgain(requests: List<TimeRequest>, pkg: String, bedtime: Boolean): Long =
    requests.filter { r ->
        r.status == RequestStatus.DENIED &&
            (r.appPackage == pkg && pkg.isNotBlank() || bedtime && r.kind == RequestKind.EXTEND_BEDTIME)
    }.maxOfOrNull { it.respondedAtMillis } ?: 0L

/**
 * Whether the ask buttons are left out: for [ASK_AGAIN_AFTER_MS] after a "Not now" at [deniedAt] (0 = none).
 * [now] is trusted time. A clock that reads earlier than the answer also counts as within the hour, so
 * turning the clock back never brings a button back. This only ever takes buttons away.
 */
internal fun askAgainHeld(deniedAt: Long, now: Long): Boolean = deniedAt > 0L && now - deniedAt < ASK_AGAIN_AFTER_MS

/**
 * The start of the sent card's second line: "Just now.", "1 min ago.", "At 4:05 PM." [askedAt] is when the
 * ask was sent (0 = not known yet), stamped by this phone's clock, so [now] is this phone's clock too.
 * Words only.
 */
internal fun sentAgo(askedAt: Long, now: Long): String {
    val minutes = if (askedAt > 0L) (now - askedAt) / MS_PER_MINUTE else 0L
    return when {
        minutes < 1 -> str(R.string.kc3_just_now)
        minutes < MINUTES_PER_HOUR -> str(R.string.kc3_x_min_ago, minutes)
        else -> str(
            R.string.kc3_at_x,
            java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date(askedAt)),
        )
    }
}

/**
 * What the closed page says for the moment after a parent's yes, before it closes as it always has after one:
 * [title] in place of the page's title ("+15 min"; blank keeps the page's own) and [line] under it. Words only.
 */
internal data class SaidYes(val title: String, val line: String)

/** How long the page shows a parent's yes before it closes. It only ever makes the page close later. */
internal const val SAID_YES_MS = 1_500L

/** The asks whose yes gives minutes; the others change a rule, so their yes has no "+15 min". */
private val GIVES_MINUTES =
    setOf(RequestKind.MORE_TIME, RequestKind.UNLOCK_APP, RequestKind.EXTEND_BEDTIME, RequestKind.USE_IN_SCHOOL)

/**
 * The approval [approvedForBlockScreen] counts for this page, for the words of its yes; null where that check
 * counts none. It puts that same check to each ask in turn, so the page never says yes to an ask the check
 * does not count. Words only: whether the page closes is still that check's answer, not this one's.
 */
internal fun yesForBlockScreen(
    requests: List<TimeRequest>,
    pkg: String,
    shownAt: Long,
    now: Long,
    ruleUpdatedAt: Long = 0L,
    stayUp: Boolean = true,
): TimeRequest? = requests.firstOrNull { approvedForBlockScreen(listOf(it), pkg, shownAt, now, ruleUpdatedAt, stayUp) }

/**
 * The words of a parent's yes: "+15 min" over "YouTube is open again" where [grant] gives minutes, the stay-up
 * line for staying up, and "YouTube is open again" alone where it changed a rule. [label] is the page's app,
 * for an ask that names none. Words only.
 */
internal fun saidYesWords(grant: TimeRequest?, label: String): SaidYes {
    val app = grant?.appLabel.orEmpty().ifBlank { label }
    val openAgain = if (app.isBlank()) "" else str(R.string.kv_x_is_open_again, app)
    return when {
        grant == null || grant.kind !in GIVES_MINUTES -> SaidYes(openAgain, "")
        grant.kind == RequestKind.EXTEND_BEDTIME -> SaidYes(plusMinutes(grant), str(R.string.kv_you_can_stay_up))
        else -> SaidYes(plusMinutes(grant), openAgain)
    }
}

private fun plusMinutes(grant: TimeRequest): String = str(R.string.kv_plus_x, longDur(grantedMinutes(grant)))
