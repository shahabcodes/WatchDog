package com.shahaabapps.watchdog.feature.home

import com.shahaabapps.core.firebase.request.givenByParent
import com.shahaabapps.core.model.RequestKind
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.watchdog.feature.alerts.attemptsLabel
import com.shahaabapps.watchdog.feature.alerts.blockedTitle
import com.shahaabapps.watchdog.feature.overview.ProtectionGap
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
)

/** A saved place counts as home by its icon or its name. */
internal fun isHomePlace(name: String, icon: String): Boolean =
    icon == "home" || name.trim().equals("home", ignoreCase = true)

/** "Good evening, Nadia": by the hour, with the parent's first name once it is known. */
internal fun greeting(hour: Int, parentName: String?): String {
    val part = when (hour) {
        in MORNING_FROM until NOON -> "Good morning"
        in NOON until EVENING_FROM -> "Good afternoon"
        else -> "Good evening"
    }
    val first = parentName?.trim()?.substringBefore(' ').orEmpty()
    return if (first.isEmpty()) part else "$part, $first"
}

/** The line under a child's name on their card. */
internal fun placeLine(where: Whereabouts): String = when {
    !where.known -> "Finding…"
    where.home -> "At home"
    where.place != null -> "At ${where.place}"
    where.near != null -> "Near ${where.near}"
    else -> "Out"
}

/**
 * Home's headline. One or two children by name ("Leo is home, Emma is at
 * Grandma's"); a larger family by what stands out ("Omar is at football, the
 * others are home", "Nobody is home yet", "1 at home, 2 out"). Children whose
 * position has not arrived are left out rather than called "out".
 */
internal fun headline(children: List<Whereabouts>): String {
    val known = children.filter { it.known }
    val out = known.filter { !it.home }
    val allInBed = known.isNotEmpty() && known.all { it.inBed }
    return when {
        children.isEmpty() -> ""
        known.isEmpty() -> if (children.size == 1) "Finding ${children[0].name}…" else "Finding everyone…"
        known.size == 1 -> if (allInBed) "${known[0].name} is in bed" else "${known[0].name} is ${where(known[0])}"
        allInBed -> "Everyone is in bed"
        else -> familyHeadline(known, out)
    }
}

/** The headline for two or more children whose places are known. */
private fun familyHeadline(known: List<Whereabouts>, out: List<Whereabouts>): String {
    return when {
        out.isEmpty() -> if (known.size == 2) "Both are home" else "Everyone is home"
        known.all { where(it) == where(known[0]) } -> "${if (known.size == 2) "Both are" else "Everyone is"} ${where(known[0])}"
        known.size == 2 -> "${known[0].name} is ${where(known[0])}, ${known[1].name} is ${where(known[1])}"
        out.size == known.size -> "Nobody is home yet"
        out.size == 1 -> "${out[0].name} is ${where(out[0])}, the others are home"
        else -> "${known.size - out.size} at home, ${out.size} out"
    }
}

/** "home", "at Grandma's", "out". The street they are near is on their card: it is too long for a headline. */
private fun where(where: Whereabouts): String = when {
    where.home -> "home"
    where.place != null -> "at ${where.place}"
    else -> "out"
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
            FocusKind.BEDTIME -> "Bedtime"
            FocusKind.SCHOOL -> "School time"
            FocusKind.QUIET -> "Quiet time"
            FocusKind.CLOSED -> "Apps closed"
        }
        return CardLines(what, "until ${clock(focus.untilMinute)}")
    }
    val third = when {
        hasLimits == null || leftMinutes == null -> ""
        !hasLimits -> "No limits"
        leftMinutes > 0 -> "${duration(leftMinutes)} left"
        else -> "No time left"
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
        devices.map { if ((it.leftMinutes ?: 0) > 0) duration(it.leftMinutes ?: 0) else "0m" }
    }

/** "1h 45m", "54m". */
internal fun duration(minutes: Int): String {
    val h = minutes / MINUTES_PER_HOUR
    val m = minutes % MINUTES_PER_HOUR
    return when {
        h > 0 && m > 0 -> "${h}h ${m}m"
        h > 0 -> "${h}h"
        else -> "${m}m"
    }
}

/** A minute of the day as a clock time: "7 AM", "2:45 PM". */
internal fun clock(minuteOfDay: Int): String {
    val minute = minuteOfDay.mod(MINUTES_PER_DAY)
    val hour24 = minute / MINUTES_PER_HOUR
    val hour = if (hour24 % HALF_DAY == 0) HALF_DAY else hour24 % HALF_DAY
    val mins = minute % MINUTES_PER_HOUR
    val half = if (hour24 < HALF_DAY) "AM" else "PM"
    return if (mins == 0) "$hour $half" else "$hour:${mins.toString().padStart(2, '0')} $half"
}

/** What an ask was for, after the child's name: "asked for 15 more minutes of YouTube". */
internal fun askSentence(ask: TimeRequest): String {
    val app = ask.appLabel.ifBlank { "an app" }
    if (ask.givenByParent) return "got ${ask.minutes} more minutes of $app"
    return when (ask.kind) {
        RequestKind.MORE_TIME -> "asked for ${ask.minutes} more minutes of $app"
        RequestKind.UNLOCK_APP -> "asked to open $app"
        RequestKind.EXTEND_BEDTIME -> "asked to stay up ${ask.minutes} more minutes"
        RequestKind.USE_IN_SCHOOL -> "asked to use $app during school"
        RequestKind.SUPERVISED_ACCESS -> "asked to use $app with screenshots"
        RequestKind.LIFT_HOURS -> "asked to use $app outside its hours"
        RequestKind.ALLOW_INSTALL -> "asked to install $app"
    }
}

/** A waiting ask as a question: "15 more minutes?". */
internal fun askTitle(ask: TimeRequest): String {
    val app = ask.appLabel.ifBlank { "an app" }
    return when (ask.kind) {
        RequestKind.MORE_TIME -> "${ask.minutes} more minutes?"
        RequestKind.UNLOCK_APP -> "Open $app?"
        RequestKind.EXTEND_BEDTIME -> "Stay up ${ask.minutes} more minutes?"
        RequestKind.USE_IN_SCHOOL -> "Use $app during school?"
        RequestKind.SUPERVISED_ACCESS -> "Use $app with screenshots?"
        RequestKind.LIFT_HOURS -> "Use $app outside its hours?"
        RequestKind.ALLOW_INSTALL -> "Install $app?"
    }
}

/** Who asks, and for which app when the question doesn't already name it: "Leo, for YouTube". */
internal fun askDetail(ask: TimeRequest, childName: String): String =
    if (ask.kind == RequestKind.MORE_TIME && ask.appLabel.isNotBlank()) "$childName, for ${ask.appLabel}" else childName

/** A protection that is off, in a few words. The child's page says what fixes it. */
internal fun gapTitle(gap: ProtectionGap): String = when (gap) {
    ProtectionGap.UNINSTALL -> "Uninstall protection is off"
    ProtectionGap.ACCESSIBILITY -> "App blocking is off"
    ProtectionGap.USAGE_ACCESS -> "Screen time tracking is off"
    ProtectionGap.CLOCK -> "The clock was changed"
    ProtectionGap.FAKE_GPS -> "A fake location app is on"
    ProtectionGap.USB_DEBUGGING -> "USB debugging is on"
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

/** A Today line for an app the child tried to open while it was blocked: "Leo: Chrome — tried to open", with why. */
internal fun attemptEvent(kidName: String, kidKey: String, attempt: BellLog.Attempt): HomeEvent =
    HomeEvent(
        atMillis = attempt.atMillis,
        kidKey = kidKey,
        phoneId = attempt.childId,
        title = "$kidName: ${blockedTitle(attempt.label, attempt.reason)}",
        detail = listOf(attempt.reason, attemptsLabel(attempt.count, attempt.reason)).filter { it.isNotBlank() }.joinToString(" · "),
    )
