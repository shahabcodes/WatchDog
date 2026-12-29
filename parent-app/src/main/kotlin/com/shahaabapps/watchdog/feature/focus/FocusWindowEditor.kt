package com.shahaabapps.watchdog.feature.focus

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.FocusWindow
import com.shahaabapps.core.model.InstalledApp
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.CupertinoSwitch
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.util.DAYS_PER_WEEK
import com.shahaabapps.watchdog.util.MINUTES_PER_DAY
import com.shahaabapps.watchdog.util.MINUTES_PER_HOUR

/** One tap on minus or plus moves a time this far; tap the time itself for an exact minute. */
private const val STEP_MINUTES = 15

/**
 * How one window looks: its icon and the icon's colours, the colour of its
 * chosen apps, its name, the sentence for its hours ("Closed 9 PM to 7 AM") and
 * the line under its bars.
 */
internal class WindowLook(
    val icon: ImageVector,
    val hue: IconHue,
    val tint: Color,
    val title: String,
    @StringRes val hours: Int,
    @StringRes val pullHint: Int,
)

/** Bedtime: the moon, violet. */
internal fun bedtimeLook(): WindowLook =
    WindowLook(OkIcons.Moon, HueViolet, BEDTIME_TINT, str(R.string.p_bedtime), R.string.pe_closed_x_to_x, R.string.px_pull_bedtime)

/** School: the school, blue. */
internal fun schoolLook(): WindowLook =
    WindowLook(OkIcons.School, HueBlue, SCHOOL_TINT, str(R.string.p_school), R.string.pe_school_x_to_x, R.string.px_pull_school)

/** A time as the design writes it: "9 PM", and "9:10 PM" when it is not on the hour. */
internal fun shortClock(minute: Int): String = clock(minute).replace(":00", "")

/** How long [minutes] is: "10 h", "45 min", "6 h 45 min". */
internal fun lengthWords(minutes: Int): String {
    val hours = minutes / MINUTES_PER_HOUR
    val rest = minutes % MINUTES_PER_HOUR
    return when {
        hours == 0 -> str(R.string.pa_x_min, rest)
        rest == 0 -> str(R.string.px_x_h, hours)
        else -> str(R.string.p_x_h_x_min, hours, rest)
    }
}

/**
 * One window's card: its switch, then (when on) its hours in words, From and
 * Until, the days and the apps that stay open.
 */
@Composable
internal fun WindowEditor(
    look: WindowLook,
    window: FocusWindow,
    defaults: FocusWindow,
    installedApps: List<InstalledApp>,
    onChange: (FocusWindow) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Bars only when they can show the times as they are: a saved 9:10 PM opens
    // in Custom, so it is never rounded without the parent asking.
    var custom by remember { mutableStateOf(!onHalfHours(window.startMinute, window.endMinute)) }

    CupertinoCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            WindowSwitch(look, window.enabled) { on ->
                val next = if (on) switchedOn(window, defaults) else window.copy(enabled = false)
                // Switching on may bring the usual times back: choose the view again for them.
                if (on) custom = !onHalfHours(next.startMinute, next.endMinute)
                onChange(next)
            }
            if (window.enabled) {
                HoursPanel(look, window, custom, onCustomChange = { custom = it }, onChange = onChange)
                CallsNote(window)
                DaysAndApps(look, window, installedApps, onChange)
            }
        }
    }
}

/**
 * A window's hours: "Half hours" or "Custom", the hours in words, then the bars
 * or the exact times. With [onShowHow], "Show me how" stands under the bars.
 */
@Composable
internal fun HoursPanel(
    look: WindowLook,
    window: FocusWindow,
    custom: Boolean,
    onCustomChange: (Boolean) -> Unit,
    onChange: (FocusWindow) -> Unit,
    onShowHow: (() -> Unit)? = null,
) {
    var pickStart by remember { mutableStateOf(false) }
    var pickEnd by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        HoursModeSwitch(custom, onCustomChange)
        WindowHours(look, window)
        if (custom) {
            CustomTimes(window, onChange, onPickStart = { pickStart = true }, onPickEnd = { pickEnd = true })
        } else {
            HourBars(window.startMinute, window.endMinute, str(look.pullHint), onChange = { from, until ->
                onChange(window.copy(startMinute = from, endMinute = until))
            })
            if (onShowHow != null) ShowHowPill(onShowHow, Modifier.align(Alignment.CenterHorizontally))
        }
    }
    if (pickStart) {
        TimePickerDialog(
            initialMinute = window.startMinute,
            onDismiss = { pickStart = false },
            onConfirm = { onChange(window.copy(startMinute = it)); pickStart = false },
        )
    }
    if (pickEnd) {
        TimePickerDialog(
            initialMinute = window.endMinute,
            onDismiss = { pickEnd = false },
            onConfirm = { onChange(window.copy(endMinute = it)); pickEnd = false },
        )
    }
}

/** "Calls always work.", or the warning for a window that runs most of the day. */
@Composable
internal fun CallsNote(window: FocusWindow, modifier: Modifier = Modifier, centered: Boolean = false) {
    val long = isLongWindow(window)
    Text(
        if (long) str(R.string.pe_more_than_x_hours, LONG_WINDOW_MINUTES / MINUTES_PER_HOUR) else str(R.string.pe_calls_always_work),
        style = if (centered) OkType.body else OkType.small,
        color = if (long) AppTheme.colors.destructive else AppTheme.colors.secondaryLabel,
        textAlign = if (centered) TextAlign.Center else TextAlign.Start,
        modifier = modifier,
    )
}

/** The days a window is on, and the apps that stay open in it. [onCard] is false on a page, where the days stand on the page itself. */
@Composable
internal fun DaysAndApps(
    look: WindowLook,
    window: FocusWindow,
    installedApps: List<InstalledApp>,
    onChange: (FocusWindow) -> Unit,
    onCard: Boolean = true,
) {
    var pickApps by remember { mutableStateOf(false) }
    PartLabel(str(R.string.pe_days), onCard)
    DayPicker(days = window.days, onCard = onCard, onToggle = { day ->
        val next = window.days.toMutableSet().apply { if (!add(day)) remove(day) }
        onChange(window.copy(days = next))
    })
    PartLabel(str(R.string.p_allowed_apps), onCard)
    AllowedAppsRow(count = window.allowedPackages.size, onCard = onCard, onClick = { pickApps = true })
    if (pickApps) {
        AllowedAppsDialog(
            title = str(R.string.p_x_allowed_apps, look.title),
            apps = installedApps,
            selected = window.allowedPackages,
            tint = look.tint,
            onDismiss = { pickApps = false },
            onConfirm = { onChange(window.copy(allowedPackages = it)); pickApps = false },
        )
    }
}

/** [minute] moved by [by] minutes, wrapping round midnight. */
internal fun stepped(minute: Int, by: Int): Int = Math.floorMod(minute + by, MINUTES_PER_DAY)

/**
 * The whole row is the switch, so TalkBack reads "Bedtime, switch, off" and
 * tapping the name toggles it (the switch alone had no label).
 */
@Composable
private fun WindowSwitch(look: WindowLook, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(15.dp))
            .toggleable(value = on, role = Role.Switch, onValueChange = onChange),
    ) {
        HueIcon(look.icon, look.hue, off = !on)
        Text(
            look.title,
            style = OkType.childName,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f).padding(start = Spacing.md),
        )
        CupertinoSwitch(checked = on, onCheckedChange = null)
    }
}

/** "Closed 9 PM to 7 AM" and, under it, "10 h, every day". */
@Composable
private fun WindowHours(look: WindowLook, window: FocusWindow) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically), modifier = Modifier.heightIn(min = 68.dp)) {
        Text(
            str(look.hours, shortClock(window.startMinute), shortClock(window.endMinute)),
            style = OkType.childName.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            // The days go second, so in English they start small: "10 h, every day".
            str(R.string.px_x_comma_x, lengthWords(windowMinutes(window)), daysSummary(window.days).replaceFirstChar { it.lowercase() }),
            style = MaterialTheme.typography.bodyMedium,
            color = AppTheme.colors.secondaryLabel,
        )
    }
}

/** "Custom": From and Until to the exact minute, by minus and plus or the time picker. */
@Composable
private fun CustomTimes(window: FocusWindow, onChange: (FocusWindow) -> Unit, onPickStart: () -> Unit, onPickEnd: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        TimeStepper(
            words = StepWords(str(R.string.p_from), str(R.string.pe_from_earlier), str(R.string.pe_from_later)),
            minute = window.startMinute,
            onStep = { onChange(window.copy(startMinute = stepped(window.startMinute, it))) },
            onPick = onPickStart,
            modifier = Modifier.weight(1f),
        )
        TimeStepper(
            words = StepWords(str(R.string.p_until), str(R.string.pe_until_earlier), str(R.string.pe_until_later)),
            minute = window.endMinute,
            onStep = { onChange(window.copy(endMinute = stepped(window.endMinute, it))) },
            onPick = onPickEnd,
            modifier = Modifier.weight(1f),
        )
    }
}

/** An end's words: its name, and what earlier and later are called for TalkBack. */
internal class StepWords(val label: String, val earlier: String, val later: String)

/**
 * A time with minus and plus under it. The buttons sit below the time, not
 * beside it, so two steppers fit side by side on a narrow phone and in large text.
 */
@Composable
private fun TimeStepper(words: StepWords, minute: Int, onStep: (Int) -> Unit, onPick: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.clip(Shapes.field).background(AppTheme.colors.soft).padding(4.dp)) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(role = Role.Button, onClick = onPick)
                .heightIn(min = 48.dp)
                .padding(vertical = 6.dp)
                .clearAndSetSemantics { contentDescription = str(R.string.p_x_x_change, words.label, clock(minute)) },
        ) {
            Text(words.label, style = OkType.small, color = AppTheme.colors.secondaryLabel)
            Text(clock(minute), style = OkType.cardNumber, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            StepButton(OkIcons.Minus, words.earlier, { onStep(-STEP_MINUTES) }, Modifier.weight(1f))
            StepButton(OkIcons.Plus, words.later, { onStep(STEP_MINUTES) }, Modifier.weight(1f))
        }
    }
}

@Composable
private fun StepButton(icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(AppTheme.colors.card)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Icon(icon, contentDescription = description, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
    }
}

/** The name of a part: "Days". Bigger on a page than inside a card. */
@Composable
private fun PartLabel(text: String, onCard: Boolean) {
    Text(
        text,
        style = if (onCard) OkType.label.copy(fontSize = 17.5.sp, lineHeight = 22.sp) else OkType.childName.copy(fontSize = 20.sp),
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(top = if (onCard) 0.dp else 4.dp).semantics { heading() },
    )
}

@Composable
private fun DayPicker(days: Set<Int>, onCard: Boolean, onToggle: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        for (day in 1..DAYS_PER_WEEK) {
            val on = day in days
            // A checkbox per day for TalkBack: it read "T" twice and never said on or off.
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 50.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(if (on) AppTheme.colors.accentFill else if (onCard) AppTheme.colors.soft else AppTheme.colors.card)
                    .toggleable(value = on, role = Role.Checkbox) { onToggle(day) }
                    .semantics { contentDescription = DAY_NAMES[day - 1] }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    DAY_LABELS[day - 1],
                    style = OkType.label,
                    color = if (on) AppTheme.colors.onAccent else AppTheme.colors.secondaryLabel,
                )
            }
        }
    }
}

/** How many apps stay usable while this window is on; tap to choose them. */
@Composable
private fun AllowedAppsRow(count: Int, onCard: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(Shapes.field)
            .background(if (onCard) AppTheme.colors.soft else AppTheme.colors.card)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 54.dp)
            .padding(horizontal = Spacing.md, vertical = Spacing.sm),
    ) {
        Text(
            when (count) {
                0 -> str(R.string.p_none_everything_is_closed)
                1 -> str(R.string.p_t_1_app_stays_usable)
                else -> str(R.string.p_x_apps_stay_usable, count)
            },
            style = OkType.body,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        RowArrow()
    }
}
