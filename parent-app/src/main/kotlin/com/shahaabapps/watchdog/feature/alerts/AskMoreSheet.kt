package com.shahaabapps.watchdog.feature.alerts

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.core.ui.components.AppIcon
import com.shahaabapps.core.ui.components.ChildFace
import com.shahaabapps.core.ui.components.CupertinoSegmentedControl
import com.shahaabapps.core.ui.components.CupertinoSwitch
import com.shahaabapps.core.ui.components.OkButton
import com.shahaabapps.core.ui.components.OkChip
import com.shahaabapps.core.ui.components.OkPlainSheet
import com.shahaabapps.core.ui.components.OkSoftButton
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.theme.tracked
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.overview.Hue
import com.shahaabapps.watchdog.messaging.AskText
import com.shahaabapps.watchdog.util.MINUTES_PER_HOUR
import com.shahaabapps.watchdog.util.MINUTE_MS
import java.util.Calendar
import kotlin.math.roundToInt

/** One ask as its sheet shows it: the ask, who asks, their face and the app's icon. */
internal class AskShown(val request: TimeRequest, val name: String, val childKey: String, val icon: String?)

/** The ways of saying yes, as the three parts of the sheet's switch. */
private enum class How { MINUTES, UNTIL, ALWAYS }

/**
 * The other ways to say yes to an ask, in a sheet over its page (prototype "approve"): who asks
 * and for what, then "Minutes" (a bar to slide, and four usual lengths), "Until" (four clock
 * times) and, for an app that is closed or new, "Always", with or without screenshots. Nothing
 * is given until the button is pressed. [minutes] is the length the page shows too, and
 * [onAnswered] hears every answer.
 */
@Composable
internal fun MoreAnswersSheet(
    ask: AskShown,
    minutes: Int,
    onMinutes: (Int) -> Unit,
    viewModel: AlertsViewModel,
    onAnswered: () -> Unit,
    onDismiss: () -> Unit,
) {
    val request = ask.request
    // Only an ask to open a closed (or new) app can be allowed for good, or with screenshots.
    val lasting = canApproveForGood(request.kind, request.appPackage)
    val ways = remember(lasting) { if (lasting) How.entries.toList() else listOf(How.MINUTES, How.UNTIL) }
    var how by rememberSaveable { mutableStateOf(How.MINUTES) }
    val nowMinute = remember { minuteOfDayNow() }
    val times = remember(nowMinute) { untilChoices(nowMinute) }
    var until by rememberSaveable { mutableIntStateOf(MIDNIGHT) }
    var watched by rememberSaveable { mutableStateOf(false) }
    fun done() {
        onAnswered()
        onDismiss()
    }
    OkPlainSheet(onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            AskHeader(ask)
            CupertinoSegmentedControl(
                options = ways.map { it.label() },
                selectedIndex = ways.indexOf(how).coerceAtLeast(0),
                onSelect = { how = ways[it] },
                modifier = Modifier.fillMaxWidth(),
            )
            when (how) {
                How.MINUTES -> MinutesPart(minutes, onMinutes)
                How.UNTIL -> EvenChips(times.map { it to untilLabel(it) }, until) { until = it }
                How.ALWAYS -> {
                    Text(
                        str(if (watched) R.string.p_opened_and_you_get_screenshots else R.string.p_opened_for_good_no_screenshots_any),
                        style = OkType.body,
                        color = AppTheme.colors.secondaryLabel,
                    )
                    ScreenshotsRow(watched) { watched = it }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OkSoftButton(
                    str(R.string.p_not_now),
                    onClick = { viewModel.answerHere(request, ask.name, allow = false); done() },
                    modifier = Modifier.weight(1f),
                )
                OkButton(
                    yesLabel(how, minutes, until, watched),
                    onClick = {
                        when (how) {
                            How.MINUTES -> viewModel.answerHere(request, ask.name, allow = true, give = minutes)
                            How.UNTIL -> viewModel.answerHere(request, ask.name, allow = true, give = minutesUntil(until))
                            How.ALWAYS ->
                                if (watched) viewModel.approveSupervised(request, DEFAULT_WATCH_EVERY_SECONDS)
                                else viewModel.approveAlways(request)
                        }
                        done()
                    },
                    modifier = Modifier.weight(YES_WIDER),
                    big = false,
                )
            }
        }
    }
}

private fun How.label(): String = when (this) {
    How.MINUTES -> str(R.string.qk_minutes)
    How.UNTIL -> str(R.string.p_until)
    How.ALWAYS -> str(R.string.p_always)
}

/** What the blue button says it will do. */
private fun yesLabel(how: How, minutes: Int, until: Int, watched: Boolean): String = when (how) {
    How.MINUTES -> str(R.string.pv_give_x, giveLength(minutes))
    How.UNTIL ->
        if (until >= MIDNIGHT) str(R.string.qk_give_until_midnight) else str(R.string.qk_give_until_x, shortClockLabel(until))
    How.ALWAYS -> str(if (watched) R.string.p_allow_with_screenshots else R.string.p_always_allow)
}

/** The face, the ask in a sentence with the child's name in bold, and the app's tile. */
@Composable
private fun AskHeader(ask: AskShown) {
    val who = ask.name.ifBlank { str(R.string.p_your_child) }
    val request = ask.request
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        ChildFace(who, ask.childKey, size = 60.dp)
        Text(
            nameInBold(askLine(who, request.kind, request.appLabel, request.minutes), who),
            style = OkType.body.copy(fontSize = 17.sp, lineHeight = 22.sp),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        if (AskText.isAboutApp(request.kind, request.appLabel)) AppIcon(ask.icon, request.appLabel, size = 46.dp)
    }
}

/** [line] with the first [name] in it in bold. */
private fun nameInBold(line: String, name: String): AnnotatedString {
    val at = line.indexOf(name)
    if (name.isBlank() || at < 0) return AnnotatedString(line)
    return buildAnnotatedString {
        append(line.substring(0, at))
        withStyle(SpanStyle(fontWeight = OkWeight.Title)) { append(name) }
        append(line.substring(at + name.length))
    }
}

/** "15 min, slide to change", the bar, and the four usual lengths under it. */
@Composable
private fun MinutesPart(minutes: Int, onMinutes: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                giveLength(minutes),
                style = OkType.bigNumber.copy(fontSize = 30.sp, lineHeight = 35.sp).tracked(NUMBER_TRACKING),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                str(R.string.qk_slide_to_change),
                style = OkType.small.copy(fontSize = 15.5.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
                color = AppTheme.colors.secondaryLabel,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
        MinutesBar(minutes, onMinutes)
    }
    EvenChips(SHEET_CHIPS.map { it to chipLabel(it) }, minutes, onMinutes)
}

/** "15", "30" for less than an hour, then "1 h", "2 h". */
private fun chipLabel(minutes: Int): String =
    if (minutes < MINUTES_PER_HOUR) minutes.toString() else str(R.string.px_x_h, minutes / MINUTES_PER_HOUR)

/** A row of chips of one width; the chosen one is dark. */
@Composable
private fun EvenChips(choices: List<Pair<Int, String>>, chosen: Int, onPick: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        choices.forEach { (value, label) ->
            OkChip(label, selected = value == chosen, onClick = { onPick(value) }, modifier = Modifier.weight(1f))
        }
    }
}

/**
 * The bar that sets the minutes: 5 to 120 in steps of 5. A tap sets them there, a sideways drag
 * moves them (up and down still moves the sheet), and each new step is felt.
 */
@Composable
private fun MinutesBar(minutes: Int, onMinutes: (Int) -> Unit) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val dark = AppTheme.colors.dark
    val haptic = LocalHapticFeedback.current
    val now by rememberUpdatedState(minutes)
    val set by rememberUpdatedState(onMinutes)
    fun moveTo(x: Float, width: Int) {
        val to = minutesAt(x, width, rtl)
        if (to == now) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        set(to)
    }
    val said = str(R.string.qk_minutes_to_give)
    val length = giveLength(minutes)
    Box(
        Modifier
            .fillMaxWidth()
            .height(62.dp)
            .clip(RoundedCornerShape(BAR_CORNER))
            .background(if (dark) AppTheme.colors.soft else BAR_TRACK)
            .pointerInput(rtl) { detectTapGestures { moveTo(it.x, size.width) } }
            .pointerInput(rtl) {
                detectHorizontalDragGestures(onDragStart = { moveTo(it.x, size.width) }) { change, _ ->
                    change.consume()
                    moveTo(change.position.x, size.width)
                }
            }
            .drawBehind {
                drawBarMarks(if (dark) BAR_MARK_DARK else BAR_MARK)
                drawBarFill(minutes / BAR_MOST.toFloat(), rtl, if (dark) BAR_FILL_DARK else BAR_FILL)
            }
            .semantics {
                contentDescription = said
                stateDescription = length
                progressBarRangeInfo = ProgressBarRangeInfo(minutes.toFloat(), BAR_STEP.toFloat()..BAR_MOST.toFloat())
                setProgress { to ->
                    set((to / BAR_STEP).roundToInt().times(BAR_STEP).coerceIn(BAR_STEP, BAR_MOST))
                    true
                }
            },
    )
}

/** The minutes under a touch at [x] on a bar [width] wide. */
private fun minutesAt(x: Float, width: Int, rtl: Boolean): Int {
    if (width <= 0) return BAR_STEP
    val part = (if (rtl) width - x else x) / width
    return ((part * BAR_MOST / BAR_STEP).roundToInt() * BAR_STEP).coerceIn(BAR_STEP, BAR_MOST)
}

/** Eight parts, each closed by a faint line. */
private fun DrawScope.drawBarMarks(color: Color) {
    val line = BAR_MARK_WIDTH.toPx()
    for (i in 1 until BAR_PARTS) {
        val x = size.width * i / BAR_PARTS - line
        drawRect(color, topLeft = Offset(x, 0f), size = Size(line, size.height))
    }
}

/** The blue fill from the start edge, never narrower than its white grip needs, and the grip at its end. */
private fun DrawScope.drawBarFill(part: Float, rtl: Boolean, colours: List<Color>) {
    val wide = maxOf(BAR_LEAST_FILL.toPx(), part.coerceIn(0f, 1f) * size.width)
    val left = if (rtl) size.width - wide else 0f
    val corner = CornerRadius(BAR_CORNER.toPx())
    drawRoundRect(
        brush = Brush.horizontalGradient(if (rtl) colours.reversed() else colours, startX = left, endX = left + wide),
        topLeft = Offset(left, 0f),
        size = Size(wide, size.height),
        cornerRadius = corner,
    )
    val grip = Size(BAR_GRIP_WIDTH.toPx(), BAR_GRIP_HEIGHT.toPx())
    val inset = BAR_GRIP_INSET.toPx()
    val gripLeft = if (rtl) left + inset else left + wide - inset - grip.width
    drawRoundRect(
        color = Color.White,
        topLeft = Offset(gripLeft, (size.height - grip.height) / 2),
        size = grip,
        cornerRadius = CornerRadius(grip.width / 2),
    )
}

/** "With screenshots": an eye, what it means, and the switch. */
@Composable
private fun ScreenshotsRow(on: Boolean, onChange: (Boolean) -> Unit) {
    val ink = if (on) Hue.GREEN.ink(AppTheme.colors.dark) else AppTheme.colors.secondaryLabel
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .padding(start = 7.dp)
                .size(44.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(Hue.GREEN.fill(AppTheme.colors.dark)),
        ) {
            Icon(OkIcons.Eye, contentDescription = null, tint = ink, modifier = Modifier.size(24.dp))
        }
        Column(Modifier.weight(1f).padding(start = 21.dp, end = 14.dp)) {
            Text(
                str(R.string.p_with_screenshots),
                style = OkType.label.copy(fontSize = 16.5.sp, lineHeight = 21.sp),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                str(R.string.qk_one_every_minute_while_its_open),
                style = OkType.small.copy(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal),
                color = AppTheme.colors.secondaryLabel,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        CupertinoSwitch(checked = on, onCheckedChange = onChange)
    }
}

/** The minute of the day it is now. */
private fun minuteOfDayNow(): Int {
    val c = Calendar.getInstance()
    return c.get(Calendar.HOUR_OF_DAY) * MINUTES_PER_HOUR + c.get(Calendar.MINUTE)
}

/**
 * The clock times "Until" offers, as minutes of today: the next half hour, the one an hour on,
 * the one two hours on, and midnight. Late in the evening the ones past midnight fall away.
 */
internal fun untilChoices(nowMinute: Int): List<Int> {
    val next = nowMinute + HALF_HOUR - nowMinute % HALF_HOUR
    val later = listOf(next, next + HALF_HOUR, next + HALF_HOUR + MINUTES_PER_HOUR).filter { it < MIDNIGHT }
    return later + MIDNIGHT
}

/** "6:30 PM", "7 PM", "Midnight". */
private fun untilLabel(minuteOfDay: Int): String =
    if (minuteOfDay >= MIDNIGHT) str(R.string.qk_midnight) else shortClockLabel(minuteOfDay)

/** Whole minutes from now to [minuteOfDay] today (or to midnight), at least one. */
private fun minutesUntil(minuteOfDay: Int): Int {
    val c = Calendar.getInstance()
    val now = c.timeInMillis
    c.set(Calendar.HOUR_OF_DAY, 0)
    c.set(Calendar.MINUTE, 0)
    c.set(Calendar.SECOND, 0)
    c.set(Calendar.MILLISECOND, 0)
    c.add(Calendar.MINUTE, minuteOfDay)
    return ((c.timeInMillis - now + MINUTE_MS / 2) / MINUTE_MS).toInt().coerceAtLeast(1)
}

private const val HALF_HOUR = 30
private const val NUMBER_TRACKING = -0.04f
private const val MIDNIGHT = 24 * MINUTES_PER_HOUR

/** The yes is this much wider than Not now (prototype: 1fr 1.55fr). */
private const val YES_WIDER = 1.55f
private val SHEET_CHIPS = listOf(15, 30, 60, 120)

private const val BAR_STEP = 5
private const val BAR_MOST = 120
private const val BAR_PARTS = 8
private val BAR_CORNER = 22.dp
private val BAR_LEAST_FILL = 30.dp
private val BAR_GRIP_WIDTH = 7.dp
private val BAR_GRIP_HEIGHT = 30.dp
private val BAR_GRIP_INSET = 10.dp
private val BAR_MARK_WIDTH = 2.dp
private val BAR_TRACK = Color(0xFFE3EAF5)
private val BAR_MARK = Color(0x1A14213D)
private val BAR_MARK_DARK = Color(0x1AFFFFFF)
private val BAR_FILL = listOf(Color(0xFF8FC0FF), Color(0xFF4F95FF))
private val BAR_FILL_DARK = listOf(Color(0xFF2B57AE), Color(0xFF3F7DF4))
