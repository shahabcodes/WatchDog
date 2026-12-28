package com.shahaabapps.watchdog.feature.geofence

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.AppDialog
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.travel.TravelStopItem
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** One stop in the Today timeline: a numbered dot on a rail, its name, times and the leg before it. */
@Composable
internal fun TimelineRow(
    item: TravelStopItem,
    accent: Color,
    isLast: Boolean,
    leg: String?,
    number: Int?,
    onSaveAsPlace: (() -> Unit)?,
    onClick: () -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        // Filled dot joined by a rail (prototype timeline). The current place
        // gets a ringed dot.
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = 4.dp)) {
            if (item.current) {
                Box(
                    modifier = Modifier.size(16.dp).clip(CircleShape).background(accent.copy(alpha = 0.3f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(accent))
                }
            } else if (number != null) {
                Box(
                    modifier = Modifier.size(22.dp).clip(CircleShape).background(accent),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("$number", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            } else {
                Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(accent))
            }
            if (!isLast) {
                Box(modifier = Modifier.width(2.dp).heightIn(min = 34.dp).background(AppTheme.colors.separator))
            }
        }
        Column(modifier = Modifier.weight(1f).padding(start = Spacing.md, bottom = Spacing.md)) {
            Text(
                stopTitle(item),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(
                stopDetail(item),
                style = MaterialTheme.typography.bodySmall,
                color = if (item.current) accent else AppTheme.colors.secondaryLabel,
                fontWeight = if (item.current) FontWeight.SemiBold else FontWeight.Normal,
            )
            if (onSaveAsPlace != null) {
                Text(
                    str(R.string.p_save_as_place),
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 4.dp).clickable(onClick = onSaveAsPlace),
                )
            }
            // Faint travel leg to the next (older) stop.
            if (leg != null) {
                Text(
                    leg,
                    style = MaterialTheme.typography.labelSmall,
                    color = AppTheme.colors.secondaryLabel.copy(alpha = 0.8f),
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}

/** Picks the Today view's day; [onPick] gets the date chosen (nothing when none is). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DayPickerDialog(date: LocalDate, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val dpState = rememberDatePickerState(
        initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                dpState.selectedDateMillis?.let {
                    onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                }
                onDismiss()
            }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(str(R.string.p_cancel)) } },
    ) { DatePicker(state = dpState) }
}

/** Picks one end of the Today view's time window. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TimeRangePickerDialog(initialMinutes: Int, onDismiss: () -> Unit, onConfirm: (minutes: Int) -> Unit) {
    val tpState = rememberTimePickerState(initialHour = initialMinutes / 60, initialMinute = initialMinutes % 60, is24Hour = false)
    AppDialog(
        onDismiss = onDismiss,
        title = str(R.string.p_pick_a_time),
        confirmText = "OK",
        onConfirm = { onConfirm(tpState.hour * 60 + tpState.minute) },
        dismissText = str(R.string.p_cancel),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            TimePicker(state = tpState)
        }
    }
}
