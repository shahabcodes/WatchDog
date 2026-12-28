package com.shahaabapps.watchdog.feature.usage

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R

/**
 * Times: "Only allow during" or "Block during", then a From – Until for each time
 * ("Add times" for another). Nothing is saved until Done, so a half-set time never
 * reaches the phone; closing the box any other way leaves the times as they were.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TimesBox(
    appLabel: String,
    windows: List<Pair<Int, Int>>,
    blocks: Boolean,
    onDone: (windows: List<Pair<Int, Int>>, blocks: Boolean) -> Unit,
    onHelp: () -> Unit,
    onDismiss: () -> Unit,
) {
    var times by remember { mutableStateOf(windows) }
    var blocking by remember { mutableStateOf(blocks) }
    // The window and edge (start or end) whose time is being picked.
    var picking by remember { mutableStateOf<Pair<Int, Boolean>?>(null) }

    RuleBox(
        title = str(R.string.p_times),
        onDismiss = onDismiss,
        onHelp = onHelp,
        trailing = { Text(str(R.string.p_every_day), style = MaterialTheme.typography.bodySmall, color = AppTheme.colors.secondaryLabel) },
    ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.selectableGroup()) {
            RuleChip(
                selected = !blocking,
                onClick = { blocking = false },
                label = str(R.string.p_only_allow_during),
                modifier = Modifier.semantics { role = Role.RadioButton },
            )
            RuleChip(
                selected = blocking,
                onClick = { blocking = true },
                label = str(R.string.p_block_during),
                modifier = Modifier.semantics { role = Role.RadioButton },
            )
        }
        Text(
            timesLine(appLabel, blocking, times.isEmpty()),
            style = MaterialTheme.typography.bodySmall,
            color = AppTheme.colors.secondaryLabel,
        )
        times.forEachIndexed { index, window ->
            TimeWindowRow(
                window = window,
                onPick = { isStart -> picking = index to isStart },
                onRemove = { times = times.filterIndexed { i, _ -> i != index } },
            )
        }
        TextButton(onClick = { times = times + NEW_WINDOW }, modifier = Modifier.heightIn(min = 48.dp)) {
            Icon(Icons.Filled.Add, contentDescription = null, tint = AppTheme.colors.accent)
            Text(
                str(R.string.p_add_times),
                color = AppTheme.colors.accent,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 6.dp),
            )
        }
        // An empty time (from and until the same) is never saved.
        CupertinoPrimaryButton(text = str(R.string.p_done), onClick = { onDone(times.filter { it.first != it.second }, blocking) })
    }

    picking?.let { (index, isStart) ->
        val initial = if (isStart) times[index].first else times[index].second
        TimePickerSheet(initialMinutes = initial, onDismiss = { picking = null }) { picked ->
            times = withWindowEdge(times, index, isStart, picked)
            picking = null
        }
    }
}

/** The one line under the mode: what the times do, in the mode picked. */
internal fun timesLine(appLabel: String, blocks: Boolean, empty: Boolean): String {
    val app = appLabel.ifBlank { str(R.string.p_the_app) }
    return when {
        blocks && empty -> str(R.string.p_x_is_off_during_the_times_you_add, app)
        blocks -> str(R.string.p_x_is_off_during_these_times, app)
        empty -> str(R.string.p_no_times_x_is_allowed_all_day, app)
        else -> str(R.string.p_x_works_only_during_these_times, app)
    }
}

/** "From 9:00 PM · Until 7:00 AM ×": tap a time to change it. */
@Composable
private fun TimeWindowRow(window: Pair<Int, Int>, onPick: (isStart: Boolean) -> Unit, onRemove: () -> Unit) {
    val from = formatMinutes(window.first)
    val until = formatMinutes(window.second)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        TimeBox(label = str(R.string.p_from), time = from, onClick = { onPick(true) }, modifier = Modifier.weight(1f))
        TimeBox(label = str(R.string.p_until), time = until, onClick = { onPick(false) }, modifier = Modifier.weight(1f))
        IconButton(onClick = onRemove) {
            Icon(Icons.Filled.Close, contentDescription = str(R.string.p_remove_x_to_x, from, until), tint = AppTheme.colors.secondaryLabel)
        }
    }
}

@Composable
private fun TimeBox(label: String, time: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = AppTheme.colors.groupedBackground,
        border = BorderStroke(1.dp, AppTheme.colors.cardBorder),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick)
                .heightIn(min = 48.dp)
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .clearAndSetSemantics { contentDescription = str(R.string.p_x_x_change, label, time) },
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = AppTheme.colors.secondaryLabel)
            Text(time, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = AppTheme.colors.accent)
        }
    }
}
