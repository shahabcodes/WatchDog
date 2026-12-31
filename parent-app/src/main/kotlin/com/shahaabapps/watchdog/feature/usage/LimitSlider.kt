package com.shahaabapps.watchdog.feature.usage

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.text.LockWords
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.watchdog.R
import kotlin.math.max
import kotlin.math.roundToInt

/** The bar moves in 5-minute steps, as "Other" does. */
private const val SLIDER_STEP = 5

/** The longest time the bar reaches: the longest chip. Longer times stay under "Other". */
private const val SLIDER_MAX = 180

/** The bar's last stop, one past the longest time: no limit. */
internal const val NO_LIMIT_STOP = SLIDER_MAX / SLIDER_STEP

/** The bar's length in steps: it starts from none at all, so an hour stands at a third of the way. */
private const val STOPS = NO_LIMIT_STOP + 1

/** Where the bar stands for a daily [limit]: 0 is 5 minutes; a time past the bar's end rests at its longest. */
internal fun limitStop(limit: Int?): Int =
    if (limit == null) NO_LIMIT_STOP else ((limit + SLIDER_STEP / 2) / SLIDER_STEP).coerceIn(1, NO_LIMIT_STOP) - 1

/** The daily limit a [stop] of the bar stands for; null at its end, for no limit. */
internal fun stopLimit(stop: Int): Int? = if (stop >= NO_LIMIT_STOP) null else (stop.coerceAtLeast(0) + 1) * SLIDER_STEP

private val TRACK_HEIGHT = 62.dp
private val TRACK_RADIUS = 22.dp
private val BIG_VALUE =
    OkType.pageTitle.copy(fontSize = 30.sp, lineHeight = 35.sp, fontWeight = FontWeight(790), letterSpacing = (-0.04).em)
private val A_DAY = OkType.small.copy(fontSize = 15.5.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
private val MIN_FILL = 30.dp
private val GRIP_WIDTH = 7.dp
private val GRIP_HEIGHT = 30.dp
private val GRIP_INSET = 10.dp
private val MARK_WIDTH = 2.dp

/** The bar is ruled into this many parts. */
private const val PARTS = 8
private const val OFF_ALPHA = 0.45f
private val TRACK = Color(0xFFE3EAF5)
private val MARK = Color(0x1A14213D)
private val MARK_DARK = Color(0x1AFFFFFF)

/** The fill starts at this much of the app's colour, the rest white, and ends at all of it. */
private const val FILL_START = 0.45f
private val GRIP_SHADE = Color(0x4D14213D)
private val GRIP_SHADE_DOWN = 2.dp

/**
 * The daily limit as a bar to drag, under its chips: the time in large figures with
 * "a day" beside it, then the bar on a line of its own, which fills from the start
 * side and ends at "No limit". The time follows the finger and is saved once, when
 * the finger lifts (or at once on a tap). It is filled in [colour], the app's own.
 */
@Composable
internal fun LimitSlider(limit: Int?, enabled: Boolean, colour: Color, onSet: (Int?) -> Unit, modifier: Modifier = Modifier) {
    // The stop under the finger while it drags; null when the bar shows the rule itself.
    var dragged by remember { mutableStateOf<Int?>(null) }
    val stop = dragged ?: limitStop(limit)
    // The rule's own time when nothing is dragged: one set as "Another time" may be past the bar's end.
    val shown = if (dragged == null) limit else stopLimit(stop)
    val commit: (Int) -> Unit = { to ->
        dragged = null
        if (to != limitStop(limit)) onSet(stopLimit(to))
    }
    val spoken = shown?.let { str(R.string.pa_x_a_day, spokenDuration(it)) } ?: str(R.string.p_no_limit)
    Column(
        modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else OFF_ALPHA)
            .clearAndSetSemantics {
                contentDescription = str(R.string.p_time_a_day)
                stateDescription = spoken
                progressBarRangeInfo = ProgressBarRangeInfo(stop.toFloat(), 0f..NO_LIMIT_STOP.toFloat(), NO_LIMIT_STOP - 1)
                if (enabled) {
                    setProgress { to ->
                        commit(to.roundToInt().coerceIn(0, NO_LIMIT_STOP))
                        true
                    }
                } else {
                    disabled()
                }
            },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                shown?.let { LockWords.minutes(it) } ?: str(R.string.p_no_limit),
                style = BIG_VALUE,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                modifier = Modifier.alignByBaseline(),
            )
            if (shown != null) {
                Text(
                    str(R.string.py_a_day),
                    style = A_DAY,
                    color = AppTheme.colors.secondaryLabel,
                    maxLines = 1,
                    modifier = Modifier.alignByBaseline(),
                )
            }
        }
        SliderTrack(
            stop = stop,
            enabled = enabled,
            colour = colour,
            onDrag = { dragged = it },
            onDone = commit,
            onCancel = { dragged = null },
            modifier = Modifier.padding(top = 8.dp).fillMaxWidth(),
        )
    }
}

/** The bar itself: a tap sets the time there; a sideways drag moves it (up and down still scrolls the page). */
@Composable
private fun SliderTrack(
    stop: Int,
    enabled: Boolean,
    colour: Color,
    onDrag: (Int) -> Unit,
    onDone: (Int) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val drag by rememberUpdatedState(onDrag)
    val done by rememberUpdatedState(onDone)
    val cancel by rememberUpdatedState(onCancel)
    val dark = AppTheme.colors.dark
    val colours = remember(colour) { listOf(mixed(Color.White, colour, FILL_START), colour) }
    val mark = if (dark) MARK_DARK else MARK
    Box(
        modifier
            .height(TRACK_HEIGHT)
            .clip(RoundedCornerShape(TRACK_RADIUS))
            .background(if (dark) AppTheme.colors.soft else TRACK)
            .pointerInput(enabled, rtl) {
                if (!enabled) return@pointerInput
                detectTapGestures { done(stopAt(it.x, size.width, rtl)) }
            }
            .pointerInput(enabled, rtl) {
                if (!enabled) return@pointerInput
                var last = 0
                detectHorizontalDragGestures(
                    onDragStart = {
                        last = stopAt(it.x, size.width, rtl)
                        drag(last)
                    },
                    onDragEnd = { done(last) },
                    onDragCancel = { cancel() },
                ) { change, _ ->
                    change.consume()
                    last = stopAt(change.position.x, size.width, rtl)
                    drag(last)
                }
            }
            .drawBehind {
                drawMarks(mark)
                drawFill((stop + 1) / STOPS.toFloat(), rtl, colours)
            },
    )
}

/** The thin lines that rule the bar into [PARTS]. */
private fun DrawScope.drawMarks(color: Color) {
    val part = size.width / PARTS
    for (i in 1 until PARTS) {
        drawRect(color, topLeft = Offset(part * i - MARK_WIDTH.toPx(), 0f), size = Size(MARK_WIDTH.toPx(), size.height))
    }
}

/** The stop nearest to [x] on a bar [width] wide, counted from the start side. */
private fun stopAt(x: Float, width: Int, rtl: Boolean): Int {
    if (width <= 0) return 0
    val along = (if (rtl) width - x else x) / width
    return (along * STOPS).roundToInt().coerceIn(1, STOPS) - 1
}

/** The filled [part] of the bar, growing from the start side, with a white grip at its end. */
private fun DrawScope.drawFill(part: Float, rtl: Boolean, colours: List<Color>) {
    // Never thinner than the grip needs, so the shortest time still shows something to hold.
    val width = max(MIN_FILL.toPx(), size.width * part)
    val x = if (rtl) size.width - width else 0f
    drawRoundRect(
        brush = Brush.horizontalGradient(if (rtl) colours.reversed() else colours, startX = x, endX = x + width),
        topLeft = Offset(x, 0f),
        size = Size(width, size.height),
        cornerRadius = CornerRadius(TRACK_RADIUS.toPx()),
    )
    val grip = Size(GRIP_WIDTH.toPx(), GRIP_HEIGHT.toPx())
    val gripX = if (rtl) x + GRIP_INSET.toPx() else x + width - GRIP_INSET.toPx() - grip.width
    val gripY = (size.height - grip.height) / 2
    drawRoundRect(
        color = GRIP_SHADE,
        topLeft = Offset(gripX, gripY + GRIP_SHADE_DOWN.toPx()),
        size = grip,
        cornerRadius = CornerRadius(grip.width / 2),
    )
    drawRoundRect(
        color = Color.White,
        topLeft = Offset(gripX, gripY),
        size = grip,
        cornerRadius = CornerRadius(grip.width / 2),
    )
}
