package com.shahaabapps.watchdog.feature.usage

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.model.AppRule
import com.shahaabapps.core.model.InstalledApp
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.core.model.TimeWindow
import com.shahaabapps.core.ui.components.AppIcon
import com.shahaabapps.core.ui.components.ConfirmDialog
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.CupertinoListRow
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.components.CupertinoTextButton
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.tourTarget

/** The rules sheet for one app: access, screenshots, daily limit and set times. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun RuleEditor(
    app: InstalledApp,
    rule: AppRule?,
    /** Today's use, shown under the name so the limit can be set against it. */
    minutesToday: Int,
    /** "Emma's phone": whose phone the rule goes to. */
    childPhone: String,
    /** Just installed and awaiting review: supervised until a rule is saved. */
    newApp: Boolean,
    /** Awaiting review and held blocked (the parent's new-apps choice). */
    newAppBlocked: Boolean = false,
    /** The child asked to remove this app's hours (shown as a banner with Remove / Keep). */
    hoursAsk: TimeRequest? = null,
    onLiftHours: (TimeRequest) -> Unit = {},
    onKeepHours: (TimeRequest) -> Unit = {},
    onSave: (
        dailyLimitMinutes: Int?,
        blocked: Boolean,
        schedule: List<TimeWindow>,
        watchEverySeconds: Int,
        scheduleBlocks: Boolean,
    ) -> Unit,
    onRemove: () -> Unit,
    onViewShots: () -> Unit,
) {
    var access by remember { mutableStateOf(initialAccess(rule, newApp, newAppBlocked)) }
    val blocked = access == Access.BLOCKED
    var watchEvery by remember { mutableIntStateOf(initialWatchEvery(rule)) }
    var limit by remember { mutableStateOf(rule?.dailyLimitMinutes) }
    var windows by remember {
        mutableStateOf<List<Pair<Int, Int>>>(
            rule?.schedule?.map { it.startMinuteOfDay to it.endMinuteOfDay } ?: emptyList(),
        )
    }
    var scheduleBlocks by remember { mutableStateOf(rule?.scheduleBlocks == true) }
    var editing by remember { mutableStateOf<Pair<Int, Boolean>?>(null) }
    var confirmRemove by remember { mutableStateOf(false) }
    var customLimit by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.lg)
            .padding(bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        // "YouTube on Emma's phone": rules are per child, so the header says whose.
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.semantics(mergeDescendants = true) { heading() }) {
            AppIcon(base64 = app.icon, label = app.label, size = 44.dp, modifier = Modifier.padding(end = Spacing.md))
            Column {
                Text(app.label.ifBlank { app.packageName }, style = MaterialTheme.typography.headlineMedium)
                Text(
                    "on $childPhone",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = AppTheme.colors.accent,
                )
                Text(
                    usedTodayLabel(minutesToday),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppTheme.colors.secondaryLabel,
                )
            }
        }

        if (hoursAsk != null) {
            HoursAskBanner(
                hours = hoursText(windows),
                blocks = scheduleBlocks,
                onRemove = { onLiftHours(hoursAsk) },
                onKeep = { onKeepHours(hoursAsk) },
            )
        }

        CupertinoCard(modifier = Modifier.tourTarget("rule.block").selectableGroup()) {
            Column {
                ACCESS_OPTIONS.forEachIndexed { index, (option, title, subtitle) ->
                    CupertinoListRow(
                        title = title,
                        subtitle = subtitle,
                        showDivider = index < ACCESS_OPTIONS.lastIndex,
                        // Read out as a radio choice with its selected state.
                        modifier = Modifier.semantics {
                            selected = option == access
                            role = Role.RadioButton
                        },
                        onClick = { access = option },
                        trailing = {
                            if (option == access) {
                                Icon(Icons.Filled.Check, contentDescription = null, tint = AppTheme.colors.accent)
                            }
                        },
                    )
                }
            }
        }

        if (access == Access.WATCHED) {
            Text("Screenshots", style = MaterialTheme.typography.titleMedium)
            Text(
                "Taken only while the app is on screen: one at a random moment in each period you pick.",
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.colors.secondaryLabel,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                WATCH_OPTIONS.forEach { (seconds, label) ->
                    FilterChip(
                        selected = watchEvery == seconds,
                        onClick = { watchEvery = seconds },
                        label = { Text(label) },
                        modifier = Modifier.padding(vertical = 2.dp),
                    )
                }
            }
            if (rule?.watched == true) {
                CupertinoCard {
                    CupertinoListRow(
                        title = "View screenshots",
                        leadingIcon = Icons.Filled.Visibility,
                        showDivider = false,
                        onClick = onViewShots,
                    )
                }
            }
        }

        if (!blocked) {
            Text("Daily limit", style = MaterialTheme.typography.titleMedium)
            // One scrolling row (no lone chip wrapping onto a second line), plus Custom.
            val isCustom = isCustomLimit(limit)
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).tourTarget("rule.limit"),
            ) {
                LIMIT_OPTIONS.forEach { option ->
                    FilterChip(
                        selected = limit == option,
                        onClick = { limit = option },
                        label = { Text(limitLabel(option)) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
                FilterChip(
                    selected = isCustom,
                    onClick = { customLimit = true },
                    label = { Text(if (isCustom) limitLabel(limit) else "Custom…") },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }

            Text("Times", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.selectableGroup()) {
                FilterChip(
                    selected = !scheduleBlocks,
                    onClick = { scheduleBlocks = false },
                    label = { Text("Only allow during") },
                    modifier = Modifier.heightIn(min = 48.dp).semantics { role = Role.RadioButton },
                )
                FilterChip(
                    selected = scheduleBlocks,
                    onClick = { scheduleBlocks = true },
                    label = { Text("Block during") },
                    modifier = Modifier.heightIn(min = 48.dp).semantics { role = Role.RadioButton },
                )
            }
            Text(
                if (scheduleBlocks) {
                    "Off during these times, usable the rest of the day. Times can cross midnight."
                } else {
                    "Usable only during these times. Leave empty to allow all day. Times can cross midnight."
                },
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.colors.secondaryLabel,
            )
            CupertinoCard(modifier = Modifier.tourTarget("rule.hours")) {
                Column {
                    windows.forEachIndexed { i, window ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        ) {
                            TextButton(
                                onClick = { editing = i to true },
                                modifier = Modifier.heightIn(min = 48.dp)
                                    .semantics { contentDescription = "From ${formatMinutes(window.first)}. Change" },
                            ) {
                                Text(
                                    formatMinutes(window.first),
                                    color = AppTheme.colors.accent,
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                            }
                            Text("–", color = AppTheme.colors.secondaryLabel)
                            TextButton(
                                onClick = { editing = i to false },
                                modifier = Modifier.heightIn(min = 48.dp)
                                    .semantics { contentDescription = "Until ${formatMinutes(window.second)}. Change" },
                            ) {
                                Text(
                                    formatMinutes(window.second),
                                    color = AppTheme.colors.accent,
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            IconButton(onClick = { windows = windows.filterIndexed { idx, _ -> idx != i } }) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = "Remove ${formatMinutes(window.first)} to ${formatMinutes(window.second)}",
                                    tint = AppTheme.colors.secondaryLabel,
                                )
                            }
                        }
                    }
                    CupertinoListRow(
                        title = "Add times",
                        leadingIcon = Icons.Filled.Add,
                        showDivider = false,
                        onClick = { windows = windows + NEW_WINDOW },
                    )
                }
            }
        }

        CupertinoPrimaryButton(
            text = "Save",
            onClick = {
                // Keep the limit + allowed-hours even when "Block completely" is on,
                // so toggling the block off later restores them (enforcement ignores
                // them while blocked — RuleEvaluator short-circuits on `blocked`).
                onSave(limit, blocked, scheduleOf(windows), if (access == Access.WATCHED) watchEvery else 0, scheduleBlocks)
            },
            modifier = Modifier.tourTarget("rule.save"),
        )
        if (rule != null) {
            CupertinoTextButton(text = "Remove rule", onClick = { confirmRemove = true }, destructive = true)
        }
    }

    if (customLimit) {
        CustomLimitDialog(
            initialMinutes = limit ?: 45,
            onDismiss = { customLimit = false },
            onConfirm = { limit = it; customLimit = false },
        )
    }

    if (confirmRemove) {
        ConfirmDialog(
            title = "Remove rule?",
            message = "This clears the limit and schedule for ${app.label.ifBlank { "this app" }}.",
            confirmText = "Remove",
            onConfirm = { confirmRemove = false; onRemove() },
            onDismiss = { confirmRemove = false },
        )
    }

    val editingWindow = editing
    if (editingWindow != null) {
        val (index, isStart) = editingWindow
        val initial = if (isStart) windows[index].first else windows[index].second
        TimePickerSheet(initialMinutes = initial, onDismiss = { editing = null }) { picked ->
            windows = withWindowEdge(windows, index, isStart, picked)
            editing = null
        }
    }
}
