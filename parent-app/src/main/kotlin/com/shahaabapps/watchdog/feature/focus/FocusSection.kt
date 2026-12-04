package com.shahaabapps.watchdog.feature.focus

import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.material.icons.filled.Public
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.core.model.FocusWindow
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.components.CupertinoSwitch
import com.shahaabapps.core.ui.components.StatusChip
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.tourTarget

private val BEDTIME_TINT = Color(0xFF7C6FF0)
private val SCHOOL_TINT = Color(0xFFF59E0B)
private val DAY_LABELS = listOf("M", "T", "W", "T", "F", "S", "S")
private val DAY_SHORT = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
private val DAY_NAMES = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")

private fun clock(minute: Int): String {
    val h = (minute / 60) % 24
    val m = minute % 60
    val ampm = if (h < 12) "AM" else "PM"
    val h12 = when {
        h == 0 -> 12
        h > 12 -> h - 12
        else -> h
    }
    return "%d:%02d %s".format(h12, m, ampm)
}

private fun daysSummary(days: Set<Int>): String = when {
    days.size == 7 -> "Every day"
    days == setOf(1, 2, 3, 4, 5) -> "Weekdays"
    days == setOf(6, 7) -> "Weekends"
    days.isEmpty() -> "No days"
    // "M T T" was ambiguous (Tuesday or Thursday?).
    else -> days.sorted().joinToString(", ") { DAY_SHORT[it - 1] }
}

/** Compact summary card shown on the dashboard; tap to edit. */
@Composable
fun FocusCard(settings: FocusSettings, onEdit: () -> Unit, zones: ChildZones = ChildZones(), childName: String = "") {
    CupertinoCard(onClick = onEdit) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            ZoneNote(zones, childName)
            FocusSummaryRow(
                icon = Icons.Filled.Bedtime,
                tint = BEDTIME_TINT,
                title = "Bedtime",
                window = settings.bedtime,
            )
            FocusSummaryRow(
                icon = Icons.Filled.School,
                tint = SCHOOL_TINT,
                title = "School",
                window = settings.school,
            )
        }
    }
}

@Composable
private fun FocusSummaryRow(icon: ImageVector, tint: Color, title: String, window: FocusWindow) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(tint.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.material3.Icon(icon, contentDescription = null, tint = tint)
        }
        Column(modifier = Modifier.weight(1f).padding(start = Spacing.md)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                if (window.enabled) {
                    "${clock(window.startMinute)} – ${clock(window.endMinute)} · ${daysSummary(window.days)}"
                } else {
                    "Tap to set a schedule"
                },
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.colors.secondaryLabel,
            )
        }
        StatusChip(
            text = if (window.enabled) "On" else "Off",
            color = if (window.enabled) AppTheme.colors.success else AppTheme.colors.secondaryLabel,
        )
    }
}

/** Bottom-sheet editor body for both focus windows. */
@Composable
fun FocusEditor(
    initial: FocusSettings,
    installedApps: List<com.shahaabapps.core.model.InstalledApp>,
    onSave: (FocusSettings) -> Unit,
    zones: ChildZones = ChildZones(),
    childName: String = "",
    onSetZone: (String) -> Unit = {},
) {
    var bedtime by remember { mutableStateOf(initial.bedtime) }
    var school by remember { mutableStateOf(initial.school) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.lg)
            .padding(bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Focus times", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
            com.shahaabapps.watchdog.feature.guide.ShowMeHowButton(com.shahaabapps.watchdog.feature.guide.FeatureGuides.FOCUS)
        }
        Text(
            "Apps are blocked on ${childName.ifBlank { "your child" }}'s phone during these hours. Phone calls still work, " +
                "plus any apps you allow for each one.",
            style = MaterialTheme.typography.bodySmall,
            color = AppTheme.colors.secondaryLabel,
        )
        WindowEditor(
            icon = Icons.Filled.Bedtime,
            tint = BEDTIME_TINT,
            title = "Bedtime",
            window = bedtime,
            installedApps = installedApps,
            onChange = { bedtime = it },
            modifier = Modifier.tourTarget("focus.bedtime"),
        )
        WindowEditor(
            icon = Icons.Filled.School,
            tint = SCHOOL_TINT,
            title = "School",
            window = school,
            installedApps = installedApps,
            onChange = { school = it },
            modifier = Modifier.tourTarget("focus.school"),
        )
        // Below the schedules: it led the sheet, ahead of what parents came for.
        TimeZoneRow(zones = zones, childName = childName, onSetZone = onSetZone)
        CupertinoPrimaryButton(
            text = "Save",
            onClick = { onSave(FocusSettings(bedtime = bedtime, school = school)) },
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
    installedApps: List<com.shahaabapps.core.model.InstalledApp>,
    onChange: (FocusWindow) -> Unit,
    modifier: Modifier = Modifier,
) {
    var pickStart by remember { mutableStateOf(false) }
    var pickEnd by remember { mutableStateOf(false) }
    var pickApps by remember { mutableStateOf(false) }

    CupertinoCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(tint.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center,
                ) {
                    androidx.compose.material3.Icon(icon, contentDescription = null, tint = tint)
                }
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f).padding(start = Spacing.md),
                )
                CupertinoSwitch(
                    checked = window.enabled,
                    onCheckedChange = { onChange(window.copy(enabled = it)) },
                )
            }

            if (window.enabled) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    TimeField(label = "Start", minute = window.startMinute, tint = tint, onClick = { pickStart = true }, modifier = Modifier.weight(1f))
                    TimeField(label = "End", minute = window.endMinute, tint = tint, onClick = { pickEnd = true }, modifier = Modifier.weight(1f))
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
                    androidx.compose.material3.Icon(
                        Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(20.dp),
                    )
                    Column(modifier = Modifier.weight(1f).padding(start = Spacing.md)) {
                        Text("Allowed apps", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            if (window.allowedPackages.isEmpty()) "None — everything is blocked"
                            else if (window.allowedPackages.size == 1) "1 app stays usable" else "${window.allowedPackages.size} apps stay usable",
                            style = MaterialTheme.typography.bodySmall,
                            color = AppTheme.colors.secondaryLabel,
                        )
                    }
                    androidx.compose.material3.Icon(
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
            title = "$title · allowed apps",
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
        (1..7).forEach { day ->
            val on = day in days
            // A checkbox per day for TalkBack: it read "T" twice and never said on or off.
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(CircleShape)
                    .background(if (on) tint else tint.copy(alpha = 0.10f))
                    .toggleable(value = on, role = androidx.compose.ui.semantics.Role.Checkbox) { onToggle(day) }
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

/** Multi-select dialog of installed apps to allow during a focus window. */
@Composable
private fun AllowedAppsDialog(
    title: String,
    apps: List<com.shahaabapps.core.model.InstalledApp>,
    selected: Set<String>,
    tint: Color,
    onDismiss: () -> Unit,
    onConfirm: (Set<String>) -> Unit,
) {
    var picked by remember { mutableStateOf(selected) }
    com.shahaabapps.core.ui.components.AppDialog(
        onDismiss = onDismiss,
        title = title,
        confirmText = "Done",
        onConfirm = { onConfirm(picked) },
        dismissText = "Cancel",
    ) {
        run {
            if (apps.isEmpty()) {
                Text(
                    "No apps yet. Open Shield on the child's phone so its apps appear here.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppTheme.colors.secondaryLabel,
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                ) {
                    items(apps, key = { it.packageName }) { app ->
                        val on = app.packageName in picked
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    picked = picked.toMutableSet().apply { if (!add(app.packageName)) remove(app.packageName) }
                                }
                                .padding(vertical = 8.dp),
                        ) {
                            com.shahaabapps.core.ui.components.AppIcon(
                                base64 = app.icon,
                                label = app.label,
                                size = 32.dp,
                                modifier = Modifier.padding(end = Spacing.md),
                            )
                            Text(
                                app.label.ifBlank { app.packageName },
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.weight(1f),
                            )
                            androidx.compose.material3.Checkbox(
                                checked = on,
                                onCheckedChange = {
                                    picked = picked.toMutableSet().apply { if (!add(app.packageName)) remove(app.packageName) }
                                },
                                colors = androidx.compose.material3.CheckboxDefaults.colors(checkedColor = tint),
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePickerDialog(initialMinute: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    val state = rememberTimePickerState(
        initialHour = (initialMinute / 60) % 24,
        initialMinute = initialMinute % 60,
        is24Hour = false,
    )
    com.shahaabapps.core.ui.components.AppDialog(
        onDismiss = onDismiss,
        title = "Pick a time",
        confirmText = "OK",
        onConfirm = { onConfirm(state.hour * 60 + state.minute) },
        dismissText = "Cancel",
    ) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            TimePicker(state = state)
        }
    }
}

/** "Times are Emma's time (Dubai)" — plus a warning when the phone is elsewhere. */
@Composable
private fun ZoneNote(zones: ChildZones, childName: String) {
    if (zones.home.isBlank()) return
    val who = childName.ifBlank { "your child" }
    Column {
        Text(
            "Times are $who's time (${zoneCity(zones.home)})",
            style = MaterialTheme.typography.bodySmall,
            color = AppTheme.colors.secondaryLabel,
        )
        if (zones.away) {
            Text(
                "$who's phone is on ${zoneCity(zones.phone)} time · tap to change",
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.colors.destructive,
            )
        }
    }
}

/** Editor row: the home time zone schedules follow, with a picker. */
@Composable
private fun TimeZoneRow(zones: ChildZones, childName: String, onSetZone: (String) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    val who = childName.ifBlank { "your child" }
    CupertinoCard(modifier = Modifier.tourTarget("focus.zone"), onClick = { picking = true }) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text("Time zone", style = MaterialTheme.typography.bodyLarge)
            Text(
                if (zones.home.isBlank()) "Not set yet · tap to choose"
                else "Times are $who's local time (${zoneCity(zones.home)}) · tap to change",
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.colors.secondaryLabel,
            )
            if (zones.away) {
                Text(
                    "The phone is on ${zoneCity(zones.phone)} time. " +
                        "Switch if $who is travelling.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppTheme.colors.destructive,
                )
            }
        }
    }
    if (picking) {
        TimeZonePicker(
            phoneZone = zones.phone,
            onPick = { onSetZone(it); picking = false },
            onDismiss = { picking = false },
        )
    }
}

private fun zoneOffsetLabel(id: String): String {
    val off = zoneOffset(id) ?: return ""
    return if (off.totalSeconds == 0) "UTC" else "UTC" + off.id
}

/** Searchable list of time zones, with the phone's current zone offered first. */
@Composable
private fun TimeZonePicker(phoneZone: String, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val all = remember {
        java.time.ZoneId.getAvailableZoneIds()
            .filter { it.contains('/') && !it.startsWith("Etc/") && !it.startsWith("SystemV/") && it !in OLD_ZONE_NAMES }
            .sorted()
    }
    val shown = remember(query) {
        val q = query.trim()
        if (q.isEmpty()) all else all.filter { it.contains(q, ignoreCase = true) || zoneCity(it).contains(q, ignoreCase = true) }
    }
    com.shahaabapps.core.ui.components.AppDialog(
        onDismiss = onDismiss,
        title = "Child's time zone",
        icon = androidx.compose.material.icons.Icons.Filled.Public,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            if (phoneZone.isNotBlank()) {
                Text(
                    "Use the phone's zone: ${zoneCity(phoneZone)} (${zoneOffsetLabel(phoneZone)})",
                    style = MaterialTheme.typography.bodyLarge,
                    color = AppTheme.colors.accent,
                    modifier = Modifier.fillMaxWidth().clickable { onPick(phoneZone) }.padding(vertical = Spacing.sm),
                )
            }
            androidx.compose.material3.OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                label = { Text("Search city") },
                modifier = Modifier.fillMaxWidth(),
            )
            androidx.compose.foundation.lazy.LazyColumn(modifier = Modifier.height(320.dp)) {
                items(shown.size) { i ->
                    val id = shown[i]
                    Text(
                        "${zoneCity(id)} · ${id.substringBefore('/')} (${zoneOffsetLabel(id)})",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.fillMaxWidth().clickable { onPick(id) }.padding(vertical = Spacing.sm),
                    )
                }
            }
        }
    }
}

/**
 * Old spellings Android still lists beside the current one (Asmera and Asmara,
 * Calcutta and Kolkata…): shown once, under the current name.
 */
private val OLD_ZONE_NAMES = setOf(
    "Africa/Asmera", "Africa/Timbuktu", "America/Buenos_Aires", "America/Catamarca", "America/Cordoba",
    "America/Godthab", "America/Indianapolis", "America/Jujuy", "America/Louisville", "America/Mendoza",
    "America/Ensenada", "America/Fort_Wayne", "America/Knox_IN", "America/Porto_Acre", "America/Rosario",
    "America/Shiprock", "America/Virgin", "America/Coral_Harbour", "America/Atka", "Asia/Ashkhabad",
    "Asia/Calcutta", "Asia/Chongqing", "Asia/Chungking", "Asia/Dacca", "Asia/Harbin", "Asia/Istanbul",
    "Asia/Kashgar", "Asia/Katmandu", "Asia/Macao", "Asia/Rangoon", "Asia/Saigon", "Asia/Tel_Aviv",
    "Asia/Thimbu", "Asia/Ujung_Pandang", "Asia/Ulan_Bator", "Atlantic/Faeroe", "Atlantic/Jan_Mayen",
    "Australia/ACT", "Australia/Canberra", "Australia/LHI", "Australia/NSW", "Australia/North",
    "Australia/Queensland", "Australia/South", "Australia/Tasmania", "Australia/Victoria", "Australia/West",
    "Australia/Yancowinna", "Europe/Belfast", "Europe/Kiev", "Europe/Nicosia", "Europe/Tiraspol",
    "Pacific/Enderbury", "Pacific/Johnston", "Pacific/Ponape", "Pacific/Samoa", "Pacific/Truk", "Pacific/Yap",
)
