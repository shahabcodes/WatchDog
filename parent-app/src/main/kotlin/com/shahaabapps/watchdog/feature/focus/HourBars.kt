package com.shahaabapps.watchdog.feature.focus

import com.shahaabapps.watchdog.util.MINUTES_PER_DAY
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/*
 * The maths of the hour bars, with no drawing in it: the day is 48 half-hour
 * bars from midnight to midnight, starting at the start side of the screen.
 */

/** One bar is this long. */
internal const val SLOT_MINUTES = 30

/** Bars in a day. */
internal const val SLOTS = MINUTES_PER_DAY / SLOT_MINUTES

/** The last half hour a time can be set to: 11:30 PM. */
internal const val LAST_SLOT_MINUTE = MINUTES_PER_DAY - SLOT_MINUTES

/** A touch this close to an end (in minutes of the day) takes hold of that end. */
private const val GRAB_MINUTES = 90f

/** Whether both times sit on a half hour, so the bars can show them without rounding. */
internal fun onHalfHours(start: Int, end: Int): Boolean = start % SLOT_MINUTES == 0 && end % SLOT_MINUTES == 0

/**
 * How far along the day a touch at [x] is: 0 is midnight, 1 the next midnight.
 * Right-to-left the day starts at the right edge.
 */
internal fun dayFraction(x: Float, width: Float, rtl: Boolean): Float {
    if (width <= 0f) return 0f
    val along = (x / width).coerceIn(0f, 1f)
    return if (rtl) 1f - along else along
}

/** The bar under a touch at [x]. */
internal fun slotAt(x: Float, width: Float, rtl: Boolean): Int =
    floor(dayFraction(x, width, rtl) * SLOTS).toInt().coerceIn(0, SLOTS - 1)

/** The half-hour line nearest a touch at [x]. The far edge is midnight again, so it is 0. */
internal fun edgeMinuteAt(x: Float, width: Float, rtl: Boolean): Int =
    Math.floorMod((dayFraction(x, width, rtl) * SLOTS).roundToInt() * SLOT_MINUTES, MINUTES_PER_DAY)

/** Where bar [slot] begins on screen, counted from the left edge. */
internal fun slotLeft(slot: Int, width: Float, rtl: Boolean): Float {
    val slotWidth = width / SLOTS
    return if (rtl) width - (slot + 1) * slotWidth else slot * slotWidth
}

/** Where [minute] of the day is on screen, counted from the left edge. */
internal fun minuteX(minute: Int, width: Float, rtl: Boolean): Float {
    val along = width * minute / MINUTES_PER_DAY
    return if (rtl) width - along else along
}

/** The closed part of one bar, as shares of the bar along the day: 0 to 1 is all of it. */
internal data class BarPart(val from: Float, val to: Float)

/**
 * How much of bar [slot] is inside the window, or null when none of it is. A
 * window whose end is before its start runs past midnight.
 */
internal fun closedPart(slot: Int, start: Int, end: Int): BarPart? {
    if (start == end) return null
    val first = slot * SLOT_MINUTES
    val pieces = if (end > start) listOf(start to end) else listOf(start to MINUTES_PER_DAY, 0 to end)
    return pieces.mapNotNull { (from, to) ->
        val low = max(from, first)
        val high = min(to, first + SLOT_MINUTES)
        if (high > low) BarPart((low - first) / SLOT_MINUTES.toFloat(), (high - first) / SLOT_MINUTES.toFloat()) else null
    }.maxByOrNull { it.to - it.from }
}

/** What a finger took hold of when it came down on the bars. */
internal sealed interface Pull {
    /** The From end. */
    object Start : Pull

    /** The Until end. */
    object End : Pull

    /** Neither end: a new stretch is drawn from bar [anchor]. */
    data class Paint(val anchor: Int) : Pull
}

/** Minutes between a spot of the day and [minute], the short way round the clock. */
private fun gap(at: Float, minute: Int): Float {
    val apart = abs(at - minute) % MINUTES_PER_DAY
    return min(apart, MINUTES_PER_DAY - apart)
}

/** What a finger coming down at [x] takes hold of: the nearer end when one is close, else a new stretch. */
internal fun pullAt(x: Float, width: Float, rtl: Boolean, start: Int, end: Int): Pull {
    val at = dayFraction(x, width, rtl) * MINUTES_PER_DAY
    val toStart = gap(at, start)
    val toEnd = gap(at, end)
    return when {
        start == end || min(toStart, toEnd) > GRAB_MINUTES -> Pull.Paint(slotAt(x, width, rtl))
        toStart <= toEnd -> Pull.Start
        else -> Pull.End
    }
}

/**
 * The window after the finger moved to [x], as start to end, snapped to half
 * hours. An end is never put on top of the other one, and a new stretch never
 * fills the whole day: both would save as an empty window.
 */
internal fun pulled(pull: Pull, x: Float, width: Float, rtl: Boolean, start: Int, end: Int): Pair<Int, Int> = when (pull) {
    Pull.Start -> edgeMinuteAt(x, width, rtl).let { if (it == end) start to end else it to end }
    Pull.End -> edgeMinuteAt(x, width, rtl).let { if (it == start) start to end else start to it }
    is Pull.Paint -> {
        val slot = slotAt(x, width, rtl)
        val low = min(pull.anchor, slot)
        val high = max(pull.anchor, slot).let { if (low == 0 && it == SLOTS - 1) it - 1 else it }
        low * SLOT_MINUTES to Math.floorMod((high + 1) * SLOT_MINUTES, MINUTES_PER_DAY)
    }
}

/**
 * [minute] moved to the next half hour ([later]) or the one before, wrapping
 * round midnight. It jumps over [other], the window's other end.
 */
internal fun halfStep(minute: Int, later: Boolean, other: Int): Int {
    val by = if (later) SLOT_MINUTES else -SLOT_MINUTES
    val line = if (later) Math.floorDiv(minute, SLOT_MINUTES) + 1 else Math.floorDiv(minute + SLOT_MINUTES - 1, SLOT_MINUTES) - 1
    val moved = Math.floorMod(line * SLOT_MINUTES, MINUTES_PER_DAY)
    return if (moved == other) Math.floorMod(moved + by, MINUTES_PER_DAY) else moved
}

/** A slider value (minutes of the day) snapped to a half hour, 12:00 AM to 11:30 PM. */
internal fun snapToSlot(value: Float): Int = (value / SLOT_MINUTES).roundToInt().coerceIn(0, SLOTS - 1) * SLOT_MINUTES
