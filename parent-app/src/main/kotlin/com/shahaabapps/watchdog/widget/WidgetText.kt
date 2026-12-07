package com.shahaabapps.watchdog.widget

import com.shahaabapps.watchdog.messaging.AskText
import com.shahaabapps.watchdog.util.DAYS_PER_WEEK
import com.shahaabapps.watchdog.util.MINUTES_PER_DAY
import com.shahaabapps.watchdog.util.MINUTES_PER_HOUR
import com.shahaabapps.watchdog.util.MINUTE_MS
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

// Plain text and choices for the home-screen widgets (no Glance or Android),
// so they can be unit tested.

/** Most children shown as avatars across a wide map widget. */
private const val MAX_CHILD_PICKERS = 3

/** At or below this (and not charging) the battery shows as low. */
private const val LOW_BATTERY_PERCENT = 15

/** "just now", "5m ago", "3h ago", "2d ago"; "a while ago" when unknown. */
internal fun ago(millis: Long, now: Long = System.currentTimeMillis()): String {
    if (millis <= 0L) return "a while ago"
    val m = ((now - millis) / MINUTE_MS).coerceAtLeast(0)
    return when {
        m < 1 -> "just now"
        m < MINUTES_PER_HOUR -> "${m}m ago"
        m < MINUTES_PER_DAY -> "${m / MINUTES_PER_HOUR}h ago"
        else -> "${m / MINUTES_PER_DAY}d ago"
    }
}

/**
 * A clock time ("2:41 PM", "Mon 2:41 PM", "Mar 3"). A widget is only redrawn on
 * a refresh, so "just now" would stay on screen long after it stopped being true.
 */
internal fun clock(
    millis: Long,
    today: LocalDate = LocalDate.now(),
    zone: ZoneId = ZoneId.systemDefault(),
): String {
    if (millis <= 0L) return ""
    val at = Instant.ofEpochMilli(millis).atZone(zone)
    val time = at.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
    return when {
        at.toLocalDate() == today -> time
        at.toLocalDate().isAfter(today.minusDays(DAYS_PER_WEEK - 1L)) ->
            at.format(DateTimeFormatter.ofPattern("EEE")) + " " + time
        else -> at.format(DateTimeFormatter.ofPattern("MMM d"))
    }
}

/** The avatar's letter: the name's first, upper-cased, or "?" without one. */
internal fun avatarInitial(name: String): String = name.trim().take(1).uppercase().ifBlank { "?" }

// ---------------------------------------------------------------- map

/** The child the map widget shows: the one picked, else the first. */
internal fun shownChild(children: List<WidgetChild>, chosenId: String?): WidgetChild? =
    children.firstOrNull { it.id == chosenId } ?: children.firstOrNull()

/** The child after the one shown (wrapping round); null when there are none. */
internal fun nextChildId(children: List<WidgetChild>, shownId: String?): String? {
    if (children.isEmpty()) return null
    val current = children.indexOfFirst { it.id == shownId }.coerceAtLeast(0)
    return children[(current + 1) % children.size].id
}

/** Two or three children fit as avatars across a wide map; more, or a narrow one, step with an arrow. */
internal fun showChildPickers(narrow: Boolean, children: Int): Boolean = !narrow && children in 2..MAX_CHILD_PICKERS

/**
 * When the shown location was taken ("Seen 2:41 PM"), or that there's none yet.
 * "Seen" stays in the small widget too: a bare time didn't say what it was.
 */
internal fun seenLine(child: WidgetChild, narrow: Boolean, clockText: (Long) -> String = { clock(it) }): String = when {
    child.latitude == null -> if (narrow) "No location yet" else "Waiting for a location"
    else -> "Seen ${clockText(child.locationAtMillis)}"
}

/** A location older than this is called out (amber), as the app's map does. */
private const val STALE_LOCATION_MS = 10 * MINUTE_MS

/** The shown location is old enough to be called out. */
internal fun isLocationStale(child: WidgetChild, now: Long = System.currentTimeMillis()): Boolean =
    child.latitude != null && child.locationAtMillis > 0 && now - child.locationAtMillis > STALE_LOCATION_MS

/**
 * A name short enough for the map widget's bottom row ([max] characters, then
 * "…"), so a long one can't crowd out the battery. The widget can't ellipsize by itself.
 */
internal fun fitName(name: String, max: Int): String {
    val trimmed = name.trim()
    return if (trimmed.length <= max) trimmed else trimmed.take(max - 1).trimEnd() + "…"
}

internal fun isBatteryLow(child: WidgetChild): Boolean = child.batteryPercent <= LOW_BATTERY_PERCENT && !child.charging

internal fun batteryDescription(child: WidgetChild): String =
    "Battery ${child.batteryPercent}%" + if (child.charging) ", charging" else ""

// ---------------------------------------------------------------- new apps

/** An app's state, as the widget colours it. */
internal enum class AppTone { BLOCKED, REVIEW, MUTED }

internal fun appTone(app: WidgetApp): AppTone = when {
    app.blocked -> AppTone.BLOCKED
    app.pending -> AppTone.REVIEW
    else -> AppTone.MUTED
}

/** The line under a tile in the short (4 x 2) look: its state, else when it arrived. */
internal fun appTileLine(app: WidgetApp, now: Long = System.currentTimeMillis()): String = when {
    app.blocked -> "Blocked"
    app.pending -> "Review"
    else -> ago(app.installedAtMillis, now)
}

/** The line under an app in the list: narrow ones show its state or whose it is. */
internal fun appListLine(app: WidgetApp, narrow: Boolean, now: Long = System.currentTimeMillis()): String = when {
    narrow && app.blocked -> "Blocked"
    narrow && app.pending -> "To review"
    narrow -> app.childName
    else -> "${app.childName} · ${ago(app.installedAtMillis, now)}"
}

/** The list line's colour: the state on a narrow widget, else muted. */
internal fun appListTone(app: WidgetApp, narrow: Boolean): AppTone =
    if (narrow) appTone(app) else AppTone.MUTED

internal fun appsSubtitle(narrow: Boolean, toReview: Int): String? =
    if (narrow) null else if (toReview > 0) "$toReview waiting for your review" else "Installed in the last 14 days"

// ---------------------------------------------------------------- requests

/** "+2 more" for the asks not shown beside the first; null when it's the only one. */
internal fun moreLabel(total: Int): String? = if (total > 1) "+${total - 1} more" else null

internal fun requestsWaiting(n: Int): String = if (n == 1) "1 ask waiting" else "$n asks waiting"

internal fun requestsNoun(n: Int): String = if (n == 1) "request" else "requests"

/** What Approve says (and grants with one tap): "Approve for 30 min", or plain "Approve". */
internal fun widgetApproveLabel(approveMinutes: Int): String =
    if (approveMinutes > 0) "Approve for ${AskText.duration(approveMinutes)}" else "Approve"
