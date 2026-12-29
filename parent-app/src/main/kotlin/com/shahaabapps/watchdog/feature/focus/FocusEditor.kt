package com.shahaabapps.watchdog.feature.focus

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.core.model.FocusWindow
import com.shahaabapps.core.model.InstalledApp
import com.shahaabapps.core.ui.components.ConfirmDialog
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.components.CupertinoSwitch
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.guide.FeatureGuides
import com.shahaabapps.watchdog.feature.guide.ShowMeHowButton
import com.shahaabapps.watchdog.ui.AppLook
import com.shahaabapps.watchdog.util.DAYS_PER_WEEK
import com.shahaabapps.watchdog.util.MINUTES_PER_HOUR

/** Bedtime 9:00 PM–7:00 AM every day; School 8:00 AM–3:00 PM Mon–Fri. */
private val DEFAULTS = FocusSettings()

/** Bottom-sheet editor body for both focus windows. */
@Composable
fun FocusEditor(
    initial: FocusSettings,
    installedApps: List<InstalledApp>,
    onSave: (FocusSettings) -> Unit,
    zones: ChildZones = ChildZones(),
    childName: String = "",
    onSetZone: (String) -> Unit = {},
    /** Whether there are unsaved edits, so the sheet can ask before closing. */
    onDirtyChange: (Boolean) -> Unit = {},
) {
    var bedtime by remember { mutableStateOf(initial.bedtime) }
    var school by remember { mutableStateOf(initial.school) }
    var confirmLong by remember { mutableStateOf(false) }
    val dirty = bedtime != initial.bedtime || school != initial.school
    LaunchedEffect(dirty) { onDirtyChange(dirty) }
    val save = { onSave(initial.copy(bedtime = bedtime, school = school)) }
    val longOnes = listOfNotNull(
        (str(R.string.p_bedtime) to bedtime).takeIf { isLongWindow(bedtime) },
        (str(R.string.p_school) to school).takeIf { isLongWindow(school) },
    )
    if (confirmLong) {
        val (name, window) = longOnes.firstOrNull() ?: ("" to bedtime)
        ConfirmDialog(
            title = str(R.string.p_block_apps_for_x_hours_a_day, windowMinutes(window) / MINUTES_PER_HOUR),
            message = str(
                R.string.pb_x_runs_from_x_to_x,
                name,
                clock(window.startMinute),
                clock(window.endMinute),
                childName.ifBlank { str(R.string.pb_your_child) },
            ),
            confirmText = str(R.string.p_save_anyway),
            cancelText = str(R.string.p_change_times),
            onConfirm = { confirmLong = false; save() },
            onDismiss = { confirmLong = false },
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.lg)
            .padding(bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(str(R.string.p_focus_times), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
            ShowMeHowButton(FeatureGuides.FOCUS)
        }
        Text(
            str(R.string.pb_apps_are_closed_on_x_s_phone, childName.ifBlank { str(R.string.pb_your_child) }),
            style = MaterialTheme.typography.bodySmall,
            color = AppTheme.colors.secondaryLabel,
        )
        WindowEditor(
            icon = Icons.Filled.Bedtime,
            tint = BEDTIME_TINT,
            title = str(R.string.p_bedtime),
            window = bedtime,
            defaults = DEFAULTS.bedtime,
            installedApps = installedApps,
            onChange = { bedtime = it },
            modifier = Modifier.tourTarget("focus.bedtime"),
        )
        WindowEditor(
            icon = Icons.Filled.School,
            tint = SCHOOL_TINT,
            title = str(R.string.p_school),
            window = school,
            defaults = DEFAULTS.school.copy(days = AppLook.schoolDays()),
            installedApps = installedApps,
            onChange = { school = it },
            modifier = Modifier.tourTarget("focus.school"),
        )
        // Below the schedules: it led the sheet, ahead of what parents came for.
        TimeZoneRow(zones = zones, childName = childName, onSetZone = onSetZone)
        CupertinoPrimaryButton(
            text = str(R.string.p_save),
            // A window over ~16 hours (e.g. 12:01 AM to 12:00 AM) blocks the phone
            // nearly all day: ask first.
            onClick = { if (longOnes.isNotEmpty()) confirmLong = true else save() },
            modifier = Modifier.tourTarget("focus.save"),
        )
    }
}

@Composable
private fun WindowEditor(
    icon: ImageVector,
    tint: Color,
    title: String,
    window: FocusWindow,
    defaults: FocusWindow,
    installedApps: List<InstalledApp>,
    onChange: (FocusWindow) -> Unit,
    modifier: Modifier = Modifier,
) {
    var pickStart by remember { mutableStateOf(false) }
    var pickEnd by remember { mutableStateOf(false) }
    var pickApps by remember { mutableStateOf(false) }

    CupertinoCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            // The whole row is the switch, so TalkBack reads "Bedtime, switch, off"
            // and tapping the name toggles it (the switch alone had no label).
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .toggleable(value = window.enabled, role = Role.Switch) { on ->
                        onChange(if (on) switchedOn(window, defaults) else window.copy(enabled = false))
                    },
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(tint.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = null, tint = tint)
                }
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f).padding(start = Spacing.md),
                )
                CupertinoSwitch(checked = window.enabled, onCheckedChange = null)
            }

            if (window.enabled) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    TimeField(
                        label = str(R.string.p_start),
                        minute = window.startMinute,
                        tint = tint,
                        onClick = { pickStart = true },
                        modifier = Modifier.weight(1f),
                    )
                    TimeField(
                        label = str(R.string.p_end),
                        minute = window.endMinute,
                        tint = tint,
                        onClick = { pickEnd = true },
                        modifier = Modifier.weight(1f),
                    )
                }
                DayPicker(days = window.days, tint = tint, onToggle = { day ->
                    val next = window.days.toMutableSet().apply { if (!add(day)) remove(day) }
                    onChange(window.copy(days = next))
                })
                // Allowed apps: stay usable while this window is active.
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { pickApps = true }
                        .background(tint.copy(alpha = 0.10f))
                        .padding(horizontal = Spacing.md, vertical = Spacing.sm),
                ) {
                    Icon(
                        Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(20.dp),
                    )
                    Column(modifier = Modifier.weight(1f).padding(start = Spacing.md)) {
                        Text(str(R.string.p_allowed_apps), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            when (window.allowedPackages.size) {
                                0 -> str(R.string.p_none_everything_is_closed)
                                1 -> str(R.string.p_t_1_app_stays_usable)
                                else -> str(R.string.p_x_apps_stay_usable, window.allowedPackages.size)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = AppTheme.colors.secondaryLabel,
                        )
                    }
                    Icon(
                        Icons.Filled.ChevronRight,
                        contentDescription = null,
                        tint = AppTheme.colors.secondaryLabel,
                    )
                }
            }
        }
    }

    if (pickApps) {
        AllowedAppsDialog(
            title = str(R.string.p_x_allowed_apps, title),
            apps = installedApps,
            selected = window.allowedPackages,
            tint = tint,
            onDismiss = { pickApps = false },
            onConfirm = { onChange(window.copy(allowedPackages = it)); pickApps = false },
        )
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

@Composable
private fun TimeField(label: String, minute: Int, tint: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(tint.copy(alpha = 0.10f))
            .clickable(onClick = onClick)
            .padding(horizontal = Spacing.md, vertical = Spacing.sm),
    ) {
        Text(label, fontSize = 12.sp, color = AppTheme.colors.secondaryLabel)
        Text(clock(minute), fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = tint)
    }
}

@Composable
private fun DayPicker(days: Set<Int>, tint: Color, onToggle: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        for (day in 1..DAYS_PER_WEEK) {
            val on = day in days
            // A checkbox per day for TalkBack: it read "T" twice and never said on or off.
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(CircleShape)
                    .background(if (on) tint else tint.copy(alpha = 0.10f))
                    .toggleable(value = on, role = Role.Checkbox) { onToggle(day) }
                    .semantics { contentDescription = DAY_NAMES[day - 1] }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    DAY_LABELS[day - 1],
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (on) Color.White else AppTheme.colors.secondaryLabel,
                )
            }
        }
    }
}
