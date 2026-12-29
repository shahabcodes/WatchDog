package com.shahaabapps.shield.feature.ask

import com.shahaabapps.core.model.RequestKind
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
