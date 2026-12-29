package com.shahaabapps.shield.feature.rules

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.GetApp
import androidx.compose.material.icons.filled.ImageSearch
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.model.ChildLock
import com.shahaabapps.core.model.ChildLockKind
import com.shahaabapps.core.model.ChildLocks
import com.shahaabapps.core.model.FocusName
import com.shahaabapps.core.model.InstalledApp
import com.shahaabapps.core.model.PictureCheck
import com.shahaabapps.core.model.ProtectionLock
import com.shahaabapps.core.model.ProtectionSettings
import com.shahaabapps.core.model.TimeWindow
import com.shahaabapps.core.ui.components.AppDialog
import com.shahaabapps.core.ui.components.AppIcon
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.CupertinoListRow
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.components.CupertinoTextField
import com.shahaabapps.core.ui.components.SectionHeader
import com.shahaabapps.core.ui.text.LockWords
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.shield.R

internal fun iconFor(kind: ChildLockKind): ImageVector = when (kind) {
    ChildLockKind.APP_BLOCK -> Icons.Filled.Block
    ChildLockKind.APP_LIMIT -> Icons.Filled.Timer
    ChildLockKind.APP_HOURS, ChildLockKind.APP_ALLOWED_HOURS -> Icons.Filled.Schedule
    ChildLockKind.APP_SUPERVISE -> Icons.Filled.Visibility
    ChildLockKind.APP_NO_FLOATING -> Icons.Filled.PictureInPictureAlt
    ChildLockKind.APP_CHECK_PICTURES -> Icons.Filled.ImageSearch
    ChildLockKind.APP_NO_HIDDEN -> Icons.Filled.VisibilityOff
    ChildLockKind.QUIET_TIME -> Icons.Filled.Bedtime
    ChildLockKind.INSTALL_BLOCK, ChildLockKind.INSTALL_ALL -> Icons.Filled.GetApp
    ChildLockKind.PROTECTION -> Icons.Filled.Shield
}

@Composable
internal fun KindList(protection: ProtectionSettings, locks: List<ChildLock>, onChoose: (ChildLockKind) -> Unit) {
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Spacing.lg).padding(bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        val groups = kindGroups(protection, locks)
        groups.forEach { (header, kinds) ->
            SectionHeader(text = header, modifier = Modifier.padding(start = Spacing.md))
            CupertinoCard {
                kinds.forEachIndexed { i, (k, title, subtitle) ->
                    CupertinoListRow(
                        title = title,
                        subtitle = subtitle,
                        leadingIcon = iconFor(k),
                        showDivider = i < kinds.lastIndex,
                        onClick = { onChoose(k) },
                    )
                }
            }
        }
    }
}

@Composable
internal fun AppPicker(apps: List<InstalledApp>, onPick: (InstalledApp) -> Unit) {
    var query by remember { mutableStateOf("") }
    val shown = matchingApps(apps, query)
    Column(modifier = Modifier.padding(horizontal = Spacing.lg)) {
        CupertinoTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = str(R.string.kx_search_apps),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.size(Spacing.sm))
        Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(bottom = Spacing.xl)) {
            if (shown.isEmpty()) {
                Text(
                    if (apps.isEmpty()) str(R.string.kx_no_apps_to_pick_from_yet) else str(R.string.kx_no_app_matches),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppTheme.colors.secondaryLabel,
                    modifier = Modifier.padding(Spacing.md),
                )
            } else {
                CupertinoCard {
                    shown.forEachIndexed { i, a ->
                        val label = a.label.ifBlank { a.packageName }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPick(a) }
                                .padding(horizontal = Spacing.md, vertical = Spacing.sm),
                        ) {
                            AppIcon(base64 = a.icon, label = label, size = 36.dp)
                            Spacer(Modifier.width(Spacing.md))
                            Column(Modifier.weight(1f)) {
                                Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                Text(a.packageName, style = MaterialTheme.typography.bodySmall, color = AppTheme.colors.secondaryLabel)
                            }
                        }
                        if (i < shown.lastIndex) {
                            HorizontalDivider(
                                color = AppTheme.colors.separator,
                                modifier = Modifier.padding(start = Spacing.md + 36.dp + Spacing.md),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AppHeader(app: InstalledApp?) {
    app ?: return
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = Spacing.sm)) {
        AppIcon(base64 = app.icon, label = app.label, size = 40.dp)
        Spacer(Modifier.width(Spacing.md))
        Text(app.label.ifBlank { app.packageName }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LimitDetails(app: InstalledApp?, onDone: (Int) -> Unit) {
    var minutes by remember { mutableIntStateOf(60) }
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Spacing.lg).padding(bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        AppHeader(app)
        SectionHeader(text = str(R.string.kx_time_a_day), modifier = Modifier.padding(start = Spacing.md))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            listOf(15, 30, 45, 60, 90, 120, 180).forEach { m ->
                Chip(LockWords.minutes(m), selected = m == minutes) { minutes = m }
            }
        }
        Text(
            str(R.string.kx_if_your_parent_set_a_shorter_limit),
            style = MaterialTheme.typography.bodySmall,
            color = AppTheme.colors.secondaryLabel,
        )
        CupertinoPrimaryButton(text = str(R.string.k_t_continue), onClick = { onDone(minutes) }, modifier = Modifier.fillMaxWidth())
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HoursDetails(kind: ChildLockKind, app: InstalledApp?, onDone: (TimeWindow, FocusName) -> Unit) {
    val quiet = kind == ChildLockKind.QUIET_TIME
    var name by remember { mutableStateOf(FocusName.BEDTIME) }
    var start by remember { mutableIntStateOf(if (quiet) 21 * 60 else 16 * 60) }
    var end by remember { mutableIntStateOf(if (quiet) 7 * 60 else 18 * 60) }
    var days by remember { mutableStateOf(setOf(1, 2, 3, 4, 5, 6, 7)) }
    var picking by remember { mutableStateOf<Boolean?>(null) } // true = start, false = end
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Spacing.lg).padding(bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        AppHeader(app)
        if (quiet) {
            SectionHeader(text = str(R.string.kx_show_it_as), modifier = Modifier.padding(start = Spacing.md))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                listOf(
                    FocusName.BEDTIME to str(R.string.k_bedtime),
                    FocusName.SCHOOL to str(R.string.k_school),
                    FocusName.QUIET to str(R.string.kx_quiet_time),
                ).forEach { (n, label) -> Chip(label, selected = n == name) { name = n } }
            }
        }
        SectionHeader(
            text = when (kind) {
                ChildLockKind.QUIET_TIME -> str(R.string.kx_apps_pause)
                ChildLockKind.APP_ALLOWED_HOURS -> str(R.string.kx_open_only)
                else -> str(R.string.kx_blocked)
            },
            modifier = Modifier.padding(start = Spacing.md),
        )
        CupertinoCard {
            CupertinoListRow(
                title = str(R.string.kx_from),
                trailing = { Text(LockWords.clock(start), color = AppTheme.colors.accent) },
                onClick = { picking = true },
            )
            CupertinoListRow(
                title = str(R.string.kx_until),
                showDivider = false,
                trailing = { Text(LockWords.clock(end), color = AppTheme.colors.accent) },
                onClick = { picking = false },
            )
        }
        SectionHeader(text = str(R.string.kx_days), modifier = Modifier.padding(start = Spacing.md))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            DAY_SHORT_NAMES.drop(1).forEachIndexed { i, name ->
                val d = i + 1
                Chip(name, selected = d in days) { days = if (d in days) days - d else days + d }
            }
        }
        if (quiet) {
            Text(
                str(R.string.kx_calls_and_essentials_keep_working),
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.colors.secondaryLabel,
            )
        }
        CupertinoPrimaryButton(
            text = str(R.string.k_t_continue),
            enabled = days.isNotEmpty() && start != end,
            onClick = { onDone(hoursWindow(start, end, days), name) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
    picking?.let { isStart ->
        TimeDialog(initialMinute = if (isStart) start else end, onDismiss = { picking = null }) { m ->
            if (isStart) start = m else end = m
            picking = null
        }
    }
}

@Composable
internal fun ProtectionDetails(p: ProtectionSettings, locks: List<ChildLock>, onPick: (ProtectionLock) -> Unit) {
    val choices = protectionChoices(p, locks)
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Spacing.lg).padding(bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        SectionHeader(text = str(R.string.k_turn_on), modifier = Modifier.padding(start = Spacing.md))
        CupertinoCard {
            choices.forEachIndexed { i, c ->
                val (title, detail) = LockWords.describe(ChildLock(kind = ChildLockKind.PROTECTION, protection = c))
                CupertinoListRow(title = title, subtitle = detail, showDivider = i < choices.lastIndex, onClick = { onPick(c) })
            }
        }
    }
}

@Composable
internal fun SuperviseDetails(app: InstalledApp?, onDone: (Int) -> Unit) {
    var seconds by remember { mutableIntStateOf(60) }
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Spacing.lg).padding(bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        AppHeader(app)
        SectionHeader(text = str(R.string.kx_screenshots_while_its_used), modifier = Modifier.padding(start = Spacing.md))
        CupertinoCard {
            ChildLocks.WATCH_OPTIONS.forEachIndexed { i, s ->
                CupertinoListRow(
                    title = LockWords.watch(s).replaceFirstChar { it.uppercase() },
                    showDivider = i < ChildLocks.WATCH_OPTIONS.lastIndex,
                    onClick = { seconds = s },
                    trailing = {
                        if (s == seconds) {
                            Icon(Icons.Filled.Check, contentDescription = str(R.string.kx_chosen), tint = AppTheme.colors.accent)
                        }
                    },
                )
            }
        }
        Text(
            str(R.string.kx_your_parent_sees_a_screenshot_random),
            style = MaterialTheme.typography.bodySmall,
            color = AppTheme.colors.secondaryLabel,
        )
        CupertinoPrimaryButton(text = str(R.string.k_t_continue), onClick = { onDone(seconds) }, modifier = Modifier.fillMaxWidth())
    }
}

/** "Check pictures": how readily a picture counts, and how long the app then stays closed. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PictureDetails(app: InstalledApp?, onDone: (level: Int, holdMinutes: Int) -> Unit) {
    var level by remember { mutableIntStateOf(PictureCheck.EXPLICIT) }
    var minutes by remember { mutableIntStateOf(PictureCheck.DEFAULT_HOLD) }
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Spacing.lg).padding(bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        AppHeader(app)
        SectionHeader(text = str(R.string.kx_close_the_app_on), modifier = Modifier.padding(start = Spacing.md))
        CupertinoCard {
            PictureCheck.LEVELS.forEachIndexed { i, (value, _) ->
                CupertinoListRow(
                    title = LockWords.level(value).first,
                    subtitle = LockWords.level(value).second,
                    showDivider = i < PictureCheck.LEVELS.lastIndex,
                    onClick = { level = value },
                    trailing = {
                        if (value == level) {
                            Icon(Icons.Filled.Check, contentDescription = str(R.string.kx_chosen), tint = AppTheme.colors.accent)
                        }
                    },
                )
            }
        }
        SectionHeader(text = str(R.string.kx_keep_it_closed_for), modifier = Modifier.padding(start = Spacing.md))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            PictureCheck.HOLD_OPTIONS.forEach { m ->
                Chip(text = LockWords.minutes(m), selected = m == minutes, onClick = { minutes = m })
            }
        }
        Text(
            str(R.string.kx_okiddo_kids_checks_the_screen),
            style = MaterialTheme.typography.bodySmall,
            color = AppTheme.colors.secondaryLabel,
        )
        CupertinoPrimaryButton(text = str(R.string.k_t_continue), onClick = { onDone(level, minutes) }, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
internal fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) AppTheme.colors.accentFill else AppTheme.colors.card)
            .clickable(onClick = onClick)
            .padding(horizontal = Spacing.md, vertical = Spacing.sm),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (selected) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = AppTheme.colors.onAccent, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
            }
            Text(
                text,
                color = if (selected) AppTheme.colors.onAccent else MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TimeDialog(initialMinute: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    val state = rememberTimePickerState(initialHour = (initialMinute / 60) % 24, initialMinute = initialMinute % 60, is24Hour = false)
    AppDialog(
        onDismiss = onDismiss,
        title = str(R.string.kx_pick_a_time),
        confirmText = str(R.string.kx_ok),
        onConfirm = { onConfirm(state.hour * 60 + state.minute) },
        dismissText = str(R.string.k_cancel),
    ) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { TimePicker(state = state) }
    }
}
