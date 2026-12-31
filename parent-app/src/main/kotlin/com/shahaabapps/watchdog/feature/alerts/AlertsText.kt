package com.shahaabapps.watchdog.feature.alerts

import com.shahaabapps.core.model.RequestKind
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.usage.commaJoined
import com.shahaabapps.watchdog.messaging.AskText
import com.shahaabapps.watchdog.messaging.HIDDEN_CLOSED
import com.shahaabapps.watchdog.messaging.PICTURE_CLOSED
import com.shahaabapps.watchdog.messaging.WatchdogMessagingService
import com.shahaabapps.watchdog.util.MINUTES_PER_HOUR
import com.shahaabapps.watchdog.util.MINUTE_MS
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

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
internal val WATCH_EVERY_OPTIONS = listOf(300 to str(R.string.p_every_5_min), 60 to str(
    R.string.p_t_1_a_minute,
), 30 to str(R.string.p_t_2_a_minute), 15 to str(R.string.p_t_4_a_minute))
internal const val DEFAULT_WATCH_EVERY_SECONDS = 60

/** An ask to unlock a blocked (or new) app can also be allowed for good, or supervised. */
internal fun canApproveForGood(kind: RequestKind, appPackage: String): Boolean =
    kind == RequestKind.UNLOCK_APP && appPackage.isNotBlank()

/** The lengths of time always offered, in minutes. */
private val USUAL_DURATIONS = listOf(15, 30, 60, 120)

/** The lengths of time offered: what was asked for (if anything) and the usual few, shortest first. */
internal fun approveDurations(askedMinutes: Int): List<Int> {
    val asked = askedMinutes.takeIf { it > 0 }
    return (listOfNotNull(asked) + USUAL_DURATIONS).distinct().sorted()
}

/** The option selected when the list opens: what one tap on Approve would grant. */
internal fun defaultGrant(kind: RequestKind, minutes: Int): Grant =
    Grant.For(AskText.quickApproveMinutes(kind, minutes))

internal fun approveConfirmText(choice: Grant): String = when (choice) {
    Grant.Always -> str(R.string.p_always_allow)
    Grant.Supervised -> str(R.string.p_allow_with_screenshots)
    else -> str(R.string.p_approve)
}

/** The request card's main button: "Approve 30 min" when one tap grants time. */
internal fun quickApproveLabel(quickMinutes: Int): String =
    if (quickMinutes > 0) str(R.string.py_allow_x, AskText.duration(quickMinutes)) else str(R.string.py_look)

/**
 * A length of time as the ask's own page writes it on its number and its button: "15 min", "1 h", "2 h",
 * "1 h 30 min". Whole hours are short there; everywhere else they are "1 hour" ([AskText.duration]).
 */
internal fun giveLength(minutes: Int): String =
    if (minutes >= MINUTES_PER_HOUR && minutes % MINUTES_PER_HOUR == 0) {
        str(R.string.px_x_h, minutes / MINUTES_PER_HOUR)
    } else {
        AskText.duration(minutes)
    }

/** A waiting ask in a sentence, as the prototype's card says it: "Leo asks for 15 more minutes of YouTube". */
internal fun askLine(asker: String, kind: RequestKind, appLabel: String, minutes: Int): String {
    val app = appLabel.ifBlank { str(R.string.pb_an_app) }
    return when (kind) {
        RequestKind.MORE_TIME -> str(R.string.py_x_asks_for_x_more_minutes_of_x, asker, minutes, app)
        RequestKind.UNLOCK_APP -> str(R.string.py_x_asks_to_open_x, asker, app)
        RequestKind.EXTEND_BEDTIME -> str(R.string.py_x_asks_to_stay_up_x_more_minutes, asker, minutes)
        RequestKind.USE_IN_SCHOOL -> str(R.string.py_x_asks_to_use_x_during_school, asker, app)
        RequestKind.SUPERVISED_ACCESS -> str(R.string.py_x_asks_to_use_x_with_screenshots, asker, app)
        RequestKind.LIFT_HOURS -> str(R.string.py_x_asks_to_use_x_outside_its_hours, asker, app)
        RequestKind.ALLOW_INSTALL -> str(R.string.py_x_asks_to_install_x, asker, app)
    }
}

/** Under an ask: how long ago, and on which device when it says ("3 min ago, on Tablet"). */
internal fun askWhen(createdAtMillis: Long, now: Long, phone: String): String =
    listOf(
        agoLabel(createdAtMillis, now).replaceFirstChar { it.uppercase() },
        if (phone.isBlank()) "" else str(R.string.pg_on_x, phone),
    ).filter { it.isNotBlank() }.commaJoined()

/**
 * A closed-app row as the prototype words it: "Leo tried TikTok", "Leo tried
 * TikTok, 3 times". Rows that are not a plain try (an update, a picture, a
 * private screen, an app without a name) keep [blockedTitle].
 */
internal fun triedLine(asker: String, label: String, reason: String, count: Int): String {
    val plainTry = label.isNotBlank() && reason != WatchdogMessagingService.UPDATED_OUTSIDE &&
        reason != PICTURE_CLOSED && reason != HIDDEN_CLOSED
    return when {
        !plainTry -> blockedTitle(label, reason)
        count > 1 -> str(R.string.py_x_tried_x_x_times, asker, label, count)
        else -> str(R.string.py_x_tried_x, asker, label)
    }
}

/** The time at the end of an answered ask's row; blank when its line already says "until 9:00 PM". */
internal fun answeredTime(approved: Boolean, grantUntilMillis: Long, respondedAtMillis: Long): String {
    val until = approved && grantUntilMillis > 0 && !isShortGrant(grantUntilMillis, respondedAtMillis)
    return if (until || respondedAtMillis <= 0) "" else timeLabel(respondedAtMillis)
}

internal fun liftHoursMessage(appLabel: String): String =
    str(R.string.pb_x_will_work_at_any_time, appLabel.ifBlank { str(R.string.p_the_app) })

internal fun allowInstallMessage(appLabel: String, phone: String, appPackage: String): String {
    val app = appLabel.ifBlank { str(R.string.p_the_app) }
    val where = if (phone.isNotBlank()) {
        str(R.string.pb_x_can_then_be_installed_on_x, app, phone)
    } else {
        str(R.string.pb_x_can_then_be_installed, app)
    }
    return where + str(R.string.p_only_allow_apps_you_trust) + (if (appPackage.isNotBlank()) "\n\n$appPackage" else "")
}

/** "Arrived at Home" for a saved place; a clearly different phrase for an unknown one. */
internal fun placeAlertTitle(entered: Boolean, known: Boolean, placeName: String?): String = when {
    known && placeName != null ->
        if (entered) str(R.string.p_arrived_at_x, placeName) else str(R.string.p_left_x, placeName)
    else ->
        if (entered) str(R.string.p_arrived_at_an_unknown_place) else str(R.string.p_left_an_unknown_place)
}

/**
 * What was decided on an answered ask: "Not now", "Approved for 30 min" (counted
 * from when it was answered, [respondedAtMillis]), "Approved until 9:00 PM" for a
 * longer grant, or "Approved".
 */
internal fun answeredDecision(approved: Boolean, grantUntilMillis: Long, respondedAtMillis: Long = 0L): String = when {
    !approved -> str(R.string.p_not_now)
    grantUntilMillis <= 0 -> str(R.string.p_approved)
    isShortGrant(grantUntilMillis, respondedAtMillis) ->
        str(R.string.p_approved_for_x, AskText.duration(grantMinutes(grantUntilMillis, respondedAtMillis)))
    else -> str(R.string.p_approved_until_x, timeLabel(grantUntilMillis))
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
    /** False where the row shows the time at its end (see [answeredTime]). */
    withTime: Boolean = true,
): String {
    val until = approved && grantUntilMillis > 0 && !isShortGrant(grantUntilMillis, respondedAtMillis)
    return listOf(
        if (given) str(R.string.pb_given) else answeredDecision(approved, grantUntilMillis, respondedAtMillis),
        if (until || !withTime) "" else timeLabel(respondedAtMillis),
        phone,
    ).filter { it.isNotBlank() }.joinToString(" · ")
}

/**
 * Under an answered ask in the Inbox, as the prototype says it: "You said yes, 15 min", "You said
 * yes, until 9:00 PM" for a longer yes, "You said yes" for one with no end, "You said not now".
 * Time a parent gave without being asked ([given]) says "Given". The [phone] it was on follows.
 */
internal fun youSaid(
    approved: Boolean,
    grantUntilMillis: Long,
    respondedAtMillis: Long,
    phone: String = "",
    given: Boolean = false,
): String {
    val said = when {
        given -> str(R.string.pb_given)
        !approved -> str(R.string.qk_you_said_not_now)
        grantUntilMillis <= 0 -> str(R.string.qk_you_said_yes)
        isShortGrant(grantUntilMillis, respondedAtMillis) ->
            str(R.string.qk_you_said_yes_x, AskText.duration(grantMinutes(grantUntilMillis, respondedAtMillis)))
        else -> str(R.string.qk_you_said_yes_until_x, timeLabel(grantUntilMillis))
    }
    return listOf(said, phone).filter { it.isNotBlank() }.joinToString(" \u00b7 ")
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
        hidden -> if (label.isBlank()) str(R.string.p_private_screen_in_an_app) else str(R.string.p_x_private_screen, label)
        label.isBlank() && picture -> str(R.string.p_explicit_picture_in_an_app)
        label.isBlank() -> if (updated) str(R.string.p_updated_a_closed_app) else str(R.string.p_tried_to_open_a_closed_app)
        picture -> str(R.string.p_x_explicit_picture, label)
        updated -> str(R.string.p_x_updated, label)
        else -> str(R.string.p_x_tried_to_open, label)
    }
}

/** "tried 3 times" for a repeated attempt (blank otherwise). */
internal fun attemptsLabel(count: Int, reason: String): String =
    if (count > 1 && reason != WatchdogMessagingService.UPDATED_OUTSIDE) str(R.string.p_tried_x_times, count) else ""

/** History split into today's rows (true) and earlier ones (false), each in the given order. */
internal fun <T> groupByToday(
    rows: List<T>,
    today: LocalDate,
    zone: ZoneId = ZoneId.systemDefault(),
    atMillis: (T) -> Long,
): Map<Boolean, List<T>> = rows.groupBy { millisToDate(atMillis(it), zone) == today }

/** The part of the day a moment falls in: before noon, before five, or after. */
internal enum class DayPart {
    MORNING,
    AFTERNOON,
    EVENING,
    ;

    val label: String
        get() = when (this) {
            MORNING -> str(R.string.inbox_morning)
            AFTERNOON -> str(R.string.inbox_afternoon)
            EVENING -> str(R.string.inbox_evening)
        }
}

private const val NOON_HOUR = 12
private const val EVENING_HOUR = 17

internal fun dayPart(millis: Long, zone: ZoneId = ZoneId.systemDefault()): DayPart {
    val hour = Instant.ofEpochMilli(millis).atZone(zone).hour
    return when {
        hour < NOON_HOUR -> DayPart.MORNING
        hour < EVENING_HOUR -> DayPart.AFTERNOON
        else -> DayPart.EVENING
    }
}

/** One day's rows under "Evening", "Afternoon" and "Morning", in the order the rows come in. */
internal fun <T> groupByDayPart(
    rows: List<T>,
    zone: ZoneId = ZoneId.systemDefault(),
    atMillis: (T) -> Long,
): List<Pair<DayPart, List<T>>> = rows.groupBy { dayPart(atMillis(it), zone) }.toList()

/** The Inbox's title: what waits for an answer. "Inbox" until the asks have arrived. */
internal fun inboxTitle(waiting: Int, loaded: Boolean): String = when {
    waiting == 1 -> str(R.string.p_one_thing_needs_you)
    waiting > 1 -> str(R.string.p_x_things_need_you, waiting)
    loaded -> str(R.string.p_all_caught_up)
    else -> str(R.string.p_inbox)
}

/** Which rows of the Inbox's history are shown. */
internal enum class InboxFilter(val label: String) {
    ALL(str(R.string.p_all)),
    ASKS(str(R.string.p_asks)),
    BLOCKED(str(R.string.p_closed_apps)),
    ARRIVALS(str(R.string.p_arrivals)),

    /** What needs a look on the child's devices now. Nothing of the history is an alert, so no row shows under it. */
    ALERTS(str(R.string.ph_alerts)),
    ;

    fun shows(row: FeedRow): Boolean = when (this) {
        ALL -> true
        ASKS -> row is FeedRow.Answered || row is FeedRow.Message
        BLOCKED -> row is FeedRow.Blocked
        ARRIVALS -> row is FeedRow.Place
        ALERTS -> false
    }

    /** Whether the asks waiting for an answer show under this chip. */
    val showsAsks: Boolean get() = this == ALL || this == ASKS

    /** Whether what needs a look on the devices shows under this chip. */
    val showsNotices: Boolean get() = this == ALL || this == ALERTS
}
