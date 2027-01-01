package com.shahaabapps.watchdog.feature.home

import com.shahaabapps.core.firebase.request.givenByParent
import com.shahaabapps.core.model.DeviceKind
import com.shahaabapps.core.model.RequestKind
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.core.ui.text.amPm
import com.shahaabapps.core.ui.text.shortDuration
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.alerts.attemptsLabel
import com.shahaabapps.watchdog.feature.alerts.blockedTitle
import com.shahaabapps.watchdog.feature.alerts.triedLine
import com.shahaabapps.watchdog.feature.overview.ProtectionGap
import com.shahaabapps.watchdog.feature.overview.joinNames
import com.shahaabapps.watchdog.messaging.BellLog

// The words on Home, kept apart from the screen so they can be tested.

/** Where one child is, as far as this phone knows. */
internal data class Whereabouts(
    val name: String,
    /** False until a position has arrived (or was remembered from last time). */
    val known: Boolean,
    /** The saved place they are inside, if any. */
    val place: String? = null,
    /** That place is their home. */
    val home: Boolean = false,
    /** The street or landmark they are near, when at no saved place. */
    val near: String? = null,
    /** Their bedtime is on now. */
    val inBed: Boolean = false,
    /** They only have a computer, which has no place to send: nothing is being looked for. */
    val noPlace: Boolean = false,
)

/** A saved place counts as home by its icon or its name. */
internal fun isHomePlace(name: String, icon: String): Boolean =
    icon == "home" || name.trim().equals("home", ignoreCase = true)

/** "Good evening, Nadia": by the hour, with the parent's first name once it is known. */
internal fun greeting(hour: Int, parentName: String?): String {
    val part = when (hour) {
        in MORNING_FROM until NOON -> str(R.string.p_good_morning)
        in NOON until EVENING_FROM -> str(R.string.p_good_afternoon)
        else -> str(R.string.p_good_evening)
    }
    val first = parentName?.trim()?.substringBefore(' ').orEmpty()
    return if (first.isEmpty()) part else str(R.string.pz_x_comma_x, part, first)
}

/** The line under a child's name on their card. */
internal fun placeLine(where: Whereabouts): String = when {
    where.noPlace -> str(R.string.pw_computer)
    !where.known -> str(R.string.p_finding)
    where.home -> str(R.string.p_at_home)
    where.place != null -> str(R.string.p_at_x, where.place)
    where.near != null -> str(R.string.p_near_x, where.near)
    else -> str(R.string.p_out)
}

/**
 * Home's headline. One or two children by name ("Leo is home, Emma is at
 * Grandma's"); a larger family by what stands out ("Omar is at football, the
 * others are home", "Nobody is home yet", "1 at home, 2 out"). Children whose
 * position has not arrived are left out rather than called "out".
 */
internal fun headline(children: List<Whereabouts>): String {
    val placed = children.filter { !it.noPlace }
    if (placed.isEmpty()) return joinNames(children.map { it.name })
    if (placed.size < children.size) return headline(placed)
    val known = children.filter { it.known }
    val out = known.filter { !it.home }
    val allInBed = known.isNotEmpty() && known.all { it.inBed }
    return when {
        children.isEmpty() -> ""
        known.isEmpty() -> if (children.size == 1) str(R.string.p_finding_x, children[0].name) else str(R.string.p_finding_everyone)
        known.size == 1 ->
            if (allInBed) str(R.string.p_x_is_in_bed, known[0].name) else str(R.string.pb_x_is_x, known[0].name, where(known[0]))
        allInBed -> str(R.string.p_everyone_is_in_bed)
        else -> familyHeadline(known, out)
    }
}

/** The headline for two or more children whose places are known. */
private fun familyHeadline(known: List<Whereabouts>, out: List<Whereabouts>): String {
    return when {
        out.isEmpty() -> if (known.size == 2) str(R.string.p_both_are_home) else str(R.string.p_everyone_is_home)
        known.all { where(it) == where(known[0]) } ->
            if (known.size == 2) str(R.string.pb_both_are_x, where(known[0])) else str(R.string.pb_everyone_is_x, where(known[0]))
        known.size == 2 -> str(R.string.p_x_is_x_x_is_x, known[0].name, where(known[0]), known[1].name, where(known[1]))
        out.size == known.size -> str(R.string.p_nobody_is_home_yet)
        out.size == 1 -> str(R.string.p_x_is_x_the_others_are_home, out[0].name, where(out[0]))
        else -> str(R.string.p_x_at_home_x_out, known.size - out.size, out.size)
    }
}

/** "home", "at Grandma's", "out". The street they are near is on their card: it is too long for a headline. */
private fun where(where: Whereabouts): String = when {
    where.home -> str(R.string.pb_where_home)
    where.place != null -> str(R.string.pb_where_at_x, where.place)
    else -> str(R.string.pb_where_out)
}

/** What closes a child's apps right now. */
internal enum class FocusKind { BEDTIME, SCHOOL, QUIET, CLOSED }

/** A bedtime, school time or quiet time that is on now, and the minute of the day it ends. */
internal data class FocusNow(val kind: FocusKind, val untilMinute: Int)

/** The two lines under a child's name on their card. */
internal data class CardLines(val second: String, val third: String)

/**
 * A card's lines: during bedtime or school what is on and until when; otherwise
 * where they are and the time left today across the apps that have a limit.
 * [leftMinutes] and [hasLimits] are null until the rules and today's use are known:
 * the third line then stays empty, never "No limits".
 */
internal fun cardLines(where: Whereabouts, focus: FocusNow?, leftMinutes: Int?, hasLimits: Boolean?): CardLines {
    if (focus != null) {
        val what = when (focus.kind) {
            FocusKind.BEDTIME -> str(R.string.p_bedtime)
            FocusKind.SCHOOL -> str(R.string.p_school_time)
            FocusKind.QUIET -> str(R.string.p_quiet_time)
            FocusKind.CLOSED -> str(R.string.p_apps_closed)
        }
        return CardLines(what, str(R.string.pb_until_x, clock(focus.untilMinute)))
    }
    val third = when {
        hasLimits == null || leftMinutes == null -> ""
        !hasLimits -> str(R.string.p_no_limits)
        leftMinutes > 0 -> str(R.string.pb_x_left, duration(leftMinutes))
        else -> str(R.string.p_no_time_left)
    }
    return CardLines(placeLine(where), third)
}

/** The device with the least time left today among those whose limits have loaded; null when none has a limit yet. */
internal fun leastLeft(devices: List<DeviceLive>): DeviceLive? =
    devices.filter { it.hasLimits == true && it.leftMinutes != null }.minByOrNull { it.leftMinutes ?: 0 }

/**
 * The time left on each of a child's devices, for a card with room for them:
 * "1h 45m", "3h 4m". Empty unless the child has exactly two devices (more would
 * not fit beside each other) and both have loaded with a limit.
 */
internal fun deviceTimes(devices: List<DeviceLive>): List<String> =
    if (devices.size != ROOM_FOR_DEVICES || devices.any { it.hasLimits != true || it.leftMinutes == null }) {
        emptyList()
    } else {
        devices.map { if ((it.leftMinutes ?: 0) > 0) duration(it.leftMinutes ?: 0) else shortDuration(0) }
    }

/** "1h 45m", "54m". */
internal fun duration(minutes: Int): String = shortDuration(minutes)

/** A minute of the day as a clock time: "7 AM", "2:45 PM". */
internal fun clock(minuteOfDay: Int): String {
    val minute = minuteOfDay.mod(MINUTES_PER_DAY)
    val hour24 = minute / MINUTES_PER_HOUR
    val hour = if (hour24 % HALF_DAY == 0) HALF_DAY else hour24 % HALF_DAY
    val mins = minute % MINUTES_PER_HOUR
    val half = amPm(hour24)
    return if (mins == 0) "$hour $half" else "$hour:${mins.toString().padStart(2, '0')} $half"
}

/** What an ask was for, after the child's name: "asked for 15 more minutes of YouTube". */
internal fun askSentence(ask: TimeRequest): String {
    val app = ask.appLabel.ifBlank { str(R.string.pb_an_app) }
    if (ask.givenByParent) {
        // A parent's "one more hour" at bedtime is for no app.
        val bedtime = ask.kind == RequestKind.EXTEND_BEDTIME
        val got = if (bedtime) R.string.ph2_got_x_more_minutes_at_bedtime else R.string.p_got_x_more_minutes_of_x
        return str(got, ask.minutes, app)
    }
    return when (ask.kind) {
        RequestKind.MORE_TIME -> str(R.string.p_asked_for_x_more_minutes_of_x, ask.minutes, app)
        RequestKind.UNLOCK_APP -> str(R.string.p_asked_to_open_x, app)
        RequestKind.EXTEND_BEDTIME -> str(R.string.p_asked_to_stay_up_x_more_minutes, ask.minutes)
        RequestKind.USE_IN_SCHOOL -> str(R.string.p_asked_to_use_x_during_school, app)
        RequestKind.SUPERVISED_ACCESS -> str(R.string.p_asked_to_use_x_with_screenshots, app)
        RequestKind.LIFT_HOURS -> str(R.string.p_asked_to_use_x_outside_its_hours, app)
        RequestKind.ALLOW_INSTALL -> str(R.string.p_asked_to_install_x, app)
    }
}

/** A waiting ask as a question: "15 more minutes?". */
internal fun askTitle(ask: TimeRequest): String {
    val app = ask.appLabel.ifBlank { str(R.string.pb_an_app) }
    return when (ask.kind) {
        RequestKind.MORE_TIME -> str(R.string.p_x_more_minutes, ask.minutes)
        RequestKind.UNLOCK_APP -> str(R.string.p_open_x, app)
        RequestKind.EXTEND_BEDTIME -> str(R.string.p_stay_up_x_more_minutes, ask.minutes)
        RequestKind.USE_IN_SCHOOL -> str(R.string.p_use_x_during_school, app)
        RequestKind.SUPERVISED_ACCESS -> str(R.string.p_use_x_with_screenshots, app)
        RequestKind.LIFT_HOURS -> str(R.string.p_use_x_outside_its_hours, app)
        RequestKind.ALLOW_INSTALL -> str(R.string.p_install_x, app)
    }
}

/** Who asks, and for which app when the question doesn't already name it: "Leo, for YouTube". */
internal fun askDetail(ask: TimeRequest, childName: String): String =
    if (ask.kind == RequestKind.MORE_TIME && ask.appLabel.isNotBlank()) str(R.string.p_x_for_x, childName, ask.appLabel) else childName

/** A protection that is off, in a few words. The child's page says what fixes it. */
internal fun gapTitle(gap: ProtectionGap): String = when (gap) {
    ProtectionGap.UNINSTALL -> str(R.string.p_uninstall_protection_is_off)
    ProtectionGap.ACCESSIBILITY -> str(R.string.p_app_blocking_is_off)
    ProtectionGap.USAGE_ACCESS -> str(R.string.p_screen_time_tracking_is_off)
    ProtectionGap.PC_ADMIN -> str(R.string.pw_their_account_is_an_administrator)
    ProtectionGap.CLOCK, ProtectionGap.PC_CLOCK -> str(R.string.p_the_clock_was_changed)
    ProtectionGap.FAKE_GPS -> str(R.string.p_a_fake_location_app_is_on)
    ProtectionGap.USB_DEBUGGING -> str(R.string.p_usb_debugging_is_on)
}

/** How many children share a row of cards on Home: every row is full. */
internal enum class CardLayout { WIDE, TALL, SLIM, SMALL }

internal fun cardLayout(children: Int): CardLayout = when (children) {
    1 -> CardLayout.WIDE
    2 -> CardLayout.TALL
    SLIM_ROW -> CardLayout.SLIM
    else -> CardLayout.SMALL
}

/** Rows of small cards, two to a row; with an odd number the last child has a row to itself. */
internal fun <T> smallCardRows(children: List<T>): List<List<T>> = children.chunked(2)

private const val MORNING_FROM = 4
private const val NOON = 12
private const val EVENING_FROM = 17
private const val SLIM_ROW = 3
private const val ROOM_FOR_DEVICES = 2
private const val MINUTES_PER_HOUR = 60
private const val MINUTES_PER_DAY = 24 * MINUTES_PER_HOUR
private const val HALF_DAY = 12

/**
 * A Today line for an app the child tried to open while it was blocked: "Leo tried Chrome, 3 times", with why
 * under it. What is not a plain try (an update, an app without a name) keeps its own words: "Leo: Chrome — updated".
 */
internal fun attemptEvent(kidName: String, kidKey: String, attempt: BellLog.Attempt): HomeEvent {
    val tried = triedLine(kidName, attempt.label, attempt.reason, attempt.count)
    val other = blockedTitle(attempt.label, attempt.reason)
    val times = if (tried == other) attemptsLabel(attempt.count, attempt.reason) else ""
    return HomeEvent(
        atMillis = attempt.atMillis,
        kidKey = kidKey,
        phoneId = attempt.childId,
        title = if (tried == other) "$kidName: $other" else tried,
        detail = listOf(attempt.reason, times).filter { it.isNotBlank() }.joinToString(" · "),
        appPackage = attempt.appPackage,
        triedApp = attempt.label,
    )
}

/** The device Ring starts on: the phone of a child with several devices; all of them when none says it is a phone. */
internal fun firstDevice(kid: HomeKid?): String =
    kid?.takeIf { it.merged }?.phones?.firstOrNull { it.kind == DeviceKind.PHONE }?.id ?: ALL_DEVICES

/** What the sheet says while it rings: "Ringing Leo's phone", "Ringing Leo's tablet", and "Ringing Leo now" for all of several devices. */
internal fun ringingLabel(who: String, device: String?, merged: Boolean = false): String = when {
    device != null -> str(R.string.pv_ringing_x_x, whose(who), device)
    merged -> str(R.string.px_ringing_x, who)
    else -> str(R.string.pv_ringing_x_phone, whose(who))
}
