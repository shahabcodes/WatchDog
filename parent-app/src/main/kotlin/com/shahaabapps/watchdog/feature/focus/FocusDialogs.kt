package com.shahaabapps.watchdog.feature.focus

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.model.InstalledApp
import com.shahaabapps.core.ui.components.AppDialog
import com.shahaabapps.core.ui.components.AppIcon
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R

/** Multi-select dialog of installed apps to allow during a focus window. */
@Composable
internal fun AllowedAppsDialog(
    title: String,
    apps: List<InstalledApp>,
    selected: Set<String>,
    tint: Color,
    onDismiss: () -> Unit,
    onConfirm: (Set<String>) -> Unit,
) {
    var picked by remember { mutableStateOf(selected) }
    AppDialog(
        onDismiss = onDismiss,
        title = title,
        confirmText = str(R.string.p_done),
        onConfirm = { onConfirm(picked) },
        dismissText = str(R.string.p_cancel),
    ) {
        run {
            if (apps.isEmpty()) {
                Text(
                    str(R.string.p_no_apps_yet_open_okiddo_kids_on),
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
                            AppIcon(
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
                            Checkbox(
                                checked = on,
                                onCheckedChange = {
                                    picked = picked.toMutableSet().apply { if (!add(app.packageName)) remove(app.packageName) }
                                },
                                colors = CheckboxDefaults.colors(checkedColor = tint),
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
internal fun TimePickerDialog(initialMinute: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    val state = rememberTimePickerState(
        initialHour = (initialMinute / 60) % 24,
        initialMinute = initialMinute % 60,
        is24Hour = false,
    )
    AppDialog(
        onDismiss = onDismiss,
        title = str(R.string.p_pick_a_time),
        confirmText = "OK",
        onConfirm = { onConfirm(state.hour * 60 + state.minute) },
        dismissText = str(R.string.p_cancel),
    ) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            TimePicker(state = state)
        }
    }
}
