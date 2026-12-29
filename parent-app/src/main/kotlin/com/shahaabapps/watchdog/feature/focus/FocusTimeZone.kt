package com.shahaabapps.watchdog.feature.focus

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.CupertinoTextField
import com.shahaabapps.core.ui.components.OkSheet
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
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
    if (picking) HomeZoneSheet(zones = zones, onPick = { onSetZone(it); picking = false }, onDismiss = { picking = false })
}

/**
 * "Home time zone": every zone to search and choose from, the one in use picked
 * out, and the phone's own zone offered first. A tap chooses and closes.
 */
@Composable
internal fun HomeZoneSheet(zones: ChildZones, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val all = remember { pickableZones(ZoneId.getAvailableZoneIds()) }
    val shown = remember(query) { filterZones(all, query) }
    OkSheet(title = str(R.string.px_home_time_zone), onDismiss = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text(str(R.string.px_bedtime_school_and_limits_follow_it), style = OkType.body, color = AppTheme.colors.secondaryLabel)
            if (zones.phone.isNotBlank()) {
                Text(
                    str(R.string.p_use_the_phones_zone_x_x, zoneCity(zones.phone), zoneOffsetLabel(zones.phone)),
                    style = OkType.label,
                    color = AppTheme.colors.accent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button) { onPick(zones.phone) }
                        .heightIn(min = 48.dp)
                        .padding(vertical = Spacing.sm),
                )
            }
            CupertinoTextField(value = query, onValueChange = { query = it }, placeholder = str(R.string.p_search_city))
            LazyColumn(modifier = Modifier.height(320.dp)) {
                items(shown.size) { i ->
                    val id = shown[i]
                    PickRow(
                        title = zoneCity(id),
                        subtitle = "${zoneOffsetLabel(id)} · ${id.substringBefore('/')}",
                        selected = id == zones.home,
                        onClick = { onPick(id) },
                    )
                }
            }
        }
    }
}
