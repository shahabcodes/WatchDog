package com.shahaabapps.watchdog.feature.usage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.shahaabapps.core.ui.components.AppDialog
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.components.CupertinoTextButton
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TimePickerSheet(initialMinutes: Int, onDismiss: () -> Unit, onConfirm: (minutes: Int) -> Unit) {
    val state = rememberTimePickerState(initialHour = initialMinutes / 60, initialMinute = initialMinutes % 60, is24Hour = false)
    AppDialog(
        onDismiss = onDismiss,
        title = str(R.string.p_pick_a_time),
        confirmText = "OK",
        onConfirm = { onConfirm(state.hour * 60 + state.minute) },
        dismissText = str(R.string.p_cancel),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            TimePicker(state = state)
        }
    }
}

/** A daily limit that isn't one of the preset chips, in 5-minute steps. */
@Composable
internal fun CustomLimitDialog(initialMinutes: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    var minutes by remember { mutableFloatStateOf(initialMinutes.coerceIn(5, 600).toFloat()) }
    AppDialog(
        onDismiss = onDismiss,
        title = str(R.string.p_daily_limit),
        confirmText = str(R.string.p_set),
        onConfirm = { onConfirm(minutes.toInt()) },
        dismissText = str(R.string.p_cancel),
    ) {
        Text(
            str(R.string.pa_x_a_day, formatDuration(minutes.toInt())),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        Slider(
            value = minutes,
            onValueChange = { minutes = (it / 5f).roundToInt() * 5f },
            valueRange = 5f..600f,
            modifier = Modifier.semantics { stateDescription = str(R.string.pa_x_a_day, formatDuration(minutes.toInt())) },
        )
    }
}

/** The set hours the child added in Shield, which run beside the parent's own, with their Remove. */
@Composable
internal fun PhoneHoursBanner(hours: String, onRemove: () -> Unit) {
    CupertinoCard {
        Column(
            modifier = Modifier.padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Schedule, contentDescription = null, tint = AppTheme.colors.accent)
                Spacer(Modifier.width(Spacing.sm))
                Text(str(R.string.p_hours_added_on_the_phone), style = MaterialTheme.typography.titleMedium)
            }
            Text(
                str(R.string.p_x_added_in_okiddo_kids_they_apply, hours.replaceFirstChar { it.uppercase() }),
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.colors.secondaryLabel,
            )
            CupertinoTextButton(text = str(R.string.p_remove_these_hours), onClick = onRemove)
        }
    }
}

/** "Your child asked to remove these hours": Remove (approves) or Keep (declines). */
@Composable
internal fun HoursAskBanner(hours: String, blocks: Boolean, onRemove: () -> Unit, onKeep: () -> Unit, phone: String = "") {
    CupertinoCard {
        Column(
            modifier = Modifier.padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Schedule, contentDescription = null, tint = AppTheme.colors.accent)
                Spacer(Modifier.width(Spacing.sm))
                Text(
                    str(R.string.p_your_child_asked_to_remove_the_set),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            Text(
                hoursAskBody(hours, blocks, phone),
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.colors.secondaryLabel,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                CupertinoPrimaryButton(text = str(R.string.p_remove_times), onClick = onRemove, modifier = Modifier.weight(1f))
                // Weighted too: a text button fills the row, which left Remove times no width.
                CupertinoTextButton(text = str(R.string.p_not_now), onClick = onKeep, modifier = Modifier.weight(0.6f))
            }
        }
    }
}
