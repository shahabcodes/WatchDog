package com.shahaabapps.shield.feature.ask

import com.shahaabapps.core.model.RequestKind
import com.shahaabapps.core.model.RequestStatus
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.MILLIS_PER_MINUTE
import com.shahaabapps.shield.R
import com.shahaabapps.shield.feature.kid.longDur

// What to tell the child about a parent's yes, time given unasked, and time taken back.
// Words only: nothing here is read when the phone decides what is open.

/** Time a parent gave without being asked: it was approved the moment it was made. */
internal fun givenUnasked(r: TimeRequest): Boolean =
    r.status == RequestStatus.APPROVED && r.respondedAtMillis > 0 && r.respondedAtMillis == r.createdAtMillis

/** The newest approved ask answered after [seenUntil], or null when there is none. */
internal fun newestYes(requests: List<TimeRequest>, seenUntil: Long): TimeRequest? =
    requests
        .filter { it.status == RequestStatus.APPROVED && it.respondedAtMillis > seenUntil }
        .maxByOrNull { it.respondedAtMillis }

/**
 * Whether the yes [r] is still news at [nowMillis]: time that has already run out is not
 * announced, and neither is an answer older than [freshMs].
 */
internal fun yesIsNews(r: TimeRequest, nowMillis: Long, freshMs: Long): Boolean {
    if (nowMillis - r.respondedAtMillis > freshMs) return false
    val until = grantRunsUntil(r)
    return until == 0L || until > nowMillis
}

/** The headline: "You got 15 min of YouTube", "You can stay up 15 min longer", or "They said yes". */
internal fun yesTitle(r: TimeRequest): String {
    if (grantRunsUntil(r) == 0L) return str(R.string.kq_they_said_yes)
    val length = longDur(grantedMinutes(r))
    return when {
        r.kind == RequestKind.EXTEND_BEDTIME -> str(R.string.kr_you_can_stay_up_x_longer, length)
        r.appLabel.isNotBlank() -> str(R.string.kr_you_got_x_of_x, length, r.appLabel)
        else -> str(R.string.kr_you_got_x, length)
    }
}

/** The line under it: who gave it, or what the child had asked for. */
internal fun yesLine(r: TimeRequest): String = when {
    grantRunsUntil(r) == 0L -> str(R.string.kr_your_parent_said_yes_when_you, kidAskSummary(r))
    givenUnasked(r) -> str(R.string.kr_a_parent_gave_you_more_time)
    else -> str(R.string.kq_they_said_yes)
}

/** Until when one approved ask gives an app extra time. */
internal data class GrantEnd(val appPackage: String, val appLabel: String, val untilMillis: Long)

/** Time a parent took back from an app's running extra time. */
internal data class TimeCut(val appPackage: String, val appLabel: String, val minutes: Int)

/** Every approved ask in [requests] that gives one app time, by the ask's id. */
internal fun grantEnds(requests: List<TimeRequest>): Map<String, GrantEnd> =
    requests
        .filter { it.id.isNotBlank() && it.appPackage.isNotBlank() && grantRunsUntil(it) > 0L }
        .associate { it.id to GrantEnd(it.appPackage, it.appLabel, grantRunsUntil(it)) }

/**
 * The apps whose extra time now ends sooner than it did: an ask in [before] that was still
 * running at [nowMillis] has an earlier end in [after]. The minutes are how much sooner the
 * app's extra time ends, counted from now when it has ended already.
 */
internal fun timeCuts(before: Map<String, GrantEnd>, after: Map<String, GrantEnd>, nowMillis: Long): List<TimeCut> {
    val cut = before.filter { (id, was) ->
        val still = after[id] ?: return@filter false
        was.untilMillis > nowMillis && still.untilMillis < was.untilMillis
    }
    return cut.values.map { it.appPackage }.distinct().mapNotNull { pkg ->
        val oldEnd = before.values.filter { it.appPackage == pkg }.maxOf { it.untilMillis }
        val newEnd = after.values.filter { it.appPackage == pkg }.maxOfOrNull { it.untilMillis } ?: 0L
        val minutes = ((oldEnd - maxOf(newEnd, nowMillis) + MILLIS_PER_MINUTE / 2) / MILLIS_PER_MINUTE).toInt()
        val label = cut.values.first { it.appPackage == pkg }.appLabel
        if (minutes > 0) TimeCut(pkg, label, minutes) else null
    }
}

/** "15 min less of YouTube". */
internal fun lessTitle(cut: TimeCut): String =
    str(R.string.kr_x_less_of_x, longDur(cut.minutes), cut.appLabel.ifBlank { str(R.string.kc_an_app) })
