package com.shahaabapps.shield.feature.rules

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.AppDialog
import com.shahaabapps.core.ui.components.OkChip
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.AppText
import com.shahaabapps.core.ui.text.LockWords
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.shield.HOURS_PER_DAY
import com.shahaabapps.shield.MINUTES_PER_DAY
import com.shahaabapps.shield.MINUTES_PER_HOUR
import com.shahaabapps.shield.R
import com.shahaabapps.shield.feature.kid.KidLabel
import com.shahaabapps.shield.feature.kid.kidColors
import java.time.DayOfWeek
import java.time.format.TextStyle

// The controls on the pages of "Make my own rule": times, days and chips.

/** One press of − or + moves a time by this much. Any minute can still be picked by tapping the time. */
private const val STEP_MINUTES = 15

/** With letters larger than this, From and Until stand under each other instead of side by side. */
private const val SIDE_BY_SIDE_FONT = 1.2f

/** [minute] moved by [by], round midnight. */
internal fun steppedMinute(minute: Int, by: Int): Int = (minute + by).mod(MINUTES_PER_DAY)

/** The two ends of a time, each with − and +. A tap on a time opens the clock to pick any minute. */
@Composable
internal fun FromUntil(start: Int, end: Int, onStart: (Int) -> Unit, onEnd: (Int) -> Unit) {
    var picking by remember { mutableStateOf<Boolean?>(null) } // true = start, false = end
    val from: @Composable (Modifier) -> Unit = { m ->
        TimeStepper(str(R.string.kx_from), start, onStart, onPick = { picking = true }, modifier = m)
    }
    val until: @Composable (Modifier) -> Unit = { m ->
        TimeStepper(str(R.string.kx_until), end, onEnd, onPick = { picking = false }, modifier = m)
    }
    if (LocalDensity.current.fontScale > SIDE_BY_SIDE_FONT) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            from(Modifier.fillMaxWidth())
            until(Modifier.fillMaxWidth())
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            from(Modifier.weight(1f))
            until(Modifier.weight(1f))
        }
    }
    picking?.let { isStart ->
        TimeDialog(initialMinute = if (isStart) start else end, onDismiss = { picking = null }) { m ->
            if (isStart) onStart(m) else onEnd(m)
            picking = null
        }
    }
}

@Composable
private fun TimeStepper(label: String, minute: Int, onChange: (Int) -> Unit, onPick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(Shapes.secondButton)
            .background(kidColors.card)
            .padding(start = 4.dp, end = 4.dp, top = 12.dp, bottom = 8.dp),
    ) {
        Text(label, color = kidColors.muted, fontSize = 14.sp, lineHeight = 18.sp)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
            StepButton(OkIcons.Minus, str(R.string.kt_x_earlier, label)) { onChange(steppedMinute(minute, -STEP_MINUTES)) }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clickable(onClickLabel = str(R.string.kx_pick_a_time), role = Role.Button, onClick = onPick),
            ) {
                Text(
                    LockWords.clock(minute),
                    color = kidColors.ink,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    // The longest time is a touch wider than its place: it leans into the buttons' own margins.
                    modifier = Modifier.wrapContentWidth(Alignment.CenterHorizontally, unbounded = true),
                )
            }
            StepButton(OkIcons.Plus, str(R.string.kt_x_later, label)) { onChange(steppedMinute(minute, STEP_MINUTES)) }
        }
    }
}

@Composable
private fun StepButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(width = 44.dp, height = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Icon(icon, contentDescription = description, tint = kidColors.ink, modifier = Modifier.size(20.dp))
    }
}

/** Sunday first, as the design lays the week out; the days themselves are ISO numbers. */
private val WEEK = listOf(
    DayOfWeek.SUNDAY, DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
    DayOfWeek.THURSDAY, DayOfWeek.FRIDAY, DayOfWeek.SATURDAY,
)

/** "Days": a square for each day of the week, blue when the rule is on that day. */
@Composable
internal fun DaysChoice(days: Set<Int>, onChange: (Set<Int>) -> Unit) {
    Column {
        KidLabel(str(R.string.kx_days))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            WEEK.forEach { day ->
                val on = day.value in days
                val name = day.getDisplayName(TextStyle.FULL, AppText.locale())
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(if (on) AppTheme.colors.primary else kidColors.card)
                        .toggleable(value = on, role = Role.Checkbox) { onChange(if (on) days - day.value else days + day.value) }
                        .semantics { contentDescription = name },
                ) {
                    Text(
                        day.getDisplayName(TextStyle.NARROW, AppText.locale()),
                        color = if (on) AppTheme.colors.onPrimary else kidColors.muted,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** Names to choose from, in a row that scrolls sideways when they don't fit. */
@Composable
internal fun <T> ChipRow(options: List<Pair<T, String>>, chosen: T, onChoose: (T) -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.horizontalScroll(rememberScrollState()).selectableGroup(),
    ) {
        options.forEach { (value, label) -> OkChip(label, selected = value == chosen, onClick = { onChoose(value) }) }
    }
}

/** One of a few amounts: what its chip says, and what is [spoken] for it when the chip is short. */
internal class EvenChoice(val value: Int, val label: String, val spoken: String = label)

/** A few amounts in one row, all as wide as each other. The chosen one is dark. */
@Composable
internal fun EvenChips(options: List<EvenChoice>, chosen: Int, onChoose: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().selectableGroup()) {
        options.forEach { option ->
            val on = option.value == chosen
            val edge = if (on) Modifier else Modifier.border(1.5.dp, kidColors.line2, CHIP)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(CHIP)
                    .background(if (on) kidColors.ink else kidColors.card)
                    .then(edge)
                    .selectable(selected = on, role = Role.RadioButton) { onChoose(option.value) }
                    .semantics { contentDescription = option.spoken }
                    .padding(horizontal = 4.dp),
            ) {
                Text(
                    option.label,
                    color = if (on) kidColors.bg else kidColors.ink,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }
    }
}

private val CHIP = RoundedCornerShape(16.dp)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(initialMinute: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    val state = rememberTimePickerState(
        initialHour = (initialMinute / MINUTES_PER_HOUR) % HOURS_PER_DAY,
        initialMinute = initialMinute % MINUTES_PER_HOUR,
        is24Hour = false,
    )
    AppDialog(
        onDismiss = onDismiss,
        title = str(R.string.kx_pick_a_time),
        confirmText = str(R.string.kx_ok),
        onConfirm = { onConfirm(state.hour * MINUTES_PER_HOUR + state.minute) },
        dismissText = str(R.string.k_cancel),
    ) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { TimePicker(state = state) }
    }
}
