package com.shahaabapps.watchdog.feature.focus

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.CupertinoSegmentedControl
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.watchdog.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** The rows' names, top to bottom: the day is read from 6 AM. */
private val ROW_NAMES = listOf(R.string.inbox_morning, R.string.inbox_afternoon, R.string.inbox_evening, R.string.ph_night)

/** Hours in one row. */
private const val ROW_HOURS = ROW_BARS / 2

/** A row's track: 48dp, so a finger always has room. */
private val TRACK_HEIGHT = 48.dp

/** A touch this far above or below a track still counts as on it. */
private val TRACK_SLACK = 5.dp

/** The bubble's top is this far above the top of the row under the finger. */
private val BUBBLE_LIFT = 30.dp

/** The bubble may hang this far past the sides of the bars. */
private val BUBBLE_OVERHANG = 6.dp

/** A finger that has rested on the bars this long is shown its time, before it is known what it will do. */
private const val REST_MS = 90L

/** After a tap the bubble shows the new time this long. */
private const val TAP_SHOWS_MS = 500L

/** A row's track behind its bars, in light and in dark. */
private val TRACK = Color(0xFFF1F5FC)
private val TRACK_DARK = Color(0xFF213558)

/** The bubble and its words, in light and in dark. */
private val BUBBLE = Color(0xFF14213D)
private val BUBBLE_DARK = Color(0xFFFFB01F)

/** "Half hours" shows the bars; "Custom" shows the exact-minute controls. */
@Composable
internal fun HoursModeSwitch(custom: Boolean, onChange: (Boolean) -> Unit) {
    CupertinoSegmentedControl(
        options = listOf(str(R.string.ph_half_hours), str(R.string.ph_custom)),
        selectedIndex = if (custom) 1 else 0,
        onSelect = { onChange(it == 1) },
        modifier = Modifier.fillMaxWidth(),
    )
}

/**
 * The day as 48 bars in four rows from 6 AM, standing where the phone is open
 * and flat for the closed stretch. Tap a bar to bring the nearer end to it, or
 * pull an end. Times snap to half hours only when the parent taps or pulls;
 * until then an exact minute is drawn as it is.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun HourBars(
    start: Int,
    end: Int,
    hint: String,
    onChange: (Int, Int) -> Unit,
    modifier: Modifier = Modifier,
    /** What the two ends are called in the bubble ("Bedtime 9 PM"); without it, "From" and "Until". */
    ends: EndWords? = null,
    /** "Show me how" is playing: a finger is drawn pulling over the bars. The bars themselves do not change. */
    demo: Boolean = false,
    onDemoEnd: () -> Unit = {},
) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val haptics = LocalHapticFeedback.current
    val now by rememberUpdatedState(start to end)
    val change by rememberUpdatedState { from: Int, until: Int ->
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onChange(from, until)
    }
    val scope = rememberCoroutineScope()
    val swell = rememberFingerSwell()
    val finger = remember(scope, swell) { FingerMark(swell, scope) }
    val band = remember { TrackBand() }
    val inView = remember { BringIntoViewRequester() }
    LaunchedEffect(demo) { if (demo) inView.bringIntoView() }
    val frame = rememberDemoShare(demo, onDemoEnd)?.let { demoFrame(it) }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier.fillMaxWidth().bringIntoViewRequester(inView).pointerInput(rtl, finger) {
                barGestures(rtl, band, now = { now }, events = BarEvents({ from, until -> change(from, until) }, finger))
            },
        ) {
            BarRows(start, end, rtl, band, swell)
            EndsForTalkBack(start, end, onChange, Modifier.matchParentSize())
            rememberFadingBubble(finger.bubble)?.let {
                val words = bubbleWords(it.value.pull == Pull.Start, start, end, ends)
                TimeBubble(it.value, words, Modifier.matchParentSize(), it.alpha)
            }
            if (frame != null) {
                DemoFinger(frame, rtl, trackMiddle = { (band.top + band.bottom) / 2 }, modifier = Modifier.matchParentSize())
            }
        }
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth().heightIn(min = 41.dp)) {
            Text(
                hint,
                style = OkType.small.copy(fontSize = 14.5.sp, lineHeight = 20.sp),
                color = AppTheme.colors.secondaryLabel,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** Where the first row's track sits inside its row, in pixels. Every row is laid out the same. */
private class TrackBand {
    var top = 0f
    var bottom = 0f
}

/** The bubble over the bars: the finger's [x], the [row] under it and the end it holds. */
private data class Bubble(val x: Float, val row: Int, val pull: Pull)

/** The mark of a finger on the bars: the bubble over it, and the bars that swell under it. */
@Stable
private class FingerMark(private val swell: FingerSwell, private val scope: CoroutineScope) {
    var bubble by mutableStateOf<Bubble?>(null)
        private set

    /** Takes the bubble of a tap away again. */
    private var going: Job? = null

    /** The finger is on the bars, at [over]. */
    fun at(over: Bubble) {
        going?.cancel()
        bubble = over
        swell.at(over.x, over.row)
    }

    /** The finger is gone. */
    fun up() {
        going?.cancel()
        bubble = null
        swell.up()
    }

    /** The finger tapped the bars at [over]: the new time shows for a moment. */
    fun tapped(over: Bubble) {
        at(over)
        going = scope.launch {
            delay(TAP_SHOWS_MS)
            up()
        }
    }
}

/** What the bars tell the screen: a new window, and where the finger is. */
private class BarEvents(val change: (Int, Int) -> Unit, val finger: FingerMark)

/** How a finger that came down on the bars went on. */
private sealed interface Hold {
    /** It scrolled the sheet, or was taken away: nothing for the bars. */
    object None : Hold

    /** It went up where it came down. */
    object Tap : Hold

    /** It holds an end, and is now at [at]. */
    data class Pulling(val at: Offset) : Hold
}

/**
 * A tap moves the nearer end to the tapped bar. A pull starts with a sideways
 * move, or after a long press; from then on the finger is kept, also up and
 * down across the rows. A move that starts up or down is left to the sheet, so
 * it still scrolls with a finger on the bars, and such a move is never a tap.
 */
private suspend fun PointerInputScope.barGestures(rtl: Boolean, band: TrackBand, now: () -> Pair<Int, Int>, events: BarEvents) {
    awaitEachGesture {
        val down = awaitFirstDown()
        val width = size.width.toFloat()
        val height = size.height.toFloat()
        val slack = TRACK_SLACK.toPx()
        if (!inTrack(down.position.y, height / ROWS, band.top - slack, band.bottom + slack)) return@awaitEachGesture
        var last = now()
        // Where the finger first came down decides what it holds, not where it got to.
        val grab = grabAt(cellAt(down.position.x, down.position.y, width, height, rtl), last.first, last.second)
        val move = { at: Offset ->
            val next = pulled(grab, cellAt(at.x, at.y, width, height, rtl), last)
            if (next != last) {
                last = next
                events.change(next.first, next.second)
            }
            events.finger.at(Bubble(at.x, rowAt(at.y, height), grab.pull))
        }
        val under = Bubble(down.position.x, rowAt(down.position.y, height), grab.pull)
        when (val hold = awaitHold(down) { events.finger.at(under) }) {
            Hold.None -> events.finger.up()
            Hold.Tap -> {
                events.finger.tapped(under)
                tapped(grab, last).let { if (it != last) events.change(it.first, it.second) }
            }
            is Hold.Pulling -> try {
                move(hold.at)
                drag(down.id) { change ->
                    change.consume()
                    move(change.position)
                }
            } finally {
                events.finger.up()
            }
        }
    }
}

/**
 * Waits to see what the finger does: lifts (a tap), goes sideways or stays put (a pull), or goes up or down
 * (a scroll). [onRest] is told once it has rested a moment and none of these is settled yet.
 */
private suspend fun AwaitPointerEventScope.awaitHold(down: PointerInputChange, onRest: () -> Unit): Hold {
    val quick = withTimeoutOrNull(REST_MS) { firstHold(down) }
    if (quick != null) return quick
    onRest()
    // Still down and still in place after a long press: the finger holds the bars.
    return withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis - REST_MS) { firstHold(down) } ?: Hold.Pulling(down.position)
}

/** The first thing the moves of the finger that came [down] settle. */
private suspend fun AwaitPointerEventScope.firstHold(down: PointerInputChange): Hold {
    var found: Hold? = null
    while (found == null) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
        found = holdAfter(change, down.position, viewConfiguration.touchSlop)
    }
    return found
}

/** What one move of the finger settles, or null while it could still become anything. */
private fun holdAfter(change: PointerInputChange?, from: Offset, slop: Float): Hold? {
    if (change == null || change.isConsumed) return Hold.None
    val across = abs(change.position.x - from.x)
    val along = abs(change.position.y - from.y)
    return when {
        !change.pressed -> Hold.Tap.also { change.consume() }
        across > slop && across >= along -> Hold.Pulling(change.position).also { change.consume() }
        along > slop -> Hold.None
        else -> null
    }
}

/** The four rows, each with its name above and its hours below. */
@Composable
private fun BarRows(start: Int, end: Int, rtl: Boolean, band: TrackBand, swell: FingerSwell) {
    val track = if (AppTheme.colors.dark) TRACK_DARK else TRACK
    val motion = rememberBarMotion(List(SLOTS) { cell -> openPart(slotOf(cell), start, end) }, swell)
    Column(modifier = Modifier.fillMaxWidth()) {
        ROW_NAMES.forEachIndexed { row, name ->
            Column(modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp)) {
                Text(
                    str(name),
                    style = OkType.small.copy(fontSize = 13.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 2.dp, bottom = 2.dp).clearAndSetSemantics { },
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(TRACK_HEIGHT)
                        .onPlaced {
                            // Every row is the same, so the first one's track tells where they all are.
                            if (row == 0) {
                                band.top = it.positionInParent().y
                                band.bottom = band.top + it.size.height
                            }
                        }
                        .clip(RoundedCornerShape(11.dp))
                        .background(track),
                ) {
                    RowCanvas(row, start, end, rtl, swell, motion)
                }
                HourLabels(row)
            }
        }
    }
}

/**
 * The time of the end being pulled, floating above the row under the finger. Sighted help only.
 * [alpha] is how strongly it shows, as it fades in and out.
 */
@Composable
private fun TimeBubble(bubble: Bubble, words: String, modifier: Modifier = Modifier, alpha: () -> Float) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier.clearAndSetSemantics { }.layout { measurable, constraints ->
            val placeable = measurable.measure(Constraints())
            val width = constraints.maxWidth.toFloat()
            // What is placed is the bubble with the room for its shadow round it.
            val room = BUBBLE_SHADOW_ROOM.toPx()
            val x = bubbleLeft(bubble.x, placeable.width.toFloat(), width, BUBBLE_OVERHANG.toPx() + room).roundToInt()
            val y = bubble.row * constraints.maxHeight / ROWS - BUBBLE_LIFT.roundToPx() - room.roundToInt()
            // The finger's place is counted from the left in every language, so this is not mirrored.
            layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(x, y) }
        },
    ) {
        val dark = AppTheme.colors.dark
        BubbleFade(alpha) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .shadow(6.dp, shape)
                    .background(if (dark) BUBBLE_DARK else BUBBLE, shape)
                    .heightIn(min = 37.dp)
                    .padding(horizontal = 14.dp),
            ) {
                Text(
                    words,
                    style = OkType.label.copy(fontWeight = FontWeight.Bold),
                    color = if (dark) BUBBLE else Color.White,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

/** What the bubble says for the end being pulled: "Bedtime 9 PM", or "From 9:00 PM" for bars with unnamed ends. */
private fun bubbleWords(pullsStart: Boolean, start: Int, end: Int, ends: EndWords?): String = when {
    ends == null -> if (pullsStart) str(R.string.ph_from_x, clock(start)) else str(R.string.p_until_x, clock(end))
    pullsStart -> str(ends.startAt, shortClock(start))
    else -> str(ends.endAt, shortClock(end))
}

/**
 * TalkBack can't pull or tap the bars: each end is a slider it can move by half
 * hours ("From, 9:00 PM"), with "earlier" and "later" in its actions menu.
 */
@Composable
private fun EndsForTalkBack(start: Int, end: Int, onChange: (Int, Int) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier = modifier) {
        EndSlider(
            words = StepWords(str(R.string.p_from), str(R.string.pe_from_earlier), str(R.string.pe_from_later)),
            minute = start,
            other = end,
            onSet = { onChange(it, end) },
            modifier = Modifier.weight(1f),
        )
        EndSlider(
            words = StepWords(str(R.string.p_until), str(R.string.pe_until_earlier), str(R.string.pe_until_later)),
            minute = end,
            other = start,
            onSet = { onChange(start, it) },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun EndSlider(words: StepWords, minute: Int, other: Int, onSet: (Int) -> Unit, modifier: Modifier = Modifier) {
    val step = { later: Boolean ->
        onSet(halfStep(minute, later, other))
        true
    }
    Box(
        modifier = modifier.fillMaxHeight().semantics {
            contentDescription = words.label
            stateDescription = clock(minute)
            progressBarRangeInfo = ProgressBarRangeInfo(minute.toFloat(), 0f..LAST_SLOT_MINUTE.toFloat(), SLOTS - 2)
            setProgress { value ->
                val to = snapToSlot(value)
                val moves = to != minute && to != other
                if (moves) onSet(to)
                moves
            }
            customActions = listOf(
                CustomAccessibilityAction(words.earlier) { step(false) },
                CustomAccessibilityAction(words.later) { step(true) },
            )
        },
    )
}

/** The hours of [row] under its bars, each starting where its two bars do. Sighted help only. */
@Composable
private fun HourLabels(row: Int) {
    Row(modifier = Modifier.fillMaxWidth().padding(start = 3.dp, top = 2.dp).clearAndSetSemantics { }) {
        for (hour in 0 until ROW_HOURS) {
            val time = clock(minuteAtLine(2 * (row * ROW_HOURS + hour)))
            Text(
                // The row's first hour in full without its minutes, "6 AM"; then only the number, "7".
                if (hour == 0) time.replace(":00", "") else time.substringBefore(":"),
                style = OkType.small.copy(fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.SemiBold),
                color = AppTheme.colors.secondaryLabel,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Visible,
                modifier = Modifier.weight(1f),
            )
        }
    }
}
