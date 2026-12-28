package com.shahaabapps.watchdog.feature.alerts

import com.shahaabapps.core.model.RequestKind
import com.shahaabapps.watchdog.messaging.AskText
import com.shahaabapps.watchdog.messaging.HIDDEN_CLOSED
import com.shahaabapps.watchdog.messaging.PICTURE_CLOSED
import com.shahaabapps.watchdog.messaging.WatchdogMessagingService
import com.shahaabapps.watchdog.util.MINUTES_PER_HOUR
import com.shahaabapps.watchdog.util.MINUTE_MS
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

// Plain text and choices for the bell (no Compose), so they can be unit tested.

/** How an ask is approved, as picked in the options list. */
internal sealed interface Grant {
    data class For(val minutes: Int) : Grant
    data object Until : Grant
    data object Always : Grant
    data object Supervised : Grant
}

/** Which approve step an ask opens. */
internal enum class ApproveFlow { SUPERVISED, LIFT_HOURS, ALLOW_INSTALL, OPTIONS }

internal fun approveFlowFor(kind: RequestKind): ApproveFlow = when (kind) {
    RequestKind.SUPERVISED_ACCESS -> ApproveFlow.SUPERVISED
    RequestKind.LIFT_HOURS -> ApproveFlow.LIFT_HOURS
    RequestKind.ALLOW_INSTALL -> ApproveFlow.ALLOW_INSTALL
    else -> ApproveFlow.OPTIONS
}

/** How often a supervised app is captured: seconds between shots, and its label. */
internal val WATCH_EVERY_OPTIONS = listOf(300 to "Every 5 min", 60 to "1 a minute", 30 to "2 a minute", 15 to "4 a minute")
internal const val DEFAULT_WATCH_EVERY_SECONDS = 60

/** An ask to unlock a blocked (or new) app can also be allowed for good, or supervised. */
internal fun canApproveForGood(kind: RequestKind, appPackage: String): Boolean =
    kind == RequestKind.UNLOCK_APP && appPackage.isNotBlank()

/** The lengths of time always offered, in minutes. */
private val USUAL_DURATIONS = listOf(15, 30, 60, 120)

/** Asks answered within this many hours read "3 h ago"; older ones show the clock time. */
private const val AGO_HOURS = 6

/** The lengths of time offered: what was asked for (if anything) and the usual few, shortest first. */
internal fun approveDurations(askedMinutes: Int): List<Int> {
    val asked = askedMinutes.takeIf { it > 0 }
    return (listOfNotNull(asked) + USUAL_DURATIONS).distinct().sorted()
}

/** The option selected when the list opens: what one tap on Approve would grant. */
internal fun defaultGrant(kind: RequestKind, minutes: Int): Grant =
    Grant.For(AskText.quickApproveMinutes(kind, minutes))

internal fun approveConfirmText(choice: Grant): String = when (choice) {
    Grant.Always -> "Always allow"
    Grant.Supervised -> "Allow with screenshots"
    else -> "Approve"
}

/** The request card's main button: "Approve 30 min" when one tap grants time. */
internal fun quickApproveLabel(quickMinutes: Int): String =
    if (quickMinutes > 0) "Approve ${AskText.duration(quickMinutes)}" else "Approve"

internal fun liftHoursMessage(appLabel: String): String =
    "${appLabel.ifBlank { "The app" }} will work at any time. Its daily limit, if it has one, stays."

internal fun allowInstallMessage(appLabel: String, phone: String, appPackage: String): String =
    "${appLabel.ifBlank { "The app" }} can then be installed from outside the Play Store" +
        (if (phone.isNotBlank()) " on $phone" else "") +
        ". Only allow apps you trust." +
        (if (appPackage.isNotBlank()) "\n\n$appPackage" else "")

/** "Arrived at Home" for a saved place; a clearly different phrase for an unknown one. */
internal fun placeAlertTitle(entered: Boolean, known: Boolean, placeName: String?): String = when {
    known && placeName != null ->
        if (entered) "Arrived at $placeName" else "Left $placeName"
    else ->
        if (entered) "Arrived at an unknown place" else "Left an unknown place"
}

/**
 * What was decided on an answered ask: "Not now", "Approved for 30 min" (counted
 * from when it was answered, [respondedAtMillis]), "Approved until 9:00 PM" for a
 * longer grant, or "Approved".
 */
internal fun answeredDecision(approved: Boolean, grantUntilMillis: Long, respondedAtMillis: Long = 0L): String = when {
    !approved -> "Not now"
    grantUntilMillis <= 0 -> "Approved"
    isShortGrant(grantUntilMillis, respondedAtMillis) ->
        "Approved for ${AskText.duration(grantMinutes(grantUntilMillis, respondedAtMillis))}"
    else -> "Approved until ${timeLabel(grantUntilMillis)}"
}

/**
 * An answered ask's second line, with one time only: "Approved for 30 min ·
 * 4:40 PM", "Not now · 4:40 PM"; "Approved until 9:00 PM" already says when.
 */
internal fun answeredDetail(
    approved: Boolean,
    grantUntilMillis: Long,
    respondedAtMillis: Long,
    phone: String = "",
    /** Time a parent gave without being asked: nothing was approved, so it says "Given". */
    given: Boolean = false,
): String {
    val until = approved && grantUntilMillis > 0 && !isShortGrant(grantUntilMillis, respondedAtMillis)
    return listOf(
        if (given) "Given" else answeredDecision(approved, grantUntilMillis, respondedAtMillis),
        if (until) "" else timeLabel(respondedAtMillis),
        phone,
    ).filter { it.isNotBlank() }.joinToString(" · ")
}

/** Whole minutes from [fromMillis] to [untilMillis] (0 when the start is unknown). */
private fun grantMinutes(untilMillis: Long, fromMillis: Long): Int =
    if (fromMillis <= 0) 0 else ((untilMillis - fromMillis + MINUTE_MS / 2) / MINUTE_MS).toInt()

private fun isShortGrant(untilMillis: Long, fromMillis: Long): Boolean =
    grantMinutes(untilMillis, fromMillis) in 1..MAX_FOR_MINUTES

/** Grants up to this long read "for 2 hours"; longer ones read "until 9:00 PM". */
private const val MAX_FOR_MINUTES = 240

/**
 * A blocked-app row's title, app first so the list scans by app: "Chrome — tried
 * to open", "Chrome — updated"; "Tried to open a blocked app" when it's unknown.
 */
internal fun blockedTitle(label: String, reason: String): String {
    val updated = reason == WatchdogMessagingService.UPDATED_OUTSIDE
    val picture = reason == PICTURE_CLOSED
    val hidden = reason == HIDDEN_CLOSED
    return when {
        hidden -> if (label.isBlank()) "Private screen in an app" else "$label — private screen"
        label.isBlank() && picture -> "Explicit picture in an app"
        label.isBlank() -> if (updated) "Updated a closed app" else "Tried to open a closed app"
        picture -> "$label — explicit picture"
        updated -> "$label — updated"
        else -> "$label — tried to open"
    }
}

/** "tried 3 times" for a repeated attempt (blank otherwise). */
internal fun attemptsLabel(count: Int, reason: String): String =
    if (count > 1 && reason != WatchdogMessagingService.UPDATED_OUTSIDE) "tried $count times" else ""

/** History split into today's rows (true) and earlier ones (false), each in the given order. */
internal fun <T> groupByToday(
    rows: List<T>,
    today: LocalDate,
    zone: ZoneId = ZoneId.systemDefault(),
    atMillis: (T) -> Long,
): Map<Boolean, List<T>> = rows.groupBy { millisToDate(atMillis(it), zone) == today }

internal fun millisToDate(millis: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate =
    Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

private val clockFmt: DateTimeFormatter get() = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
private val timeFmt: DateTimeFormatter get() = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
private val dateFmt: DateTimeFormatter get() = DateTimeFormatter.ofPattern("MMM d, h:mm a", Locale.getDefault())

internal fun clockLabel(minuteOfDay: Int): String =
    LocalTime.of(minuteOfDay / MINUTES_PER_HOUR, minuteOfDay % MINUTES_PER_HOUR).format(clockFmt)

/** The next time today/tomorrow matching [minuteOfDay], as wall-clock millis. */
internal fun minuteOfDayToFutureMillis(
    minuteOfDay: Int,
    now: Long = System.currentTimeMillis(),
    zone: TimeZone = TimeZone.getDefault(),
): Long {
    val c = Calendar.getInstance(zone)
    c.timeInMillis = now
    c.set(Calendar.HOUR_OF_DAY, minuteOfDay / MINUTES_PER_HOUR)
    c.set(Calendar.MINUTE, minuteOfDay % MINUTES_PER_HOUR)
    c.set(Calendar.SECOND, 0)
    c.set(Calendar.MILLISECOND, 0)
    if (c.timeInMillis <= now) c.add(Calendar.DAY_OF_YEAR, 1)
    return c.timeInMillis
}

/** The minute of the day an hour from [now]: where the "until" time picker starts. */
internal fun minuteOfDayInAnHour(now: Long = System.currentTimeMillis(), zone: TimeZone = TimeZone.getDefault()): Int {
    val c = Calendar.getInstance(zone)
    c.timeInMillis = now
    c.add(Calendar.HOUR_OF_DAY, 1)
    return c.get(Calendar.HOUR_OF_DAY) * MINUTES_PER_HOUR + c.get(Calendar.MINUTE)
}

/** "2:09 PM" today, "Mar 3, 2:09 PM" on another day; blank when unknown. */
internal fun timeLabel(
    millis: Long,
    today: LocalDate = LocalDate.now(),
    zone: ZoneId = ZoneId.systemDefault(),
): String {
    if (millis <= 0) return ""
    val zdt = Instant.ofEpochMilli(millis).atZone(zone)
    return if (zdt.toLocalDate() == today) zdt.format(timeFmt) else zdt.format(dateFmt)
}

/** "just now", "2 min ago", "3 h ago", then the clock time. */
internal fun agoLabel(millis: Long, now: Long): String {
    if (millis <= 0) return ""
    val m = ((now - millis) / MINUTE_MS).coerceAtLeast(0)
    return when {
        m < 1 -> "just now"
        m < MINUTES_PER_HOUR -> "$m min ago"
        m < AGO_HOURS * MINUTES_PER_HOUR -> "${m / MINUTES_PER_HOUR} h ago"
        else -> timeLabel(millis)
    }
}

/** The Inbox's title: what waits for an answer. "Inbox" until the asks have arrived. */
internal fun inboxTitle(waiting: Int, loaded: Boolean): String = when {
    waiting == 1 -> "One thing needs you"
    waiting > 1 -> "$waiting things need you"
    loaded -> "All caught up"
    else -> "Inbox"
}

/** Which rows of the Inbox's history are shown. */
internal enum class InboxFilter(val label: String) {
    ALL("All"),
    ASKS("Asks"),
    BLOCKED("Closed apps"),
    ARRIVALS("Arrivals"),
    ;

    fun shows(row: FeedRow): Boolean = when (this) {
        ALL -> true
        ASKS -> row is FeedRow.Answered
        BLOCKED -> row is FeedRow.Blocked
        ARRIVALS -> row is FeedRow.Place
    }
}
