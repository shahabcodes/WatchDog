package com.shahaabapps.watchdog.feature.focus

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.FocusWindow
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.util.HOURS_PER_DAY
import com.shahaabapps.watchdog.util.HOURS_PER_HALF_DAY
import com.shahaabapps.watchdog.util.MINUTES_PER_HOUR
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs

/*
 * "Custom": the window's two ends as two cards side by side. A tap on one opens
 * its wheels under it (hour, minute, AM or PM), with ":00 :15 :30 :45" and
 * "Type it" below. The wheels only show and set the same two minutes of the day
 * the bars do; nothing is saved here.
 */

/** A wheel repeats its numbers this many times, so it can be turned either way without reaching an end. */
private const val WHEEL_TURNS = 400

/** The minutes offered in one tap under the wheels. */
private val QUICK_MINUTES = listOf(0, 15, 30, 45)

/** A wheel's shares of the width: an empty start, the three wheels, an empty end. */
private const val WHEEL_LEAD = 0.7f
private const val WHEEL_TAIL = 0.35f

private val WHEEL_HEIGHT = 176.dp
private val WHEEL_ROW = 44.dp
private val WHEEL_BAND = 50.dp

/** The wheels' ground, as the bars' track, in light and in dark. */
private val WHEEL_GROUND = Color(0xFFF1F5FC)
private val WHEEL_GROUND_DARK = Color(0xFF213558)

/** A number that is not the chosen one, in light and in dark. */
private val WHEEL_FAINT = Color(0xFF657A9E)
private val WHEEL_FAINT_DARK = Color(0xFF9FB4D8)

/** The yellow mark at the start of the chosen row. */
private val WHEEL_MARK = Color(0xFFFFB01F)

/** "From" in a chosen card. */
private val CARD_SMALL_ON = Color(0xFFE2ECFE)

/** The two ends of a window, each a card that opens its wheels; under them how long the window lasts. */
@Composable
internal fun EndsCard(look: WindowLook, window: FocusWindow, onChange: (FocusWindow) -> Unit, modifier: Modifier = Modifier) {
    // Which end's wheels are open: 0 the start, 1 the end, none at first.
    var open by rememberSaveable { mutableStateOf<Int?>(null) }
    var typing by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(26.dp)
    val minute = if (open == 1) window.endMinute else window.startMinute
    // An end moved onto or past the other pushes the other along, so the two are never the same time.
    val set: (Int) -> Unit = { next ->
        val (from, until) = pushedEnds(window.startMinute, window.endMinute, startMoved = open != 1, minute = next)
        onChange(window.copy(startMinute = from, endMinute = until))
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = if (open == null) 1.5.dp else 2.5.dp,
                color = if (open == null) AppTheme.colors.strongLine else AppTheme.colors.primary,
                shape = shape,
            )
            .padding(11.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            EndButton(str(look.ends.start), shortClock(window.startMinute), open == 0, Modifier.weight(1f)) {
                open = if (open == 0) null else 0
            }
            EndButton(str(look.ends.end), shortClock(window.endMinute), open == 1, Modifier.weight(1f)) {
                open = if (open == 1) null else 1
            }
        }
        if (open != null) {
            // Fresh wheels for each end, standing at its time from the start.
            key(open) { TimeWheel(minute, str(if (open == 1) look.ends.end else look.ends.start), set) }
            QuickMinutes(onMinute = { set(minute / MINUTES_PER_HOUR * MINUTES_PER_HOUR + it) }, onType = { typing = true })
        }
        Text(
            lengthWords(windowMinutes(window)),
            style = OkType.small.copy(fontSize = 14.5.sp, lineHeight = 19.sp),
            color = AppTheme.colors.secondaryLabel,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
    }
    if (typing) {
        TimePickerDialog(initialMinute = minute, onDismiss = { typing = false }, onConfirm = { set(it); typing = false })
    }
}

/** One end: its name over its time. Chosen, it is blue with white words. */
@Composable
private fun EndButton(name: String, time: String, on: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (on) AppTheme.colors.primary else AppTheme.colors.soft)
            .selectable(selected = on, role = Role.Tab, onClick = onClick)
            .heightIn(min = 60.dp)
            .padding(horizontal = 13.dp, vertical = 6.dp),
    ) {
        Text(
            name,
            style = OkType.small.copy(fontSize = 14.sp, lineHeight = 16.sp),
            color = if (on) CARD_SMALL_ON else AppTheme.colors.secondaryLabel,
            maxLines = 1,
        )
        Text(
            time,
            style = OkType.label.copy(fontSize = 19.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold),
            color = if (on) AppTheme.colors.onPrimary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** ":00 :15 :30 :45" for the open end's minutes, and "Type it" for the time picker. */
@Composable
internal fun QuickMinutes(onMinute: (Int) -> Unit, onType: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        QUICK_MINUTES.forEach { minute ->
            // Read as on a clock in every language: the mark keeps the colon in front right-to-left.
            val words = "$LTR_MARK:%02d".format(Locale.US, minute)
            QuickBox(words, Modifier.weight(1f).semantics { contentDescription = str(R.string.py_rules_x_minutes_past, minute) }) {
                onMinute(minute)
            }
        }
        QuickBox(str(R.string.py_rules_type_it), Modifier.weight(TYPE_IT_SHARE), onType)
    }
}

/** Left-to-right mark: what follows keeps its order in a right-to-left line. */
private const val LTR_MARK = "\u200E"

/** "Type it" is this much wider than a minute's box. */
private const val TYPE_IT_SHARE = 1.45f

@Composable
private fun QuickBox(words: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(13.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(shape)
            .border(1.5.dp, AppTheme.colors.strongLine, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 44.dp),
    ) {
        Text(
            words,
            style = OkType.label.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/**
 * Hour, minute and AM or PM as three wheels for [minute] of the day. The hour
 * wheel carries all 24 hours, so turning past 11 goes from morning to afternoon.
 * Read left to right in every language, as a clock is.
 */
@Composable
internal fun TimeWheel(minute: Int, name: String, onChange: (Int) -> Unit) {
    val hour = minute / MINUTES_PER_HOUR % HOURS_PER_DAY
    val past = minute % MINUTES_PER_HOUR
    val shape = RoundedCornerShape(18.dp)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(WHEEL_HEIGHT)
                .clip(shape)
                .background(if (AppTheme.colors.dark) WHEEL_GROUND_DARK else WHEEL_GROUND)
                .semantics { contentDescription = name },
        ) {
            WheelBand(Modifier.align(Alignment.Center))
            Row(Modifier.fillMaxSize()) {
                Spacer(Modifier.weight(WHEEL_LEAD))
                WheelColumn(
                    spec = WheelSpec(HOURS_PER_DAY, wraps = true, name = str(R.string.py_rules_hour)) { hourFace(it) },
                    value = hour,
                    onValue = { onChange(it * MINUTES_PER_HOUR + past) },
                    modifier = Modifier.weight(1f),
                )
                WheelColumn(
                    spec = WheelSpec(MINUTES_PER_HOUR, wraps = true, name = str(R.string.py_rules_minute)) { "%02d".format(Locale.US, it) },
                    value = past,
                    onValue = { onChange(hour * MINUTES_PER_HOUR + it) },
                    modifier = Modifier.weight(1f),
                )
                val halves = listOf(str(R.string.time_am), str(R.string.time_pm))
                WheelColumn(
                    spec = WheelSpec(halves.size, wraps = false, name = str(R.string.py_rules_am_or_pm)) { halves[it] },
                    value = if (hour < HOURS_PER_HALF_DAY) 0 else 1,
                    onValue = { half -> onChange((hour % HOURS_PER_HALF_DAY + half * HOURS_PER_HALF_DAY) * MINUTES_PER_HOUR + past) },
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.weight(WHEEL_TAIL))
            }
        }
    }
}

/** An hour of the day on a twelve-hour clock: 0 and 12 are written 12, 13 is written 1. */
private fun hourFace(hour: Int): String = "${if (hour % HOURS_PER_HALF_DAY == 0) HOURS_PER_HALF_DAY else hour % HOURS_PER_HALF_DAY}"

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

/** What one wheel holds: how many values, whether it goes round, its name for TalkBack and how a value is written. */
private class WheelSpec(val count: Int, val wraps: Boolean, val name: String, val face: (Int) -> String)

/** The row of [state] nearest the middle of the wheel, or null before it is laid out. */
private fun middleRow(state: LazyListState): Int? {
    val info = state.layoutInfo
    val middle = (info.viewportStartOffset + info.viewportEndOffset) / 2
    return info.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2 - middle) }?.index
}

/**
 * One wheel: it turns under the finger and stops on a row. The row it stops on
 * is told once, when the wheel is still. A tap on another row turns to it.
 */
@Composable
private fun WheelColumn(spec: WheelSpec, value: Int, onValue: (Int) -> Unit, modifier: Modifier = Modifier) {
    val rows = if (spec.wraps) spec.count * WHEEL_TURNS else spec.count
    val start = if (spec.wraps) spec.count * (WHEEL_TURNS / 2) + value else value
    val state = rememberLazyListState(initialFirstVisibleItemIndex = start)
    val scope = rememberCoroutineScope()
    val shown by rememberUpdatedState(value)
    val tell by rememberUpdatedState(onValue)
    // True from the moment a finger turns the wheel until the wheel is turned for it (below).
    var byHand by remember { mutableStateOf(false) }
    LaunchedEffect(state) {
        state.interactionSource.interactions.collect { if (it is DragInteraction.Start) byHand = true }
    }
    // Stopped after a finger turned it: the row in the middle is the wheel's value.
    LaunchedEffect(state) {
        snapshotFlow { state.isScrollInProgress }.filter { !it }.collect { _ ->
            val at = middleRow(state)?.let { it % spec.count }
            if (byHand && at != null && at != shown) tell(at)
        }
    }
    // Changed from outside (":15", "Type it", the other wheel): turn to it the short way.
    LaunchedEffect(value) {
        val row = middleRow(state) ?: return@LaunchedEffect
        if (row % spec.count == value || (byHand && state.isScrollInProgress)) return@LaunchedEffect
        byHand = false
        var turn = value - row % spec.count
        if (spec.wraps && turn > spec.count / 2) turn -= spec.count
        if (spec.wraps && turn < -spec.count / 2) turn += spec.count
        state.animateScrollToItem((row + turn).coerceIn(0, rows - 1))
    }
    val faint = if (AppTheme.colors.dark) WHEEL_FAINT_DARK else WHEEL_FAINT
    LazyColumn(
        state = state,
        flingBehavior = rememberSnapFlingBehavior(state),
        contentPadding = PaddingValues(vertical = (WHEEL_HEIGHT - WHEEL_ROW) / 2),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.fillMaxHeight().semantics {
            contentDescription = spec.name
            stateDescription = spec.face(value)
        },
    ) {
        items(rows) { row ->
            val chosen = row % spec.count == value
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(WHEEL_ROW)
                    .clickable(role = Role.Button) {
                        byHand = true
                        scope.launch { state.animateScrollToItem(row) }
                    },
            ) {
                Text(
                    spec.face(row % spec.count),
                    style = OkType.label.copy(fontSize = 29.sp, lineHeight = 31.sp, fontWeight = FontWeight.Bold),
                    color = if (chosen) MaterialTheme.colorScheme.onSurface else faint,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}
