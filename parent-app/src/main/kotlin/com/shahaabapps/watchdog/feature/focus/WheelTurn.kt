package com.shahaabapps.watchdog.feature.focus

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.shahaabapps.watchdog.util.HOURS_PER_DAY
import com.shahaabapps.watchdog.util.HOURS_PER_HALF_DAY
import com.shahaabapps.watchdog.util.MINUTES_PER_HOUR
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin

/*
 * How the three wheels of a time turn (prototype `rollFrame`), with no drawing
 * in it. A wheel's place is counted in rows and never ends: hour 25 is 1 AM a
 * day on. AM and PM are two rows that stop at their ends.
 */

/** The three wheels, and how many different rows each has. */
internal enum class Wheel(val count: Int) { Hour(HOURS_PER_DAY), Minute(MINUTES_PER_HOUR), Half(2) }

/** Each row is this much further round the wheel, in radians. */
private const val ROW_TURN = 0.52f

/** The wheel's radius, in rows. */
private const val RADIUS_ROWS = 2f

/** A row further round than this, or as good as edge on, is not seen. */
private const val LAST_SEEN = 2.65f
private const val EDGE_ON = 0.12f

/** A row's size and strength away from the middle, and what the middle adds. */
private const val SIZE_AWAY = 0.78f
private const val SIZE_MIDDLE = 0.22f
private const val ALPHA_AWAY = 0.6f
private const val ALPHA_MIDDLE = 0.4f

/** A row this near the middle is the chosen one. */
private const val CHOSEN = 0.5f

/** The spring a wheel lands on: stiffness 150, damping 21. */
private const val LAND_STIFFNESS = 150f
private const val LAND_DAMPING = 0.857f

/** A wheel let go runs on for this share of a second at the speed it had, but no faster than this many rows a second. */
private const val RUN_ON = 0.24f
private const val HALF_RUN_ON = 0.12f
private const val FASTEST = 60f

/** AM and PM can be pulled this far past their ends. */
private const val HALF_SLACK = 0.3f

/** A tap this near the middle turns nothing; further off, one row for each of these, in dp. */
private const val TAP_MIDDLE = 24f
private const val TAP_ROW = 38f

/** One row as it is seen: how far [down] from the middle in rows, its size each way, its strength, and whether it is chosen. */
internal class WheelRow(val down: Float, val wide: Float, val tall: Float, val alpha: Float, val chosen: Boolean)

/** The row [away] rows from the middle of its wheel, or null when it is round the back. */
internal fun wheelRow(away: Float): WheelRow? {
    val facing = cos(away * ROW_TURN)
    if (abs(away) > LAST_SEEN || facing < EDGE_ON) return null
    val near = (1f - abs(away)).coerceIn(0f, 1f)
    val size = SIZE_AWAY + SIZE_MIDDLE * near
    return WheelRow(sin(away * ROW_TURN) * RADIUS_ROWS, size, size * facing, ALPHA_AWAY + ALPHA_MIDDLE * near, near > CHOSEN)
}

/** How many rows a tap [below] the middle (in dp) turns a wheel. */
internal fun tapSteps(below: Float): Int =
    if (abs(below) < TAP_MIDDLE) 0 else sign(below).toInt() * max(1, (abs(below) / TAP_ROW).roundToInt())

/** The row showing [value] on a wheel of [count] that is the shortest turn from [row]. */
internal fun nearestRow(value: Int, row: Int, count: Int): Int = value + count * ((row - value) / count.toFloat()).roundToInt()

/** The wheels of one time: where each is, and where it is going. */
@Stable
internal class WheelTurn(start: Int, private val scope: CoroutineScope, private val still: Boolean) {
    /** Where each wheel lands, in rows. */
    private var hour by mutableIntStateOf(start / MINUTES_PER_HOUR % HOURS_PER_DAY)
    private var past by mutableIntStateOf(start % MINUTES_PER_HOUR)
    private val half: Int get() = if (Math.floorMod(hour, HOURS_PER_DAY) < HOURS_PER_HALF_DAY) 0 else 1

    private val places = listOf(Animatable(hour.toFloat()), Animatable(past.toFloat()), Animatable(half.toFloat()))
    private var holding: Wheel? = null

    /** Where the finger has the wheel it holds. */
    private var heldAt = 0f

    /** Whether a finger is on one of the wheels. */
    val held: Boolean get() = holding != null

    /** The time the wheels show, or are about to land on. */
    val minute: Int get() = Math.floorMod(hour, HOURS_PER_DAY) * MINUTES_PER_HOUR + Math.floorMod(past, MINUTES_PER_HOUR)

    /** Where [wheel] is right now, in rows. Read while drawing. */
    fun placeOf(wheel: Wheel): Float = places[wheel.ordinal].value

    /** The number [wheel] shows, or is about to land on. */
    fun valueOf(wheel: Wheel): Int = when (wheel) {
        Wheel.Hour -> Math.floorMod(hour, HOURS_PER_DAY)
        Wheel.Minute -> Math.floorMod(past, MINUTES_PER_HOUR)
        Wheel.Half -> half
    }

    /** A finger comes down on [wheel], which stops. Returns where it is. */
    fun hold(wheel: Wheel): Float {
        holding = wheel
        return placeOf(wheel).also { follow(wheel, it) }
    }

    /** The finger holds [wheel] at [place]. True when that brought another time to the middle. */
    fun drag(wheel: Wheel, place: Float): Boolean {
        val before = minute
        if (wheel == Wheel.Half) {
            val kept = place.coerceIn(-HALF_SLACK, 1 + HALF_SLACK)
            follow(wheel, kept)
            setHalf(if (kept.roundToInt() > 0) 1 else 0)
        } else {
            follow(wheel, place)
            aim(wheel, place.roundToInt())
        }
        return minute != before
    }

    /** The finger let [wheel] go, turning [speed] rows a second: it runs on and lands. */
    fun letGo(wheel: Wheel, speed: Float) {
        holding = null
        val place = heldAt
        if (wheel == Wheel.Half) {
            setHalf((place + speed * HALF_RUN_ON).roundToInt().coerceIn(0, 1))
            run(wheel, half)
        } else {
            val push = speed.coerceIn(-FASTEST, FASTEST)
            val row = (place + push * RUN_ON).roundToInt()
            aim(wheel, row)
            run(wheel, row, push)
        }
    }

    /** A tap [steps] rows from the middle of [wheel]: it turns that far. In the middle AM and PM change places. */
    fun tap(wheel: Wheel, steps: Int) {
        holding = null
        if (wheel == Wheel.Half) {
            setHalf(if (steps == 0) 1 - half else (half + sign(steps.toFloat()).toInt()).coerceIn(0, 1))
            run(wheel, half)
        } else {
            val row = heldAt.roundToInt() + steps
            aim(wheel, row)
            run(wheel, row)
        }
    }

    /** Turns only [wheel] to [value], the short way. */
    fun turnWheel(wheel: Wheel, value: Int) {
        when (wheel) {
            Wheel.Hour -> turnTo(value * MINUTES_PER_HOUR + valueOf(Wheel.Minute))
            Wheel.Minute -> turnTo(valueOf(Wheel.Hour) * MINUTES_PER_HOUR + value)
            Wheel.Half -> tap(wheel, if (value == half) value * 2 - 1 else 0)
        }
    }

    /** Turns the wheels to [to], each the short way. */
    fun turnTo(to: Int) {
        if (to == minute) return
        hour = nearestRow(to / MINUTES_PER_HOUR % HOURS_PER_DAY, hour, HOURS_PER_DAY)
        past = nearestRow(to % MINUTES_PER_HOUR, past, MINUTES_PER_HOUR)
        run(Wheel.Hour, hour)
        run(Wheel.Minute, past)
        run(Wheel.Half, half)
    }

    /** The finger was taken away: every wheel goes back to [to], also one that stands between two rows. */
    fun putBack(to: Int) {
        holding = null
        turnTo(to)
        run(Wheel.Hour, hour)
        run(Wheel.Minute, past)
        run(Wheel.Half, half)
    }

    private fun aim(wheel: Wheel, row: Int) {
        if (wheel == Wheel.Minute) {
            past = row
            return
        }
        val was = half
        hour = row
        // Past noon or midnight the AM and PM wheel follows.
        if (half != was) run(Wheel.Half, half)
    }

    /** Twelve hours on or back: the hour wheel jumps half a turn, where the same number stands. */
    private fun setHalf(to: Int) {
        if (to == half) return
        val jump = if (to == 1) HOURS_PER_HALF_DAY else -HOURS_PER_HALF_DAY
        hour += jump
        run(Wheel.Hour, hour, from = placeOf(Wheel.Hour) + jump)
    }

    private fun follow(wheel: Wheel, place: Float) {
        heldAt = place
        scope.launch { places[wheel.ordinal].snapTo(place) }
    }

    /** Sends [wheel] to [row], with the [push] a finger gave it; [from] is where it is put first. */
    private fun run(wheel: Wheel, row: Int, push: Float = 0f, from: Float? = null) {
        val place = places[wheel.ordinal]
        scope.launch {
            if (from != null) place.snapTo(from)
            if (still) {
                place.snapTo(row.toFloat())
            } else {
                place.animateTo(row.toFloat(), spring(LAND_DAMPING, LAND_STIFFNESS), initialVelocity = push)
            }
        }
    }
}
