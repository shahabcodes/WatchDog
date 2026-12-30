package com.shahaabapps.shield.feature.ask

import com.shahaabapps.core.model.RequestKind
import com.shahaabapps.core.model.RequestStatus
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.MILLIS_PER_MINUTE
import com.shahaabapps.shield.MINUTES_PER_DAY
import com.shahaabapps.shield.MINUTES_PER_HOUR
import com.shahaabapps.shield.R

/** How long an answered "Not now" stays on screen before the ask is forgotten. */
internal const val NOT_NOW_SHOWN_MS = 3 * 60 * 60 * 1000L

/**
 * What the child asked for, in the child's own words ("for 30 more minutes",
 * "to use YouTube"). Follows "You asked …".
 */
internal fun kidAskSummary(r: TimeRequest): String {
    val app = r.appLabel.ifBlank { str(R.string.kc_an_app) }
    return when (r.kind) {
        RequestKind.MORE_TIME -> if (r.appLabel.isNotBlank()) str(
            R.string.k_for_x_more_minutes_of_x,
            r.minutes,
            app,
        ) else str(R.string.k_for_x_more_minutes, r.minutes)
        RequestKind.UNLOCK_APP -> str(R.string.k_to_use_x, app)
        RequestKind.EXTEND_BEDTIME -> str(R.string.k_to_stay_up_x_more_minutes, r.minutes)
        RequestKind.USE_IN_SCHOOL -> str(R.string.k_to_use_x_in_school_time, app)
        RequestKind.SUPERVISED_ACCESS -> str(R.string.k_to_use_x_while_your_parent_sees, app)
        RequestKind.LIFT_HOURS -> str(R.string.k_to_use_x_at_any_time, app)
        RequestKind.ALLOW_INSTALL -> str(R.string.k_to_install_x, app)
    }
}

/** The asks whose "yes" gives time or opens an app for a while (the others change a rule for good). */
private val TIME_GIVING = setOf(RequestKind.MORE_TIME, RequestKind.UNLOCK_APP, RequestKind.EXTEND_BEDTIME, RequestKind.USE_IN_SCHOOL)

private const val DEFAULT_EXTRA_MINUTES = 15
private const val DEFAULT_UNLOCK_MINUTES = 60

/**
 * The newest ask that is approved in [now] and was not approved in [before]; null when [before]
 * is not known yet (so what was approved before the app opened is never announced again).
 */
internal fun newlyGranted(before: List<TimeRequest>?, now: List<TimeRequest>): TimeRequest? {
    if (before == null) return null
    val was = before.filter { it.status == RequestStatus.APPROVED }.map { it.id }.toSet()
    return now.firstOrNull { it.status == RequestStatus.APPROVED && it.kind in TIME_GIVING && it.id !in was }
}

/** The minutes an ask is for: the ones asked, else the phone's own length for its kind. */
private fun askedMinutes(r: TimeRequest): Int = when {
    r.minutes > 0 -> r.minutes
    r.kind == RequestKind.MORE_TIME || r.kind == RequestKind.EXTEND_BEDTIME -> DEFAULT_EXTRA_MINUTES
    else -> DEFAULT_UNLOCK_MINUTES
}

/** How many minutes an approved ask gives, counted the way the phone applies it. */
internal fun grantedMinutes(r: TimeRequest): Int {
    val from = if (r.respondedAtMillis > 0) r.respondedAtMillis else r.createdAtMillis
    val asked = askedMinutes(r)
    if (r.grantUntilMillis <= 0L || from <= 0L) return asked
    return ((r.grantUntilMillis - from + MILLIS_PER_MINUTE / 2) / MILLIS_PER_MINUTE).toInt().coerceAtLeast(1)
}

/**
 * When the time an approved ask gives runs out, counted the way the phone applies it; 0 when
 * it gives no time. For telling the child only: what is open is decided elsewhere.
 */
internal fun grantRunsUntil(r: TimeRequest): Long {
    if (r.status != RequestStatus.APPROVED || r.kind !in TIME_GIVING) return 0L
    val from = if (r.respondedAtMillis > 0) r.respondedAtMillis else r.createdAtMillis
    if (from <= 0L) return 0L
    return if (r.grantUntilMillis > 0L) r.grantUntilMillis else from + askedMinutes(r) * MILLIS_PER_MINUTE
}

/** "Sent just now", "Sent 5 min ago": when a waiting ask went out. */
internal fun sentAgo(createdAtMillis: Long, now: Long = System.currentTimeMillis()): String {
    if (createdAtMillis <= 0L) return str(R.string.kv_sent_just_now)
    val mins = ((now - createdAtMillis) / MILLIS_PER_MINUTE).coerceAtLeast(0L)
    return when {
        mins < 1 -> str(R.string.kv_sent_just_now)
        mins < MINUTES_PER_HOUR -> str(R.string.kv_sent_x_min_ago, mins)
        mins < MINUTES_PER_DAY -> str(R.string.kv_sent_x_h_ago, mins / MINUTES_PER_HOUR)
        else -> str(R.string.kv_sent_x_d_ago, mins / MINUTES_PER_DAY)
    }
}

/** "Asked just now", "Asked 5 min ago", "Asked 2 h ago". */
internal fun askedAgo(createdAtMillis: Long, now: Long = System.currentTimeMillis()): String {
    if (createdAtMillis <= 0L) return str(R.string.k_asked_just_now)
    val mins = ((now - createdAtMillis) / MILLIS_PER_MINUTE).coerceAtLeast(0L)
    return when {
        mins < 1 -> str(R.string.k_asked_just_now)
        mins < MINUTES_PER_HOUR -> str(R.string.k_asked_x_min_ago, mins)
        mins < MINUTES_PER_DAY -> str(R.string.k_asked_x_h_ago, mins / MINUTES_PER_HOUR)
        else -> str(R.string.k_asked_x_d_ago, mins / MINUTES_PER_DAY)
    }
}
