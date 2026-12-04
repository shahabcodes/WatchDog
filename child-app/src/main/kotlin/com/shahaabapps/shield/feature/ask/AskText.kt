package com.shahaabapps.shield.feature.ask

import com.shahaabapps.core.model.RequestKind
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.shield.MILLIS_PER_MINUTE
import com.shahaabapps.shield.MINUTES_PER_DAY
import com.shahaabapps.shield.MINUTES_PER_HOUR

/** How long an answered "Not now" stays on screen before the ask is forgotten. */
internal const val NOT_NOW_SHOWN_MS = 3 * 60 * 60 * 1000L

/**
 * What the child asked for, in the child's own words ("for 30 more minutes",
 * "to use YouTube"). Follows "You asked …".
 */
internal fun kidAskSummary(r: TimeRequest): String {
    val app = r.appLabel.ifBlank { "an app" }
    return when (r.kind) {
        RequestKind.MORE_TIME -> if (r.appLabel.isNotBlank()) "for ${r.minutes} more minutes of $app" else "for ${r.minutes} more minutes"
        RequestKind.UNLOCK_APP -> "to use $app"
        RequestKind.EXTEND_BEDTIME -> "to stay up ${r.minutes} more minutes"
        RequestKind.USE_IN_SCHOOL -> "to use $app in school time"
        RequestKind.SUPERVISED_ACCESS -> "to use $app while your parent sees screenshots"
        RequestKind.LIFT_HOURS -> "to use $app at any time"
        RequestKind.ALLOW_INSTALL -> "to install $app"
    }
}

/** "Asked just now", "Asked 5 min ago", "Asked 2 h ago". */
internal fun askedAgo(createdAtMillis: Long, now: Long = System.currentTimeMillis()): String {
    if (createdAtMillis <= 0L) return "Asked just now"
    val mins = ((now - createdAtMillis) / MILLIS_PER_MINUTE).coerceAtLeast(0L)
    return when {
        mins < 1 -> "Asked just now"
        mins < MINUTES_PER_HOUR -> "Asked $mins min ago"
        mins < MINUTES_PER_DAY -> "Asked ${mins / MINUTES_PER_HOUR} h ago"
        else -> "Asked ${mins / MINUTES_PER_DAY} d ago"
    }
}
