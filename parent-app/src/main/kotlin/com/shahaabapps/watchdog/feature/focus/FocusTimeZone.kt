package com.shahaabapps.watchdog.feature.focus

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.components.AppDialog
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R
import java.time.ZoneId

/** Editor row: the home time zone schedules follow, with a picker. */
@Composable
internal fun TimeZoneRow(zones: ChildZones, childName: String, onSetZone: (String) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    val who = childName.ifBlank { str(R.string.pb_your_child) }
    CupertinoCard(modifier = Modifier.tourTarget("focus.zone"), onClick = { picking = true }) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(str(R.string.p_time_zone), style = MaterialTheme.typography.bodyLarge)
            Text(
                if (zones.home.isBlank()) str(R.string.p_not_set_yet_tap_to_choose)
                else str(R.string.p_times_are_x_s_local_time_x_tap_to, who, zoneCity(zones.home)),
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.colors.secondaryLabel,
            )
            if (zones.away) {
                Text(
                    str(R.string.p_the_phone_is_on_x_time_switch_if_x, zoneCity(zones.phone), who),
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

/** Searchable list of time zones, with the phone's current zone offered first. */
@Composable
private fun TimeZonePicker(phoneZone: String, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val all = remember { pickableZones(ZoneId.getAvailableZoneIds()) }
    val shown = remember(query) { filterZones(all, query) }
    AppDialog(
        onDismiss = onDismiss,
        title = str(R.string.p_childs_time_zone),
        icon = Icons.Filled.Public,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            if (phoneZone.isNotBlank()) {
                Text(
                    str(R.string.p_use_the_phones_zone_x_x, zoneCity(phoneZone), zoneOffsetLabel(phoneZone)),
                    style = MaterialTheme.typography.bodyLarge,
                    color = AppTheme.colors.accent,
                    modifier = Modifier.fillMaxWidth().clickable { onPick(phoneZone) }.padding(vertical = Spacing.sm),
                )
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                label = { Text(str(R.string.p_search_city)) },
                modifier = Modifier.fillMaxWidth(),
            )
            LazyColumn(modifier = Modifier.height(320.dp)) {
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
