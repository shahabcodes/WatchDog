package com.shahaabapps.watchdog.feature.usage

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.core.ui.components.OkChip
import com.shahaabapps.core.ui.components.OkSoftButton
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.AppText
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.focus.DEMO_PAGE_APP
import com.shahaabapps.watchdog.feature.focus.DemoOnFirstVisit
import com.shahaabapps.watchdog.feature.focus.HoursModeSwitch
import com.shahaabapps.watchdog.feature.focus.QuickMinutes
import com.shahaabapps.watchdog.feature.focus.ShowHowPill
import com.shahaabapps.watchdog.feature.focus.TimeWheel
import com.shahaabapps.watchdog.feature.home.clock
import com.shahaabapps.watchdog.util.MINUTES_PER_DAY
import com.shahaabapps.watchdog.util.MINUTES_PER_HOUR
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.BitSet

/** A slide in progress: the day it started from, the days it changes, and the week it shows. */
private class Slide(val before: BitSet, val days: List<Int>, val week: List<BitSet>)

/** "From" in an open end's button. */
private val END_SMALL_ON = Color(0xFFE2ECFE)

/** The time being picked under "Custom": which of the list, and whether its start. */
private class Picking(val index: Int, val start: Boolean)

/**
 * An app's "Hours" (prototype `hours9`): "Half hours" shows the day as bars to
 * slide over, with ready-made times above them; "Custom" lists each time with
 * its exact minutes and days. Days with different hours get a chip each. Every
 * change is handed to [onChange] as open hours at once, the way the rest of the
 * page saves; hours that would close the whole week are refused, because that
 * is "Closed" on the card above, not hours.
 *
 * [spans] with [blocks] are what is stored; [rest] is the child's bedtime and
 * school time for the ready-made times, null until read.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HoursBox(
    spans: List<HourSpan>,
    blocks: Boolean,
    rest: FocusSettings?,
    onChange: (List<HourSpan>) -> Unit,
    /** Says why a change was not taken. */
    onSay: (String) -> Unit,
    onHelp: () -> Unit,
) {
    val today = remember { LocalDate.now().dayOfWeek.value }
    var custom by rememberSaveable { mutableStateOf(false) }
    // The day whose group of days is shown; today until another chip is picked.
    var pickedDay by rememberSaveable { mutableIntStateOf(today) }
    var slide by remember { mutableStateOf<Slide?>(null) }
    val stored = remember(spans, blocks) { weekOf(spans, blocks) }
    val week = slide?.week ?: stored
    val groups = groupsOf(week)
    val current = groupOf(groups, pickedDay)
    val keep: (List<BitSet>) -> Unit = { next ->
        val packed = packWeek(next)
        if (packed == null) {
            onSay(str(R.string.ph_leave_some_time_open))
        } else {
            onChange(packed)
        }
    }
    // "Show me how": a finger drawn sliding over the bars. It plays by itself the first time an app's hours are
    // seen, and any touch on the box ends it; once touched, it no longer comes by itself on this visit.
    var demo by remember { mutableStateOf(false) }
    var touched by remember { mutableStateOf(false) }
    // With animations removed in the phone's settings the finger is not played: the help sheet explains it.
    val still = rememberReducedMotion()
    LaunchedEffect(custom) { if (custom) demo = false }
    DemoOnFirstVisit(DEMO_PAGE_APP, ready = !custom && !touched) { demo = true }
    val endOnTouch = Modifier.pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                if (awaitPointerEvent(PointerEventPass.Initial).type == PointerEventType.Press) {
                    demo = false
                    touched = true
                }
            }
        }
    }

    Box(endOnTouch) {
        FoldedPart {
            HoursModeSwitch(custom = custom, onChange = { custom = it })
            if (!custom && groups.size > 1) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    groups.forEach { group ->
                        OkChip(daysWords(group.days), selected = group === current, onClick = { pickedDay = anchorDay(group.days, today) })
                    }
                }
            }
            if (custom && groups.size > 1) {
                HoursByGroup(groups)
            } else {
                HoursHeadline(hoursSay(current.bits), hoursSub(current.bits, current.days))
            }
            if (custom) {
                CustomHours(
                    shown = shownSpans(spans, blocks),
                    bits = current.bits,
                    onChange = onChange,
                    onRefuse = onSay,
                )
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    hoursPresets(rest).forEach { preset ->
                        OkChip(
                            preset.name,
                            selected = preset.bits == current.bits,
                            onClick = {
                                pickedDay = anchorDay(current.days, today)
                                keep(withPreset(stored, current.days, preset))
                            },
                        )
                    }
                }
                HoursBars(
                    bits = current.bits,
                    events = SlideEvents(
                        slide = { first, reached ->
                            // The first half hour reached fixes what the slide started from.
                            val before = slide?.before ?: current.bits
                            val days = slide?.days ?: current.days
                            val (after, opens) = slid(before, first, reached)
                            pickedDay = anchorDay(days, today)
                            slide = Slide(before, days, stored.mapIndexed { index, old -> if (index + 1 in days) after else old })
                            Pair(slideSay(after, reached, opens), opens)
                        },
                        done = {
                            val shown = slide
                            slide = null
                            if (shown != null && shown.week != stored) keep(shown.week)
                        },
                        cancel = { slide = null },
                    ),
                    demo = demo && !still,
                    onDemoEnd = { demo = false },
                )
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth().heightIn(min = 41.dp)) {
                    Text(
                        str(R.string.ph_slide_to_open),
                        style = OkType.small.copy(fontSize = 14.5.sp, lineHeight = 20.sp),
                        color = AppTheme.colors.secondaryLabel,
                        textAlign = TextAlign.Center,
                    )
                }
                ShowHowPill(if (still) onHelp else ({ demo = true }), Modifier.align(Alignment.CenterHorizontally))
            }
        }
    }
}

/** "Open 4 PM to 8 PM" over "4 h open, every day". The room is kept, so the bars do not jump as the words change. */
@Composable
private fun HoursHeadline(say: String, sub: String) {
    Column(verticalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth().heightIn(min = 68.dp)) {
        val long = say.length > LONG_SAY
        Text(
            say,
            style = OkType.childName.copy(fontSize = if (long) 17.sp else 21.sp, lineHeight = if (long) 20.5.sp else 25.sp),
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            sub,
            style = OkType.small.copy(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal),
            color = AppTheme.colors.secondaryLabel,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

/** Under "Custom" with days that differ: each group of days and, beside it, its hours; up to three. */
@Composable
private fun HoursByGroup(groups: List<DayGroup>) {
    Column(
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        modifier = Modifier.fillMaxWidth().heightIn(min = 68.dp),
    ) {
        groups.take(GROUPS_SHOWN).forEach { group ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    daysWords(group.days),
                    style = OkType.small.copy(fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.Normal),
                    color = AppTheme.colors.secondaryLabel,
                    modifier = Modifier.alignByBaseline().widthIn(min = 84.dp, max = 150.dp),
                )
                Text(
                    hoursSay(group.bits),
                    style = OkType.label.copy(fontSize = 17.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.alignByBaseline().weight(1f),
                )
            }
        }
    }
}

/** The design lists the first three groups of days. */
private const val GROUPS_SHOWN = 3

/** "Custom": each time with its From and To, its days and a way to remove it; then "Add a time". */
@Composable
private fun CustomHours(
    shown: List<HourSpan>,
    /** The hours of the days shown, to find room for a new time. */
    bits: BitSet,
    onChange: (List<HourSpan>) -> Unit,
    onRefuse: (String) -> Unit,
) {
    // The end whose wheels are open under its card, and whether its time is being typed.
    var picking by remember { mutableStateOf<Picking?>(null) }
    var typing by remember { mutableStateOf(false) }
    val replace: (Int, HourSpan) -> Unit = { index, span -> onChange(shown.mapIndexed { i, old -> if (i == index) span else old }) }
    if (shown.isEmpty()) {
        Text(
            str(R.string.ph_no_set_hours_yet),
            style = OkType.small.copy(fontSize = 14.5.sp, lineHeight = 20.sp),
            color = AppTheme.colors.secondaryLabel,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        )
    }
    shown.forEachIndexed { index, span ->
        SpanCard(
            span = span,
            open = picking?.takeIf { it.index == index }?.start,
            onPick = { start -> picking = if (picking?.index == index && picking?.start == start) null else Picking(index, start) },
            onMinute = { minute -> picking?.let { replace(index, withEnd(span, it.start, minute)) } },
            onType = { typing = true },
            onDay = { day -> withDay(span, day)?.let { replace(index, it) } ?: onRefuse(str(R.string.ph_keep_at_least_one_day)) },
            onRemove = {
                picking = null
                onChange(shown.filterIndexed { i, _ -> i != index })
            },
        )
    }
    if (shown.size < MAX_SPANS) {
        OkSoftButton(
            text = str(if (shown.isEmpty()) R.string.ph_add_a_time else R.string.ph_add_another_time),
            onClick = { onChange(shown + newSpan(shown, bits)) },
            icon = OkIcons.Plus,
        )
    }
    picking?.takeIf { typing }?.let { pick ->
        val span = shown.getOrNull(pick.index) ?: return@let
        // A stored end of midnight is minute 1440; the clock face shows it as 12:00 AM.
        val initial = (if (pick.start) span.from else span.to) % MINUTES_PER_DAY
        TimePickerSheet(initialMinutes = initial, onDismiss = { typing = false }) { minute ->
            replace(pick.index, withEnd(span, pick.start, minute))
            typing = false
        }
    }
}

/**
 * One time: From and To, a cross to remove it, its days, and what it comes to. A tap on From or To
 * opens its wheels under the two ([open]: true the start, false the end, null neither), with the
 * quarter hours and "Type it"; a wheel tells [onMinute] when it stops.
 */
@Composable
private fun SpanCard(
    span: HourSpan,
    open: Boolean?,
    onPick: (start: Boolean) -> Unit,
    onMinute: (Int) -> Unit,
    onType: () -> Unit,
    onDay: (Int) -> Unit,
    onRemove: () -> Unit,
) {
    // The time under the middle of a wheel while a finger turns it.
    var turning by remember(open) { mutableStateOf<Int?>(null) }
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = AppTheme.colors.card,
        border = if (open == null) BorderStroke(1.5.dp, AppTheme.colors.separator) else BorderStroke(2.5.dp, AppTheme.colors.primary),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(11.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                val from = turning?.takeIf { open == true } ?: span.from
                val to = turning?.takeIf { open == false } ?: span.to
                EndButton(str(R.string.p_from), clock(from), open == true, Modifier.weight(1f)) { onPick(true) }
                EndButton(str(R.string.ph_to), clock(to), open == false, Modifier.weight(1f)) { onPick(false) }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(role = Role.Button, onClickLabel = str(R.string.ph_remove_this_time), onClick = onRemove)
                        .semantics { contentDescription = str(R.string.ph_remove_this_time) },
                ) {
                    Icon(OkIcons.Close, contentDescription = null, tint = AppTheme.colors.secondaryLabel, modifier = Modifier.size(22.dp))
                }
            }
            if (open != null) {
                // A stored end of midnight is minute 1440; the wheels show it as 12:00 AM.
                val minute = (if (open) span.from else span.to) % MINUTES_PER_DAY
                // Fresh wheels for each end, standing at its time from the start.
                key(open) {
                    TimeWheel(
                        minute = minute,
                        name = str(if (open) R.string.p_from else R.string.ph_to),
                        // Kept only once, where the wheel lands; on the way the card just shows the time.
                        onChange = {
                            turning = null
                            onMinute(it)
                        },
                        onTurn = { turning = it },
                    )
                }
                QuickMinutes(onMinute = { onMinute(minute / MINUTES_PER_HOUR * MINUTES_PER_HOUR + it) }, onType = onType)
            }
            DayToggles(span.days, onDay)
            Text(
                spanLine(span),
                style = OkType.small.copy(fontSize = 14.5.sp, lineHeight = 19.sp, fontWeight = FontWeight.Normal),
                color = AppTheme.colors.secondaryLabel,
                modifier = Modifier.padding(horizontal = 2.dp),
            )
        }
    }
}

/** "From" over "4 PM": one end of a time, tapped to open its wheels. Open, it is blue with white words. */
@Composable
private fun EndButton(name: String, time: String, on: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .height(60.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (on) AppTheme.colors.primary else AppTheme.colors.soft)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 13.dp)
            .clearAndSetSemantics { contentDescription = str(R.string.p_x_x_change, name, time) },
    ) {
        Text(
            name,
            style = OkType.small.copy(fontSize = 14.sp, lineHeight = 16.sp),
            color = if (on) END_SMALL_ON else AppTheme.colors.secondaryLabel,
            maxLines = 1,
        )
        Text(
            time,
            style = OkType.childName.copy(fontSize = 19.sp, lineHeight = 23.sp),
            color = if (on) AppTheme.colors.onPrimary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** The seven days of one time, read from Sunday; each a checkbox for TalkBack, named in full. */
@Composable
private fun DayToggles(days: Set<Int>, onToggle: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        for (day in WEEK_FROM_SUNDAY) {
            val on = day in days
            val of = DayOfWeek.of(day)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 50.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(if (on) AppTheme.colors.accentFill else Color.Transparent)
                    .toggleable(value = on, role = Role.Checkbox) { onToggle(day) }
                    .semantics { contentDescription = of.getDisplayName(TextStyle.FULL, AppText.locale()) },
            ) {
                Text(
                    of.getDisplayName(TextStyle.NARROW, AppText.locale()),
                    style = OkType.label,
                    color = if (on) AppTheme.colors.onAccent else AppTheme.colors.secondaryLabel,
                )
            }
        }
    }
}
