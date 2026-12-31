package com.shahaabapps.watchdog.feature.focus

import com.shahaabapps.watchdog.util.MINUTES_PER_DAY
import kotlin.math.roundToInt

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
