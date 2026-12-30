package com.shahaabapps.watchdog.feature.usage

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.focus.BAR_UNITS
import com.shahaabapps.watchdog.feature.focus.BUBBLE_SHADOW_ROOM
import com.shahaabapps.watchdog.feature.focus.BarMotion
import com.shahaabapps.watchdog.feature.focus.BarPart
import com.shahaabapps.watchdog.feature.focus.BubbleFade
import com.shahaabapps.watchdog.feature.focus.DEMO_DOWN
import com.shahaabapps.watchdog.feature.focus.DemoFinger
import com.shahaabapps.watchdog.feature.focus.DemoFrame
import com.shahaabapps.watchdog.feature.focus.GRIP_UNITS
import com.shahaabapps.watchdog.feature.focus.ROWS
import com.shahaabapps.watchdog.feature.focus.ROW_BARS
import com.shahaabapps.watchdog.feature.focus.SLOT_MINUTES
import com.shahaabapps.watchdog.feature.focus.barLeft
import com.shahaabapps.watchdog.feature.focus.barWidth
import com.shahaabapps.watchdog.feature.focus.cellAt
import com.shahaabapps.watchdog.feature.focus.dayTint
import com.shahaabapps.watchdog.feature.focus.demoFrame
import com.shahaabapps.watchdog.feature.focus.demoX
import com.shahaabapps.watchdog.feature.focus.drawStandingBar
import com.shahaabapps.watchdog.feature.focus.frameOf
import com.shahaabapps.watchdog.feature.focus.inTrack
import com.shahaabapps.watchdog.feature.focus.rememberBarMotion
import com.shahaabapps.watchdog.feature.focus.rememberDemoShare
import com.shahaabapps.watchdog.feature.focus.rememberFadingBubble
import com.shahaabapps.watchdog.feature.focus.rowAt
import com.shahaabapps.watchdog.feature.home.clock
import com.shahaabapps.watchdog.util.MINUTES_PER_HOUR
import java.util.BitSet
import kotlin.math.abs
import kotlin.math.roundToInt

/*
 * An app's day as 48 bars in four rows from 6 AM (prototype `bars9`): a bar
 * stands for every open half hour, in the colour of the sky at that time, and
 * lies flat for a closed one. Any set of half hours can be open, so a finger
 * slides over the bars to open or close them; the bars for bedtime and school
 * (feature.focus) hold one stretch and are pulled by their ends instead. The
 * rows read from the left in every language, as the design has them.
 */

private val ROW_NAMES = listOf(R.string.inbox_morning, R.string.inbox_afternoon, R.string.inbox_evening, R.string.ph_night)

/** Hours in one row. */
private const val ROW_HOURS = ROW_BARS / 2

private val TRACK_HEIGHT = 56.dp
private val TRACK_SLACK = 5.dp
private val GROUND_GAP = 4.dp
private val STUB_HEIGHT = 9.dp
private val STUB_ROUND = 4.dp
private val GRIP_HEIGHT = 16.dp
private val GRIP_TOP = 22.dp
private val BUBBLE_LIFT = 34.dp
private val BUBBLE_OVERHANG = 6.dp

/** A stretch shorter than an hour has no grips. */
private const val GRIP_MIN_MINUTES = MINUTES_PER_HOUR

/** A grip sits this far in from the end of its bar, on the design's 330-wide row. */
private const val GRIP_INSET_UNITS = 3.5f

private const val GRIP_ALPHA = 0.95f

private val STUB = Color(0xFFC4D2EA)
private val STUB_DARK = Color(0xFF455D85)
private val TRACK = Color(0xFFF1F5FC)
private val TRACK_DARK = Color(0xFF213558)
private val BUBBLE = Color(0xFF14213D)
private val BUBBLE_CLOSES = Color(0xFFE5484D)

/** Where the first row's track sits inside its row, in pixels. Every row is laid out the same. */
private class TrackBand {
    var top = 0f
    var bottom = 0f
}

/** The words over the finger: where it is, the row under it, and whether it is closing hours. */
private class SlideBubble(val x: Float, val row: Int, val words: String, val closes: Boolean)

/** What a finger on the bars does. */
internal class SlideEvents(
    /** The finger came down on half hour `from` (counted from 6 AM) and is now on `to`; returns what the bubble says. */
    val slide: (from: Int, to: Int) -> Pair<String, Boolean>,
    /** The finger went up: what it showed is to be kept. */
    val done: () -> Unit,
    /** The finger was taken away: what it showed is dropped. */
    val cancel: () -> Unit,
)

/** What the bars show while the demo's finger slides over them: the day such a slide would give, and the bubble's words. */
internal class DemoSlide(val bits: BitSet, val words: String, val opens: Boolean)

/**
 * The slide "Show me how" draws over bars of [size] (width, height) showing [bits]: from where its finger came
 * down to where it is in [frame], worked out as a real slide is. Null while the finger is not holding the bars.
 * Nothing of it is kept: the hours being edited stay as they are.
 */
internal fun demoSlide(frame: DemoFrame, size: Pair<Float, Float>, bits: BitSet): DemoSlide? {
    val (width, height) = size
    if (!frame.holds || width <= 0f || height <= 0f) return null
    val y = DEMO_DOWN * height
    val first = cellAt(demoX(0f, width, false), y, width, height, false)
    val reached = cellAt(demoX(frame.along, width, false), y, width, height, false)
    val (after, opens) = slid(bits, first, reached)
    return DemoSlide(after, slideSay(after, reached, opens), opens)
}

/**
 * The bars of one day, [bits] being its 1440 minutes from 6 AM. Sliding reports
 * each half hour the finger reaches; nothing is kept until it goes up. TalkBack
 * hears what the day is; exact times are set under "Custom". With [demo],
 * "Show me how" is playing: a finger is drawn sliding over the bars, and
 * nothing it shows is handed to [events].
 */
@Composable
internal fun HoursBars(
    bits: BitSet,
    events: SlideEvents,
    modifier: Modifier = Modifier,
    demo: Boolean = false,
    onDemoEnd: () -> Unit = {},
) {
    val haptics = LocalHapticFeedback.current
    val now by rememberUpdatedState(events)
    val band = remember { TrackBand() }
    var bubble by remember { mutableStateOf<SlideBubble?>(null) }
    var area by remember { mutableStateOf(IntSize.Zero) }
    val frame = rememberDemoShare(demo, onDemoEnd)?.let { demoFrame(it) }
    val width = area.width.toFloat()
    val height = area.height.toFloat()
    // While the demo's finger holds the bars they show its slide; the real hours are not touched.
    val shown = frame?.let { demoSlide(it, width to height, bits) }
    val said = str(R.string.ph_half_hours_from_6_am_x, hoursSay(bits))
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .semantics { contentDescription = said }
                .onSizeChanged { area = it }
                .pointerInput(Unit) {
                    slideGestures(
                        band,
                        onCell = { from, to, x, row ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val (words, opens) = now.slide(from, to)
                            bubble = SlideBubble(x, row, words, !opens)
                        },
                        onEnd = { kept ->
                            bubble = null
                            if (kept) now.done() else now.cancel()
                        },
                    )
                },
        ) {
            BarRows(shown?.bits ?: bits, band)
            rememberFadingBubble(bubble)?.let { SlideBubbleBox(it.value, Modifier.matchParentSize(), it.alpha) }
            if (frame != null) {
                if (shown != null && bubble == null) {
                    val over = SlideBubble(demoX(frame.along, width, false), rowAt(DEMO_DOWN * height, height), shown.words, !shown.opens)
                    SlideBubbleBox(over, Modifier.matchParentSize())
                }
                DemoFinger(frame, false, trackMiddle = { (band.top + band.bottom) / 2 }, modifier = Modifier.matchParentSize())
            }
        }
    }
}

/**
 * A tap flips the half hour under it. A slide starts with a sideways move and then
 * keeps the finger, also up and down across the rows. A move that starts up or
 * down is left to the page, so it still scrolls with a finger on the bars.
 */
private suspend fun PointerInputScope.slideGestures(
    band: TrackBand,
    onCell: (from: Int, to: Int, x: Float, row: Int) -> Unit,
    onEnd: (kept: Boolean) -> Unit,
) {
    awaitEachGesture {
        val down = awaitFirstDown()
        val width = size.width.toFloat()
        val height = size.height.toFloat()
        val slack = TRACK_SLACK.toPx()
        if (!inTrack(down.position.y, height / ROWS, band.top - slack, band.bottom + slack)) return@awaitEachGesture
        val first = cellAt(down.position.x, down.position.y, width, height, false)
        val move = firstMove(down) ?: return@awaitEachGesture
        if (!move.pressed) {
            // Up where it came down: a tap.
            move.consume()
            onCell(first, first, move.position.x, rowAt(down.position.y, height))
            onEnd(true)
            return@awaitEachGesture
        }
        var last = -1
        var kept = false
        try {
            kept = followSlide(move) { at ->
                val cell = cellAt(at.x, at.y, width, height, false)
                if (cell != last) {
                    last = cell
                    onCell(first, cell, at.x, rowAt(at.y, height))
                }
            }
        } finally {
            onEnd(kept)
        }
    }
}

/**
 * Follows the finger that came [down] until it is clear what it does: the change that lifts it
 * in place (a tap), the first one that has moved sideways (a slide), or null when the move
 * belongs to the page (up or down) or something else took it.
 */
private suspend fun AwaitPointerEventScope.firstMove(down: PointerInputChange): PointerInputChange? {
    while (true) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
        if (change == null || change.isConsumed) return null
        val across = abs(change.position.x - down.position.x)
        val along = abs(change.position.y - down.position.y)
        val slides = across > viewConfiguration.touchSlop && across >= along
        if (!change.pressed || slides) return change
        if (along > viewConfiguration.touchSlop) return null
    }
}

/** Keeps the finger of a slide from [start], telling [onAt] where it is. True when it lifted, false when it was taken away. */
private suspend fun AwaitPointerEventScope.followSlide(start: PointerInputChange, onAt: (Offset) -> Unit): Boolean {
    var change = start
    while (true) {
        change.consume()
        if (!change.pressed) return true
        onAt(change.position)
        change = awaitPointerEvent().changes.firstOrNull { it.id == start.id } ?: return false
    }
}

/** The four rows, each with its name above and its hours below. */
@Composable
private fun BarRows(bits: BitSet, band: TrackBand) {
    val dark = AppTheme.colors.dark
    val motion = rememberBarMotion(List(ROWS * ROW_BARS) { cell -> cellPart(bits, cell)?.let { BarPart(it.first, it.second) } })
    Column(modifier = Modifier.fillMaxWidth().clearAndSetSemantics { }) {
        ROW_NAMES.forEachIndexed { row, name ->
            Column(modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                Text(
                    str(name),
                    style = OkType.small.copy(fontSize = 14.5.sp, lineHeight = 17.sp, fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    modifier = Modifier.padding(start = 2.dp, bottom = 3.dp),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(TRACK_HEIGHT)
                        .onPlaced {
                            if (row == 0) {
                                band.top = it.positionInParent().y
                                band.bottom = band.top + it.size.height
                            }
                        }
                        .clip(RoundedCornerShape(13.dp))
                        .background(if (dark) TRACK_DARK else TRACK),
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) { drawRow(bits, row, if (dark) STUB_DARK else STUB, motion) }
                }
                HourNames(row)
            }
        }
    }
}

/** Under a row: its six hours, the first with AM or PM ("6 AM", then 7, 8, ...). */
@Composable
private fun HourNames(row: Int) {
    Row(modifier = Modifier.fillMaxWidth().padding(top = 3.dp)) {
        for (hour in 0 until ROW_HOURS) {
            val minute = clockAt((row * ROW_HOURS + hour) * MINUTES_PER_HOUR)
            Text(
                if (hour == 0) clock(minute) else clock(minute).substringBefore(' '),
                style = OkType.small.copy(fontSize = 13.sp, lineHeight = 15.sp, fontWeight = FontWeight.SemiBold),
                color = AppTheme.colors.secondaryLabel,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.weight(1f).padding(start = 3.dp),
            )
        }
    }
}

/**
 * One row: a stub for every half hour, a bar over the open part of each, and a grip at both ends of a long open stretch.
 * With [motion] the bars rise and sink; without it they are simply drawn as they are.
 */
private fun DrawScope.drawRow(bits: BitSet, row: Int, idle: Color, motion: BarMotion?) {
    val bar = barWidth(size.width)
    val ground = size.height - GROUND_GAP.toPx()
    val grips = gripCells(bits)
    for (column in 0 until ROW_BARS) {
        val cell = row * ROW_BARS + column
        val left = barLeft(column, size.width, false)
        drawRoundRect(idle, Offset(left, ground - STUB_HEIGHT.toPx()), Size(bar, STUB_HEIGHT.toPx()), CornerRadius(STUB_ROUND.toPx()))
        val now = motion.frameOf(cell, cellPart(bits, cell)?.let { BarPart(it.first, it.second) })
        val part = now.part ?: continue
        val tint = now.tint(idle, dayTint(clockAt(cell * SLOT_MINUTES + SLOT_MINUTES / 2)))
        drawStandingBar(left + part.from * bar, (part.to - part.from) * bar, ground, tint, now.rise)
        val grip = bar * GRIP_UNITS / BAR_UNITS
        val inset = bar * GRIP_INSET_UNITS / BAR_UNITS
        if (now.grips && cell in grips.first) drawGrip(left + part.from * bar + inset, grip)
        if (now.grips && cell in grips.second) drawGrip(left + part.to * bar - inset - grip, grip)
    }
}

/** The half hours an open stretch of an hour or more starts in, and those it ends in. None when the whole day is open. */
private fun gripCells(bits: BitSet): Pair<Set<Int>, Set<Int>> {
    val runs = runsOf(bits).filter { it.second >= GRIP_MIN_MINUTES }
    if (runs.singleOrNull()?.second == SLOT_MINUTES * ROWS * ROW_BARS) return emptySet<Int>() to emptySet<Int>()
    return runs.map { it.first / SLOT_MINUTES }.toSet() to runs.map { (it.first + it.second - 1) / SLOT_MINUTES }.toSet()
}

private fun DrawScope.drawGrip(left: Float, width: Float) {
    drawRoundRect(
        Color.White.copy(alpha = GRIP_ALPHA),
        topLeft = Offset(left, GRIP_TOP.toPx()),
        size = Size(width, GRIP_HEIGHT.toPx()),
        cornerRadius = CornerRadius(width / 2),
    )
}

/**
 * What the slide is doing, floating above the row under the finger. Sighted help only.
 * [alpha] is how strongly it shows, as it fades in and out.
 */
@Composable
private fun SlideBubbleBox(bubble: SlideBubble, modifier: Modifier = Modifier, alpha: () -> Float = { 1f }) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier.clearAndSetSemantics { }.layout { measurable, constraints ->
            val placeable = measurable.measure(Constraints())
            // What is placed is the bubble with the room for its shadow round it.
            val room = BUBBLE_SHADOW_ROOM.roundToPx()
            val over = BUBBLE_OVERHANG.roundToPx() + room
            val most = (constraints.maxWidth - placeable.width + over).coerceAtLeast(-over)
            val x = (bubble.x - placeable.width / 2f).roundToInt().coerceIn(-over, most)
            val y = bubble.row * constraints.maxHeight / ROWS - BUBBLE_LIFT.roundToPx() - room
            layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(x, y) }
        },
    ) {
        BubbleFade(alpha) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .shadow(6.dp, shape)
                    .background(if (bubble.closes) BUBBLE_CLOSES else BUBBLE, shape)
                    .heightIn(min = 37.dp)
                    .padding(horizontal = 14.dp),
            ) {
                Text(
                    bubble.words,
                    style = OkType.label.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}
