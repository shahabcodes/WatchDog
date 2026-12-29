package com.shahaabapps.watchdog.feature.focus

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.components.CupertinoSegmentedControl
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.util.MINUTES_PER_DAY
import com.shahaabapps.watchdog.util.MINUTES_PER_HOUR

/** The hours named under the bars: 12 AM, 6 AM, 12 PM, 6 PM. */
private val LABEL_HOURS = listOf(0, 6, 12, 18)

/** "Half hours" shows the bars; "Custom" shows the exact-minute controls. */
@Composable
internal fun HoursModeSwitch(custom: Boolean, onChange: (Boolean) -> Unit) {
    CupertinoSegmentedControl(
        options = listOf(str(R.string.ph_half_hours), str(R.string.ph_custom)),
        selectedIndex = if (custom) 1 else 0,
        onSelect = { onChange(it == 1) },
        modifier = Modifier.fillMaxWidth(),
        height = 48.dp,
    )
}

/**
 * The day as 48 bars with the closed stretch filled. Pull an end to move it, or
 * pull across open bars to draw the stretch again. Times snap to half hours
 * only when the parent pulls; until then an exact minute is drawn as it is.
 */
@Composable
internal fun HourBars(start: Int, end: Int, tint: Color, onChange: (Int, Int) -> Unit, modifier: Modifier = Modifier) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val haptics = LocalHapticFeedback.current
    val now by rememberUpdatedState(start to end)
    val change by rememberUpdatedState { from: Int, until: Int ->
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onChange(from, until)
    }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(AppTheme.colors.soft)
                .pointerInput(rtl) { pullGestures(rtl, now = { now }, onChange = { from, until -> change(from, until) }) },
        ) {
            BarsCanvas(start, end, tint, rtl)
            EndsForTalkBack(start, end, onChange)
        }
        HourLabels()
        Text(str(R.string.ph_pull_the_bars), style = OkType.small, color = AppTheme.colors.secondaryLabel)
    }
}

/**
 * Sideways pulls only: an up or down move is left to the sheet, so it still
 * scrolls with a finger on the bars.
 */
private suspend fun PointerInputScope.pullGestures(rtl: Boolean, now: () -> Pair<Int, Int>, onChange: (Int, Int) -> Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val first = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() } ?: return@awaitEachGesture
        val width = size.width.toFloat()
        var last = now()
        // Where the finger first came down decides what it holds, not where it got to.
        val pull = pullAt(down.position.x, width, rtl, last.first, last.second)
        val move = { x: Float ->
            val next = pulled(pull, x, width, rtl, last.first, last.second)
            if (next != last) {
                last = next
                onChange(next.first, next.second)
            }
        }
        move(first.position.x)
        horizontalDrag(first.id) { change ->
            change.consume()
            move(change.position.x)
        }
    }
}

@Composable
private fun BarsCanvas(start: Int, end: Int, tint: Color, rtl: Boolean) {
    val idle = AppTheme.colors.secondaryLabel.copy(alpha = 0.3f)
    val knob = MaterialTheme.colorScheme.onSurface
    Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 8.dp)) {
        for (slot in 0 until SLOTS) drawBar(slot, closedPart(slot, start, end), tint, idle, rtl)
        if (start != end) {
            drawKnob(start, knob, rtl)
            // An end at midnight closes the day, so its knob sits at the far edge.
            drawKnob(if (end == 0) MINUTES_PER_DAY else end, knob, rtl)
        }
    }
}

/** One half hour: a short stub when open, a full bar over the closed part of it. */
private fun DrawScope.drawBar(slot: Int, part: BarPart?, tint: Color, idle: Color, rtl: Boolean) {
    val slotWidth = size.width / SLOTS
    val gap = slotWidth * BAR_GAP
    val barWidth = slotWidth - gap
    val left = slotLeft(slot, size.width, rtl) + gap / 2
    val round = CornerRadius(barWidth / BAR_ROUNDING)
    val stub = 7.dp.toPx()
    drawRoundRect(idle, topLeft = Offset(left, size.height - stub), size = Size(barWidth, stub), cornerRadius = round)
    if (part == null) return
    // The part runs along the day, so right-to-left it is counted from the bar's right side.
    val inset = if (rtl) 1f - part.to else part.from
    drawRoundRect(
        tint,
        topLeft = Offset(left + inset * barWidth, 0f),
        size = Size((part.to - part.from) * barWidth, size.height),
        cornerRadius = round,
    )
}

/** The grip at one end of the closed stretch. */
private fun DrawScope.drawKnob(minute: Int, color: Color, rtl: Boolean) {
    val width = 4.dp.toPx()
    val height = size.height * GRIP_HEIGHT
    val x = (minuteX(minute, size.width, rtl) - width / 2).coerceIn(0f, size.width - width)
    val top = (size.height - height) / 2
    drawRoundRect(color, topLeft = Offset(x, top), size = Size(width, height), cornerRadius = CornerRadius(width / 2))
}

/**
 * TalkBack can't pull across bars: each end is a slider it can move by half
 * hours ("From, 9:00 PM"), with "earlier" and "later" in its actions menu.
 */
@Composable
private fun EndsForTalkBack(start: Int, end: Int, onChange: (Int, Int) -> Unit) {
    Row(modifier = Modifier.fillMaxSize()) {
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

/** A few hours named under the bars, each starting where its bar does. Sighted help only. */
@Composable
private fun HourLabels() {
    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp).clearAndSetSemantics { }) {
        for (hour in LABEL_HOURS) {
            Text(
                // "12:00 AM" without its minutes: "12 AM".
                clock(hour * MINUTES_PER_HOUR).replace(":00", ""),
                style = OkType.small,
                color = AppTheme.colors.secondaryLabel,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** The space between two bars, as a share of a bar's slot. */
private const val BAR_GAP = 0.22f

/** A bar's corners: its width divided by this. */
private const val BAR_ROUNDING = 3

/** A grip's height, as a share of the bars' height. */
private const val GRIP_HEIGHT = 0.5f
