package com.shahaabapps.watchdog.feature.alerts

import com.shahaabapps.core.model.RequestKind
import com.shahaabapps.watchdog.messaging.AskText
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
    Grant.Supervised -> "Allow supervised"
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

/** What was decided on an answered ask: "Not now", "Approved until 2:09 PM" or "Approved". */
internal fun answeredDecision(approved: Boolean, grantUntilMillis: Long): String = when {
    !approved -> "Not now"
    grantUntilMillis > 0 -> "Approved until ${timeLabel(grantUntilMillis)}"
    else -> "Approved"
}

/** "Leo tried to open Chrome", or "Leo updated Chrome" for an update from outside the store. */
internal fun blockedTitle(asker: String, label: String, reason: String): String =
    if (reason == WatchdogMessagingService.UPDATED_OUTSIDE) {
        "$asker updated ${label.ifBlank { "a blocked app" }}"
    } else {
        "$asker tried to open ${label.ifBlank { "a blocked app" }}"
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
