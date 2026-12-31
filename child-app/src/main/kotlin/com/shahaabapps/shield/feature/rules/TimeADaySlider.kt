package com.shahaabapps.shield.feature.rules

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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.text.LockWords
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.tracked
import com.shahaabapps.shield.R
import com.shahaabapps.shield.feature.kid.kidColors
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/** The times a day a child can choose for an app: the bar rests only on these. */
internal val LIMIT_CHOICES = listOf(15, 30, 45, 60, 90, 120, 180)

/** The time nearest to [part] (0 to 1) of the bar, whose end is the longest one. */
internal fun limitAt(part: Float): Int {
    val minutes = part * LIMIT_CHOICES.last()
    return LIMIT_CHOICES.minBy { abs(it - minutes) }
}

private val TRACK_HEIGHT = 62.dp
private val TRACK_RADIUS = 22.dp
private val MIN_FILL = 30.dp
private val GRIP_WIDTH = 7.dp
private val GRIP_HEIGHT = 30.dp
private val GRIP_INSET = 10.dp
private val MARK_WIDTH = 2.dp
private const val PARTS = 8
private const val BIG_TRACKING = -0.04f
private val MARK = Color(0x1A14213D)
private val MARK_DARK = Color(0x1AFFFFFF)
private val FILL = listOf(Color(0xFF8FC0FF), Color(0xFF4F95FF))
private val FILL_DARK = listOf(Color(0xFF2B57AE), Color(0xFF3F7DF4))

/** The time in large figures with "a day" beside it, and under it a wide bar to drag or tap. */
@Composable
internal fun TimeADaySlider(minutes: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    val name = str(R.string.kx_time_a_day)
    val said = str(R.string.kt_x_a_day, LockWords.minutes(minutes))
    val last = LIMIT_CHOICES.lastIndex
    Column(
        modifier.fillMaxWidth().clearAndSetSemantics {
            contentDescription = name
            stateDescription = said
            progressBarRangeInfo = ProgressBarRangeInfo(LIMIT_CHOICES.indexOf(minutes).toFloat(), 0f..last.toFloat(), last - 1)
            setProgress { to ->
                onChange(LIMIT_CHOICES[to.roundToInt().coerceIn(0, last)])
                true
            }
        },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                LockWords.minutes(minutes),
                color = kidColors.ink,
                style = OkType.pageTitle.copy(fontSize = 30.sp, lineHeight = 35.sp).tracked(BIG_TRACKING),
                maxLines = 1,
                modifier = Modifier.alignByBaseline(),
            )
            Text(
                str(R.string.kt_a_day),
                color = kidColors.muted,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                modifier = Modifier.alignByBaseline(),
            )
        }
        SliderTrack(minutes, onChange, Modifier.padding(top = 8.dp))
    }
}

/** The bar: a tap sets the time there, a sideways drag moves it. Up and down still scrolls the page. */
@Composable
private fun SliderTrack(minutes: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val change by rememberUpdatedState(onChange)
    val dark = AppTheme.colors.dark
    val colours = if (dark) FILL_DARK else FILL
    val mark = if (dark) MARK_DARK else MARK
    Box(
        modifier
            .fillMaxWidth()
            .height(TRACK_HEIGHT)
            .clip(RoundedCornerShape(TRACK_RADIUS))
            .background(kidColors.track)
            .pointerInput(rtl) { detectTapGestures { change(limitAt(along(it.x, size.width, rtl))) } }
            .pointerInput(rtl) {
                detectHorizontalDragGestures { pointer, _ ->
                    pointer.consume()
                    change(limitAt(along(pointer.position.x, size.width, rtl)))
                }
            }
            .drawBehind {
                val part = size.width / PARTS
                for (i in 1 until PARTS) {
                    drawRect(mark, Offset(part * i - MARK_WIDTH.toPx(), 0f), Size(MARK_WIDTH.toPx(), size.height))
                }
                drawFill(minutes / LIMIT_CHOICES.last().toFloat(), rtl, colours)
            },
    )
}

/** How far [x] is along a bar [width] wide, from its start side: 0 to 1. */
private fun along(x: Float, width: Int, rtl: Boolean): Float =
    if (width <= 0) 0f else ((if (rtl) width - x else x) / width).coerceIn(0f, 1f)

/** The filled [part] of the bar from its start side, with a white grip at its end. */
private fun DrawScope.drawFill(part: Float, rtl: Boolean, colours: List<Color>) {
    // Never thinner than the grip needs.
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
    drawRoundRect(
        color = Color.White,
        topLeft = Offset(gripX, (size.height - grip.height) / 2),
        size = grip,
        cornerRadius = CornerRadius(grip.width / 2),
    )
}
