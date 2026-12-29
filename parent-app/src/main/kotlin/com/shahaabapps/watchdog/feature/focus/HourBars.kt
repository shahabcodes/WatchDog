package com.shahaabapps.watchdog.feature.focus

import com.shahaabapps.watchdog.util.MINUTES_PER_DAY
import com.shahaabapps.watchdog.util.MINUTES_PER_HOUR
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/*
 * The maths of the hour bars, with no drawing in it. The day is 48 half-hour
 * bars in four rows of twelve, read from 6 AM: morning, afternoon, evening and
 * night. Every row starts at the start side of the screen.
 *
 * A "slot" counts half hours from midnight; a "cell" counts them from 6 AM, row
 * after row.
 */

/** One bar is this long. */
internal const val SLOT_MINUTES = 30

/** Bars in a day. */
internal const val SLOTS = MINUTES_PER_DAY / SLOT_MINUTES

/** The last half hour a time can be set to: 11:30 PM. Also the longest a pulled window can be. */
internal const val LAST_SLOT_MINUTE = MINUTES_PER_DAY - SLOT_MINUTES

/** Rows the day is laid out in. */
internal const val ROWS = 4

/** Bars in one row: six hours. */
internal const val ROW_BARS = SLOTS / ROWS

/** The first row starts at 6 AM. */
private const val DAY_START_MINUTE = 6 * MINUTES_PER_HOUR

/** 6 AM as a slot. */
private const val DAY_START_SLOT = DAY_START_MINUTE / SLOT_MINUTES

/** The design's width for one row; every other width below is a share of it. */
private const val GRID_UNITS = 330f

/** A bar's width. */
internal const val BAR_UNITS = 24f

/** One hour, two bars and the space after them. */
private const val HOUR_UNITS = 55f

/** Where an hour's first bar starts inside the hour. */
private const val FIRST_BAR_UNITS = 2.5f

/** Where an hour's second bar starts inside the hour. */
private const val SECOND_BAR_UNITS = 28.5f

/** A grip's width. */
internal const val GRIP_UNITS = 4f

/** A grip sits this far in from the end of its bar. */
private const val GRIP_INSET_UNITS = 3.5f

/** A touch this close to an end, in bars, takes hold of that end where it is. */
private const val GRAB_CELLS = 1.7f

/** The middle of a bar, in bars. */
private const val HALF = 0.5f

/** Whether both times sit on a half hour, so the bars can show them without rounding. */
internal fun onHalfHours(start: Int, end: Int): Boolean = start % SLOT_MINUTES == 0 && end % SLOT_MINUTES == 0

/** The cell of a slot: the 6:00 AM bar is cell 0, the 5:30 AM bar is cell 47. */
internal fun cellOf(slot: Int): Int = Math.floorMod(slot - DAY_START_SLOT, SLOTS)

/** The slot of a cell. */
internal fun slotOf(cell: Int): Int = Math.floorMod(cell + DAY_START_SLOT, SLOTS)

/** The row a cell is in, from the top. */
internal fun rowOf(cell: Int): Int = cell / ROW_BARS

/** How far along its row a cell is, from the start side. */
internal fun columnOf(cell: Int): Int = cell % ROW_BARS

/** The cell at [column] of [row]. */
internal fun cellIn(row: Int, column: Int): Int = row * ROW_BARS + column

/** Minutes from 6 AM to [minute] of the day. */
internal fun sinceDayStart(minute: Int): Int = Math.floorMod(minute - DAY_START_MINUTE, MINUTES_PER_DAY)

/** The minute of the day at half-hour line [line] counted from 6 AM. It wraps round the day. */
internal fun minuteAtLine(line: Int): Int = Math.floorMod(line * SLOT_MINUTES + DAY_START_MINUTE, MINUTES_PER_DAY)

/** The column under a touch at [x]. Right-to-left a row starts at the right edge. */
internal fun columnAt(x: Float, width: Float, rtl: Boolean): Int {
    if (width <= 0f) return 0
    val along = (x / width).coerceIn(0f, 1f).let { if (rtl) 1f - it else it }
    return floor(along * ROW_BARS).toInt().coerceIn(0, ROW_BARS - 1)
}

/** The row under a touch at [y]: rows go top to bottom in every language. */
internal fun rowAt(y: Float, height: Float): Int {
    if (height <= 0f) return 0
    return floor(y / height * ROWS).toInt().coerceIn(0, ROWS - 1)
}

/** The cell under a touch. A finger above or below the rows keeps to the first or last row. */
internal fun cellAt(x: Float, y: Float, width: Float, height: Float, rtl: Boolean): Int =
    cellIn(rowAt(y, height), columnAt(x, width, rtl))

/**
 * Whether a touch at [y] is on a row's track, which sits from [top] to [bottom]
 * inside each row. The names and hours between the tracks are left alone.
 */
internal fun inTrack(y: Float, rowHeight: Float, top: Float, bottom: Float): Boolean {
    if (rowHeight <= 0f || y < 0f || y >= rowHeight * ROWS) return false
    val within = y % rowHeight
    return within > top && within < bottom
}

/** How wide a bar is drawn in a row [width] wide. */
internal fun barWidth(width: Float): Float = width * BAR_UNITS / GRID_UNITS

/** Where the bar at [column] begins on screen, counted from the left edge. */
internal fun barLeft(column: Int, width: Float, rtl: Boolean): Float {
    val unit = width / GRID_UNITS
    val along = (column / 2 * HOUR_UNITS + if (column % 2 == 0) FIRST_BAR_UNITS else SECOND_BAR_UNITS) * unit
    return if (rtl) width - along - BAR_UNITS * unit else along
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

/**
 * How much of bar [slot] is outside the window, so open, or null when none of
 * it is. With no window the whole day is open.
 */
internal fun openPart(slot: Int, start: Int, end: Int): BarPart? =
    if (start == end) BarPart(0f, 1f) else closedPart(slot, end, start)

/**
 * The slots of the first and the last open bar, where the grips are drawn. Null
 * when the whole day is open or less than an hour of it is.
 */
internal fun openEnds(start: Int, end: Int): Pair<Int, Int>? {
    val open = MINUTES_PER_DAY - Math.floorMod(end - start, MINUTES_PER_DAY)
    if (start == end || open < MINUTES_PER_HOUR) return null
    return end / SLOT_MINUTES to Math.floorMod(start - 1, MINUTES_PER_DAY) / SLOT_MINUTES
}

/**
 * Where the grip of an end bar begins on screen, counted from the left edge.
 * [first] is the bar the open stretch starts in; its grip is at the bar's start.
 */
internal fun gripLeft(column: Int, part: BarPart, first: Boolean, width: Float, rtl: Boolean): Float {
    val unit = width / GRID_UNITS
    val bar = BAR_UNITS * unit
    val along = if (first) part.from * bar + GRIP_INSET_UNITS * unit else part.to * bar - (GRIP_INSET_UNITS + GRIP_UNITS) * unit
    val left = barLeft(column, width, rtl)
    return if (rtl) left + bar - along - GRIP_UNITS * unit else left + along
}

/** Where the time bubble begins: centred on the finger at [x], and never more than [overhang] past an edge. */
internal fun bubbleLeft(x: Float, bubble: Float, width: Float, overhang: Float): Float =
    (x - bubble / 2).coerceIn(-overhang, max(-overhang, width - bubble + overhang))

/** An end of the window. */
internal enum class Pull {
    /** The From end. */
    Start,

    /** The Until end. */
    End,
}

/**
 * What a finger took hold of when it came down on bar [cell]: the nearer end,
 * [pull]. [from] is where that end is counted from while the finger moves, in
 * bars after 6 AM: the end's own place when the finger came down close to it,
 * else [tapTo], the line a tap moves the end to. [start] and [end] are the
 * window as it was then.
 */
internal data class Grab(val pull: Pull, val cell: Int, val from: Float, val tapTo: Int, val start: Int, val end: Int)

/** Bars between two spots of the day, the short way round the clock. */
private fun apart(one: Float, other: Float): Float {
    val gap = abs(one - other) % SLOTS
    return min(gap, SLOTS - gap)
}

/**
 * What a finger coming down on [cell] takes hold of. A tap moves the nearer end
 * to the tapped bar: a closed bar opens, an open one closes. With no window yet,
 * the tapped bar becomes one.
 */
internal fun grabAt(cell: Int, start: Int, end: Int): Grab {
    if (start == end) return Grab(Pull.End, cell, cell + 1f, cell + 1, minuteAtLine(cell), minuteAtLine(cell))
    val middle = cell + HALF
    val startAt = sinceDayStart(start) / SLOT_MINUTES.toFloat()
    val endAt = sinceDayStart(end) / SLOT_MINUTES.toFloat()
    val pull = if (apart(middle, startAt) <= apart(middle, endAt)) Pull.Start else Pull.End
    val shut = openPart(slotOf(cell), start, end) == null
    val tapTo = if ((pull == Pull.End) == shut) cell else cell + 1
    val held = if (pull == Pull.Start) startAt else endAt
    return Grab(pull, cell, if (apart(middle, held) < GRAB_CELLS) held else tapTo.toFloat(), tapTo, start, end)
}

/**
 * The window with the held end [along] minutes after 6 AM, or null when that
 * is not allowed: an end never lands on the other one, and the window never
 * fills the whole day. Both would save as an empty window.
 */
private fun withEnd(grab: Grab, along: Int): Pair<Int, Int>? {
    val minute = Math.floorMod(along + DAY_START_MINUTE, MINUTES_PER_DAY)
    val next = if (grab.pull == Pull.Start) minute to grab.end else grab.start to minute
    val length = Math.floorMod(next.second - next.first, MINUTES_PER_DAY)
    return next.takeIf { length in SLOT_MINUTES..LAST_SLOT_MINUTE }
}

/** The window after a tap, as start to end; [last] when the tap would break it. */
internal fun tapped(grab: Grab, last: Pair<Int, Int>): Pair<Int, Int> = withEnd(grab, grab.tapTo * SLOT_MINUTES) ?: last

/**
 * The window after the finger moved to [cell], as start to end; [last] when the
 * move would break it. The end moves as many bars as the finger did, a row down
 * being six hours later. It snaps to a half hour once the finger has left its
 * first bar; back on that bar an exact minute is as it was.
 */
internal fun pulled(grab: Grab, cell: Int, last: Pair<Int, Int>): Pair<Int, Int> {
    val along = if (cell == grab.cell) {
        (grab.from * SLOT_MINUTES).roundToInt()
    } else {
        (grab.from + cell - grab.cell).roundToInt() * SLOT_MINUTES
    }
    return withEnd(grab, along) ?: last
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
