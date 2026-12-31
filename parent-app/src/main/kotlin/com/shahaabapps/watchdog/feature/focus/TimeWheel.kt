package com.shahaabapps.watchdog.feature.focus

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.util.HOURS_PER_DAY
import com.shahaabapps.watchdog.util.HOURS_PER_HALF_DAY
import com.shahaabapps.watchdog.util.MINUTES_PER_HOUR
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

/*
 * Hour, minute and AM or PM as three wheels seen from the front: the numbers
 * curve away above and below the chosen row. A wheel follows the finger, runs on
 * when it is let go fast, and lands on a number; a tap turns it by as many rows
 * as the tap is away from the middle. How a wheel turns is in WheelTurn.kt.
 */

/** A wheel's shares of the width: an empty start, the three wheels, an empty end. */
private const val WHEEL_LEAD = 0.7f
private const val WHEEL_TAIL = 0.35f

/** Where the ":" between hour and minute stands, as a share of the width, and how far it is lifted, as a share of its height. */
private const val COLON_ACROSS = 0.415f
private const val COLON_LIFT = 0.56f

private val WHEEL_HEIGHT = 176.dp
private val WHEEL_ROW = 44.dp
private val WHEEL_BAND = 50.dp

/** Rows drawn above and below the middle one: any further are round the back. */
private const val ROWS_EACH_SIDE = 3

/** A wheel keeps this many of its numbers measured: all sixty minutes. */
private const val FACES_KEPT = 60

/** A finger that rested this long before it left lets go without a push. */
private const val RESTED_MS = 80L

/** The push of a finger is measured over its last moves, this long. */
private const val PUSH_MS = 90L
private const val MS_PER_SECOND = 1000f

/** The wheels' ground, as the bars' track, in light and in dark. */
private val WHEEL_GROUND = Color(0xFFF1F5FC)
private val WHEEL_GROUND_DARK = Color(0xFF213558)

/** A number that is not the chosen one, in light and in dark. */
private val WHEEL_FAINT = Color(0xFF657A9E)
private val WHEEL_FAINT_DARK = Color(0xFF9FB4D8)

/** The yellow mark at the start of the chosen row. */
private val WHEEL_MARK = Color(0xFFFFB01F)

/**
 * The three wheels for [minute] of the day. The hour wheel carries all 24 hours, so turning past 11 goes from
 * morning to afternoon. [onTurn] is told every number that comes to the middle while a finger is on a wheel;
 * [onChange] once, with where the wheel lands, as soon as the finger is gone. Read left to right in every
 * language, as a clock is.
 */
@Composable
internal fun TimeWheel(minute: Int, name: String, onChange: (Int) -> Unit, modifier: Modifier = Modifier, onTurn: (Int) -> Unit = {}) {
    val scope = rememberCoroutineScope()
    val still = rememberReducedMotion()
    val turn = remember(scope, still) { WheelTurn(minute, scope, still) }
    // Changed from outside (":15", "Type it"): the wheels turn to it the short way.
    LaunchedEffect(turn, minute) { if (!turn.held) turn.turnTo(minute) }
    val haptics = LocalHapticFeedback.current
    val change by rememberUpdatedState(onChange)
    val step by rememberUpdatedState(onTurn)
    val events = remember(haptics) {
        WheelEvents(
            turned = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                step(it)
            },
            landed = { change(it) },
        )
    }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(WHEEL_HEIGHT)
                .clip(RoundedCornerShape(18.dp))
                .background(if (AppTheme.colors.dark) WHEEL_GROUND_DARK else WHEEL_GROUND)
                .semantics { contentDescription = name },
        ) {
            WheelBand(Modifier.align(Alignment.Center))
            Row(Modifier.fillMaxSize()) {
                Spacer(Modifier.weight(WHEEL_LEAD))
                Wheel.entries.forEach { WheelColumn(it, turn, events, Modifier.weight(1f)) }
                Spacer(Modifier.weight(WHEEL_TAIL))
            }
            WheelColon(Modifier.matchParentSize())
        }
    }
}

/** What the wheels tell: each number that comes to the middle under a finger, and where they land. */
private class WheelEvents(val turned: (Int) -> Unit, val landed: (Int) -> Unit)

/** An hour of the day on a twelve-hour clock: 0 and 12 are written 12, 13 is written 1. */
private fun hourFace(hour: Int): String = "${if (hour % HOURS_PER_HALF_DAY == 0) HOURS_PER_HALF_DAY else hour % HOURS_PER_HALF_DAY}"

/** What is written on row [row] of a wheel. */
private fun faceOf(wheel: Wheel, row: Int): String = when (wheel) {
    Wheel.Hour -> hourFace(Math.floorMod(row, HOURS_PER_DAY))
    Wheel.Minute -> "%02d".format(Locale.US, Math.floorMod(row, MINUTES_PER_HOUR))
    Wheel.Half -> str(if (row == 0) R.string.time_am else R.string.time_pm)
}

/** The chosen row: a raised card across the wheels with a yellow mark at its start. */
@Composable
private fun WheelBand(modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .padding(horizontal = 8.dp)
            .fillMaxWidth()
            .height(WHEEL_BAND)
            .shadow(4.dp, shape)
            .background(AppTheme.colors.card, shape),
    ) {
        Box(
            Modifier
                .padding(start = 9.dp, top = 10.dp, bottom = 10.dp)
                .width(6.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(3.dp))
                .background(WHEEL_MARK),
        )
    }
}

/** The ":" between the hour and the minute, in the chosen row. */
@Composable
private fun WheelColon(modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val style = OkType.label.copy(fontSize = 28.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold)
    val ink = MaterialTheme.colorScheme.onSurface
    Canvas(modifier.clearAndSetSemantics { }) {
        val mark = measurer.measure(":", style)
        val at = Offset(size.width * COLON_ACROSS - mark.size.width / 2f, size.height / 2 - mark.size.height * COLON_LIFT)
        drawText(mark, color = ink, topLeft = at)
    }
}

/** One wheel, drawn at the place [turn] has it. For TalkBack it is a slider with its name and its number. */
@Composable
private fun WheelColumn(wheel: Wheel, turn: WheelTurn, events: WheelEvents, modifier: Modifier = Modifier) {
    val name = str(
        when (wheel) {
            Wheel.Hour -> R.string.py_rules_hour
            Wheel.Minute -> R.string.py_rules_minute
            Wheel.Half -> R.string.py_rules_am_or_pm
        },
    )
    val measurer = rememberTextMeasurer(FACES_KEPT)
    val style = OkType.label.copy(fontSize = 29.sp, lineHeight = 31.sp, fontWeight = FontWeight.Bold)
    val ink = MaterialTheme.colorScheme.onSurface
    val faint = if (AppTheme.colors.dark) WHEEL_FAINT_DARK else WHEEL_FAINT
    val set: (Int) -> Unit = {
        turn.turnWheel(wheel, it)
        events.landed(turn.minute)
    }
    Canvas(
        modifier
            .fillMaxHeight()
            .pointerInput(wheel, turn, events) { wheelGestures(wheel, turn, events) }
            .semantics {
                val now = turn.valueOf(wheel)
                contentDescription = name
                stateDescription = faceOf(wheel, now)
                if (wheel == Wheel.Half) {
                    onClick { set(1 - now); true }
                } else {
                    progressBarRangeInfo = ProgressBarRangeInfo(now.toFloat(), 0f..(wheel.count - 1).toFloat(), wheel.count - 2)
                    setProgress { to ->
                        val next = to.roundToInt().coerceIn(0, wheel.count - 1)
                        if (next != now) set(next)
                        next != now
                    }
                }
            },
    ) {
        val at = turn.placeOf(wheel)
        val middle = at.roundToInt()
        for (row in middle - ROWS_EACH_SIDE..middle + ROWS_EACH_SIDE) {
            val face = if (wheel == Wheel.Half && row !in 0..1) null else wheelRow(row - at)
            if (face != null) drawFace(measurer.measure(faceOf(wheel, row), style), face, if (face.chosen) ink else faint)
        }
    }
}

/** One number on the curve of its wheel. */
private fun DrawScope.drawFace(words: TextLayoutResult, row: WheelRow, ink: Color) {
    val middle = Offset(size.width / 2, size.height / 2 + row.down * WHEEL_ROW.toPx())
    withTransform({ scale(row.wide, row.tall, middle) }) {
        drawText(words, color = ink, topLeft = middle - Offset(words.size.width / 2f, words.size.height / 2f), alpha = row.alpha)
    }
}

/**
 * A finger on a wheel turns it and keeps it, so the page does not scroll under it. Up where it came down is a
 * tap: the wheel turns by as many rows as the tap is from the middle, and AM and PM change places. A finger
 * that is taken away puts the wheels back as they were.
 */
private suspend fun PointerInputScope.wheelGestures(wheel: Wheel, turn: WheelTurn, events: WheelEvents) {
    val step = WHEEL_ROW.toPx()
    awaitEachGesture {
        val down = awaitFirstDown()
        down.consume()
        val before = turn.minute
        val from = turn.hold(wheel)
        val moves = WheelMoves()
        val slop = viewConfiguration.touchSlop
        var told = false
        var slipped: Float? = null
        val lift = followFinger(down) { change ->
            val gone = change.position.y - down.position.y
            // The first few pixels are the finger settling: the wheel starts from there and does not jump.
            val slip = slipped ?: (slop * sign(gone)).takeIf { abs(gone) > slop }
            slipped = slip
            if (slip != null) {
                val place = from - (gone - slip) / step
                if (turn.drag(wheel, place)) {
                    told = true
                    events.turned(turn.minute)
                }
                moves.add(change.uptimeMillis, place)
            }
        }
        when {
            lift == null -> turn.putBack(before)
            slipped == null -> turn.tap(wheel, tapSteps((down.position.y - size.height / 2f) / density))
            else -> turn.letGo(wheel, moves.push(lift.uptimeMillis))
        }
        if (told || turn.minute != before) events.landed(turn.minute)
    }
}

/**
 * Keeps the finger that came [down], telling [onMove] each move of it. Returns the change that lifts it, or null
 * when it was taken away.
 */
private suspend fun AwaitPointerEventScope.followFinger(
    down: PointerInputChange,
    onMove: (PointerInputChange) -> Unit,
): PointerInputChange? {
    var change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
    while (change != null && change.pressed && !change.isConsumed) {
        change.consume()
        onMove(change)
        change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
    }
    return change?.takeIf { !it.pressed && !it.isConsumed }?.also { it.consume() }
}

/** Where a wheel was over the last moment of a turn, to tell how fast the finger let it go. */
private class WheelMoves {
    private val seen = ArrayDeque<Pair<Long, Float>>()

    fun add(at: Long, place: Float) {
        seen.addLast(at to place)
        while (seen.size > 2 && at - seen.first().first > PUSH_MS) seen.removeFirst()
    }

    /** Rows a second when the finger [left]; none when it had come to rest. */
    fun push(left: Long): Float {
        val first = seen.firstOrNull() ?: return 0f
        val last = seen.last()
        if (left - last.first > RESTED_MS || last.first <= first.first) return 0f
        return (last.second - first.second) / (last.first - first.first) * MS_PER_SECOND
    }
}
