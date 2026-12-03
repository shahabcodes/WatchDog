package com.shahaabapps.shield.feature.rules

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.GetApp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.model.ChildLock
import com.shahaabapps.core.model.ChildLockKind
import com.shahaabapps.core.model.ChildLocks
import com.shahaabapps.core.model.InstalledApp
import com.shahaabapps.core.model.MultiWindowBlock
import com.shahaabapps.core.model.ProtectionLock
import com.shahaabapps.core.model.ProtectionSettings
import com.shahaabapps.core.model.TimeWindow
import com.shahaabapps.core.ui.components.AppDialog
import com.shahaabapps.core.ui.components.AppIcon
import com.shahaabapps.core.ui.components.ConfirmDialog
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.CupertinoListRow
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.components.CupertinoTextField
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.components.SectionHeader
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing

/**
 * "Added on this phone", for the top of the Rules screen: what was added here,
 * that only a parent can remove it, and the way to add more.
 */
@Composable
fun AddedOnPhoneSection(state: PhoneLocksState, onAdd: () -> Unit) {
    SectionHeader(text = "Added on this phone", modifier = Modifier.padding(start = Spacing.md))
    CupertinoCard {
        state.locks.forEach { lock ->
            val (title, detail) = ChildLocks.describe(lock)
            CupertinoListRow(
                title = title,
                subtitle = detail,
                leadingIcon = iconFor(lock.kind),
                trailing = { Icon(Icons.Filled.Lock, contentDescription = "Only your parent can remove it", tint = AppTheme.colors.secondaryLabel) },
            )
        }
        CupertinoListRow(
            title = "Add a restriction",
            subtitle = if (state.supervised) null else "Link a parent first: only they can remove it",
            leadingIcon = Icons.Filled.Add,
            showDivider = false,
            onClick = if (state.supervised) onAdd else null,
        )
    }
    Text(
        "You can add limits to this phone yourself. They can't be undone here: only your parent can remove them, in Watch Dog.",
        style = MaterialTheme.typography.bodySmall,
        color = AppTheme.colors.secondaryLabel,
        modifier = Modifier.padding(horizontal = Spacing.md),
    )
}

private enum class Step { KIND, APP, DETAILS }

/**
 * Adds a restriction to this phone: pick what, then the app and the details,
 * then confirm (it can't be taken back here).
 */
@Composable
fun AddRestrictionScreen(onBack: () -> Unit, viewModel: PhoneLocksViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val saving by viewModel.saving.collectAsStateWithLifecycle()
    var kind by remember { mutableStateOf<ChildLockKind?>(null) }
    var step by remember { mutableStateOf(Step.KIND) }
    var app by remember { mutableStateOf<InstalledApp?>(null) }
    var pending by remember { mutableStateOf<ChildLock?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val back: () -> Unit = {
        when (step) {
            Step.KIND -> onBack()
            Step.APP -> step = Step.KIND
            Step.DETAILS -> step = if (kind.needsApp()) Step.APP else Step.KIND
        }
    }
    BackHandler(onBack = back)

    fun choose(k: ChildLockKind) {
        kind = k
        app = null
        if (k == ChildLockKind.INSTALL_ALL) {
            pending = ChildLock(kind = k)
            return
        }
        step = if (k.needsApp()) Step.APP else Step.DETAILS
    }

    fun pickApp(a: InstalledApp) {
        app = a
        val k = kind ?: return
        val lock = ChildLock(kind = k, packageName = a.packageName, appLabel = a.label.ifBlank { a.packageName })
        if (k == ChildLockKind.APP_BLOCK || k == ChildLockKind.INSTALL_BLOCK) pending = lock else step = Step.DETAILS
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.colors.groupedBackground)
            .navigationBarsPadding(),
    ) {
        GuardianHeader(title = "Add a restriction", onBack = back)
        when (step) {
            Step.KIND -> KindList(state.protection, state.locks, ::choose)
            Step.APP -> AppPicker(state.apps, ::pickApp)
            Step.DETAILS -> when (val k = kind) {
                ChildLockKind.APP_LIMIT -> LimitDetails(app) { minutes ->
                    pending = ChildLock(kind = k, packageName = app?.packageName.orEmpty(), appLabel = app?.label.orEmpty(), dailyLimitMinutes = minutes)
                }
                ChildLockKind.APP_HOURS, ChildLockKind.APP_ALLOWED_HOURS, ChildLockKind.QUIET_TIME -> HoursDetails(k, app) { window, name ->
                    pending = ChildLock(
                        kind = k,
                        packageName = app?.packageName.orEmpty(),
                        appLabel = app?.label.orEmpty(),
                        window = window,
                        focusName = name,
                    )
                }
                ChildLockKind.APP_SUPERVISE -> SuperviseDetails(app) { seconds ->
                    pending = ChildLock(kind = k, packageName = app?.packageName.orEmpty(), appLabel = app?.label.orEmpty(), watchEverySeconds = seconds)
                }
                ChildLockKind.PROTECTION -> ProtectionDetails(state.protection, state.locks) { p ->
                    pending = ChildLock(kind = k, protection = p)
                }
                else -> Unit
            }
        }
    }

    pending?.let { lock ->
        val (title, detail) = ChildLocks.describe(lock)
        ConfirmDialog(
            title = "$title?",
            message = "$detail.\n\nYou can't undo this on this phone. Only your parent can remove it, in Watch Dog.",
            confirmText = if (saving) "Adding…" else "Add it",
            destructive = false,
            onDismiss = { if (!saving) pending = null },
            onConfirm = {
                viewModel.add(lock) { problem ->
                    pending = null
                    if (problem == null) onBack() else error = problem
                }
            },
        )
    }
    error?.let { msg ->
        AppDialog(onDismiss = { error = null }, title = "Not added", confirmText = "OK", onConfirm = { error = null }, dismissText = null) {
            Text(msg, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

private fun ChildLockKind?.needsApp() =
    this != null && this != ChildLockKind.QUIET_TIME && this != ChildLockKind.PROTECTION && this != ChildLockKind.INSTALL_ALL

private fun iconFor(kind: ChildLockKind): ImageVector = when (kind) {
    ChildLockKind.APP_BLOCK -> Icons.Filled.Block
    ChildLockKind.APP_LIMIT -> Icons.Filled.Timer
    ChildLockKind.APP_HOURS, ChildLockKind.APP_ALLOWED_HOURS -> Icons.Filled.Schedule
    ChildLockKind.APP_SUPERVISE -> Icons.Filled.Visibility
    ChildLockKind.QUIET_TIME -> Icons.Filled.Bedtime
    ChildLockKind.INSTALL_BLOCK, ChildLockKind.INSTALL_ALL -> Icons.Filled.GetApp
    ChildLockKind.PROTECTION -> Icons.Filled.Shield
}

@Composable
private fun KindList(protection: ProtectionSettings, locks: List<ChildLock>, onChoose: (ChildLockKind) -> Unit) {
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Spacing.lg).padding(bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        val groups = listOf(
            "Apps" to listOf(
                Triple(ChildLockKind.APP_BLOCK, "Block an app", "It won't open at all"),
                Triple(ChildLockKind.APP_LIMIT, "Limit an app", "A set amount of time each day"),
                Triple(ChildLockKind.APP_HOURS, "Block an app at set hours", "For example during homework"),
                Triple(ChildLockKind.APP_ALLOWED_HOURS, "Allow an app only at set hours", "Closed the rest of the day"),
                Triple(ChildLockKind.APP_SUPERVISE, "Supervise an app", "Your parent sees screenshots while you use it"),
            ),
            "Focus times" to listOf(
                Triple(ChildLockKind.QUIET_TIME, "Add a focus time", "Bedtime, School or quiet time: all apps pause, except calls"),
            ),
            "App installs" to listOf(
                Triple(ChildLockKind.INSTALL_ALL, "Stop new apps from outside the Play Store", "No app can be installed or updated from anywhere else"),
                Triple(ChildLockKind.INSTALL_BLOCK, "Block installing one app", "From outside the Play Store, updates included"),
            ).filter { it.first != ChildLockKind.INSTALL_ALL || locks.none { l -> l.kind == ChildLockKind.INSTALL_ALL } },
            "Protection" to listOf(
                Triple(ChildLockKind.PROTECTION, "Turn on a protection", "Uninstall, Settings, pop-ups or new apps"),
            ).filter { protectionChoices(protection, locks).isNotEmpty() },
        ).filter { it.second.isNotEmpty() }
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
private fun AppPicker(apps: List<InstalledApp>, onPick: (InstalledApp) -> Unit) {
    var query by remember { mutableStateOf("") }
    val shown = apps.filter {
        query.isBlank() || it.label.contains(query.trim(), ignoreCase = true) || it.packageName.contains(query.trim(), ignoreCase = true)
    }
    Column(modifier = Modifier.padding(horizontal = Spacing.lg)) {
        CupertinoTextField(value = query, onValueChange = { query = it }, placeholder = "Search apps", modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.size(Spacing.sm))
        Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(bottom = Spacing.xl)) {
            if (shown.isEmpty()) {
                Text(
                    if (apps.isEmpty()) "Your apps haven't loaded yet." else "No app matches.",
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
                            modifier = Modifier.fillMaxWidth().clickable { onPick(a) }.padding(horizontal = Spacing.md, vertical = Spacing.sm),
                        ) {
                            AppIcon(base64 = a.icon, label = label, size = 36.dp)
                            Spacer(Modifier.width(Spacing.md))
                            Column(Modifier.weight(1f)) {
                                Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                Text(a.packageName, style = MaterialTheme.typography.bodySmall, color = AppTheme.colors.secondaryLabel)
                            }
                        }
                        if (i < shown.lastIndex) {
                            androidx.compose.material3.HorizontalDivider(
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
private fun AppHeader(app: InstalledApp?) {
    app ?: return
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = Spacing.sm)) {
        AppIcon(base64 = app.icon, label = app.label, size = 40.dp)
        Spacer(Modifier.width(Spacing.md))
        Text(app.label.ifBlank { app.packageName }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LimitDetails(app: InstalledApp?, onDone: (Int) -> Unit) {
    var minutes by remember { mutableStateOf(60) }
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Spacing.lg).padding(bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        AppHeader(app)
        SectionHeader(text = "Time a day", modifier = Modifier.padding(start = Spacing.md))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            listOf(15, 30, 45, 60, 90, 120, 180).forEach { m ->
                Chip(ChildLocks.minutesLabel(m), selected = m == minutes) { minutes = m }
            }
        }
        Text(
            "If your parent set a shorter limit, theirs still counts.",
            style = MaterialTheme.typography.bodySmall,
            color = AppTheme.colors.secondaryLabel,
        )
        CupertinoPrimaryButton(text = "Continue", onClick = { onDone(minutes) }, modifier = Modifier.fillMaxWidth())
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HoursDetails(kind: ChildLockKind, app: InstalledApp?, onDone: (TimeWindow, com.shahaabapps.core.model.FocusName) -> Unit) {
    val quiet = kind == ChildLockKind.QUIET_TIME
    var name by remember { mutableStateOf(com.shahaabapps.core.model.FocusName.BEDTIME) }
    var start by remember { mutableStateOf(if (quiet) 21 * 60 else 16 * 60) }
    var end by remember { mutableStateOf(if (quiet) 7 * 60 else 18 * 60) }
    var days by remember { mutableStateOf(setOf(1, 2, 3, 4, 5, 6, 7)) }
    var picking by remember { mutableStateOf<Boolean?>(null) } // true = start, false = end
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Spacing.lg).padding(bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        AppHeader(app)
        if (quiet) {
            SectionHeader(text = "Show it as", modifier = Modifier.padding(start = Spacing.md))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                listOf(
                    com.shahaabapps.core.model.FocusName.BEDTIME to "Bedtime",
                    com.shahaabapps.core.model.FocusName.SCHOOL to "School",
                    com.shahaabapps.core.model.FocusName.QUIET to "Quiet time",
                ).forEach { (n, label) -> Chip(label, selected = n == name) { name = n } }
            }
        }
        SectionHeader(
            text = when (kind) {
                ChildLockKind.QUIET_TIME -> "Apps pause"
                ChildLockKind.APP_ALLOWED_HOURS -> "Open only"
                else -> "Blocked"
            },
            modifier = Modifier.padding(start = Spacing.md),
        )
        CupertinoCard {
            CupertinoListRow(title = "From", trailing = { Text(ChildLocks.clock(start), color = AppTheme.colors.accent) }, onClick = { picking = true })
            CupertinoListRow(title = "Until", showDivider = false, trailing = { Text(ChildLocks.clock(end), color = AppTheme.colors.accent) }, onClick = { picking = false })
        }
        SectionHeader(text = "Days", modifier = Modifier.padding(start = Spacing.md))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEachIndexed { i, name ->
                val d = i + 1
                Chip(name, selected = d in days) { days = if (d in days) days - d else days + d }
            }
        }
        if (quiet) {
            Text(
                "Calls and the phone's essentials keep working. Your parent's Bedtime and School still apply too.",
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.colors.secondaryLabel,
            )
        }
        CupertinoPrimaryButton(
            text = "Continue",
            enabled = days.isNotEmpty() && start != end,
            onClick = { onDone(TimeWindow(startMinuteOfDay = start, endMinuteOfDay = if (end == 0) 1440 else end, daysOfWeek = days), name) },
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

/** Protection switches that aren't on yet. */
private fun protectionChoices(p: ProtectionSettings, locks: List<ChildLock>): List<ProtectionLock> {
    val added = locks.filter { it.kind == ChildLockKind.PROTECTION }.map { it.protection }.toSet()
    return ProtectionLock.entries.filter { it !in added }.filter {
        when (it) {
            ProtectionLock.PREVENT_UNINSTALL -> !p.uninstallBlocked
            ProtectionLock.LOCK_SETTINGS -> !p.lockSettings
            ProtectionLock.BLOCK_POPUPS -> p.multiWindowBlock != MultiWindowBlock.ALWAYS
            ProtectionLock.BLOCK_POPUPS_FOCUS -> p.multiWindowBlock == MultiWindowBlock.OFF
            ProtectionLock.BLOCK_NEW_APPS -> !(p.blockNewApps && p.newAppsBlocked)
            ProtectionLock.SUPERVISE_NEW_APPS -> !p.blockNewApps
        }
    }
}

@Composable
private fun ProtectionDetails(p: ProtectionSettings, locks: List<ChildLock>, onPick: (ProtectionLock) -> Unit) {
    val choices = protectionChoices(p, locks)
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Spacing.lg).padding(bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        SectionHeader(text = "Turn on", modifier = Modifier.padding(start = Spacing.md))
        CupertinoCard {
            choices.forEachIndexed { i, c ->
                val (title, detail) = ChildLocks.describe(ChildLock(kind = ChildLockKind.PROTECTION, protection = c))
                CupertinoListRow(title = title, subtitle = detail, showDivider = i < choices.lastIndex, onClick = { onPick(c) })
            }
        }
    }
}

@Composable
private fun SuperviseDetails(app: InstalledApp?, onDone: (Int) -> Unit) {
    var seconds by remember { mutableStateOf(60) }
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Spacing.lg).padding(bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        AppHeader(app)
        SectionHeader(text = "Screenshots while it's used", modifier = Modifier.padding(start = Spacing.md))
        CupertinoCard {
            ChildLocks.WATCH_OPTIONS.forEachIndexed { i, s ->
                CupertinoListRow(
                    title = ChildLocks.watchLabel(s).replaceFirstChar { it.uppercase() },
                    showDivider = i < ChildLocks.WATCH_OPTIONS.lastIndex,
                    onClick = { seconds = s },
                    trailing = { if (s == seconds) Icon(Icons.Filled.Check, contentDescription = "Chosen", tint = AppTheme.colors.accent) },
                )
            }
        }
        Text(
            "Your parent sees a screenshot taken at a random moment in each interval. If they already supervise it more often, theirs counts.",
            style = MaterialTheme.typography.bodySmall,
            color = AppTheme.colors.secondaryLabel,
        )
        CupertinoPrimaryButton(text = "Continue", onClick = { onDone(seconds) }, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) AppTheme.colors.accent else AppTheme.colors.card)
            .clickable(onClick = onClick)
            .padding(horizontal = Spacing.md, vertical = Spacing.sm),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (selected) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
            }
            Text(text, color = if (selected) androidx.compose.ui.graphics.Color.White else MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(initialMinute: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    val state = rememberTimePickerState(initialHour = (initialMinute / 60) % 24, initialMinute = initialMinute % 60, is24Hour = false)
    AppDialog(
        onDismiss = onDismiss,
        title = "Pick a time",
        confirmText = "OK",
        onConfirm = { onConfirm(state.hour * 60 + state.minute) },
        dismissText = "Cancel",
    ) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { TimePicker(state = state) }
    }
}
