package com.shahaabapps.watchdog.feature.geofence

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.model.Geofence
import com.shahaabapps.core.model.GeofenceEvent
import com.shahaabapps.core.model.GeofenceTransition
import com.shahaabapps.core.ui.components.ConfirmDialog
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R

/** The places sheet: saved places and areas (focus, edit, delete) and recent arrivals / departures. */
@Composable
internal fun PlacesList(
    geofences: List<Geofence>,
    events: List<GeofenceEvent>,
    onDelete: (String) -> Unit,
    onEdit: (Geofence) -> Unit,
    onFocus: (Geofence) -> Unit,
    loaded: Boolean = true,
) {
    var pendingDelete by remember { mutableStateOf<Geofence?>(null) }
    pendingDelete?.let { target ->
        DeletePlaceConfirm(target, onConfirm = { onDelete(target.id); pendingDelete = null }, onDismiss = { pendingDelete = null })
    }
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg).padding(bottom = Spacing.xl)) {
        Text(str(R.string.p_places), style = OkType.sheetTitle, modifier = Modifier.padding(bottom = Spacing.md).semantics { heading() })
        if (geofences.isEmpty()) {
            Text(
                if (loaded) str(R.string.p_none_yet_tap_at_the_top_of_the_map) else str(R.string.p_loading_your_places),
                color = AppTheme.colors.secondaryLabel,
                modifier = Modifier.tourTarget("places.list"),
            )
        } else {
            LazyColumn(
                modifier = Modifier.heightIn(max = 300.dp).tourTarget("places.list"),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                items(geofences, key = { it.id }) { g ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(Shapes.tile)
                            .background(AppTheme.colors.card)
                            .clickable { onFocus(g) }
                            .padding(start = 12.dp, top = 8.dp, bottom = 8.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(AppTheme.colors.selected),
                        ) {
                            Icon(PlaceIcons.forKey(g.icon), contentDescription = null, tint = AppTheme.colors.accent)
                        }
                        Column(modifier = Modifier.weight(1f).padding(start = Spacing.md)) {
                            Text(g.name, style = OkType.label)
                            Text(
                                placeDetail(g),
                                style = OkType.small,
                                color = AppTheme.colors.secondaryLabel,
                            )
                        }
                        var menuOpen by remember { mutableStateOf(false) }
                        Box {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(Icons.Filled.MoreVert, contentDescription = str(
                                    R.string.p_more,
                                ), tint = AppTheme.colors.secondaryLabel)
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text(str(R.string.p_edit)) },
                                    onClick = { menuOpen = false; onEdit(g) },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Edit, contentDescription = null, tint = AppTheme.colors.accent)
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(str(R.string.p_delete), color = AppTheme.colors.destructive) },
                                    onClick = { menuOpen = false; pendingDelete = g },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Delete, contentDescription = null, tint = AppTheme.colors.destructive)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        if (events.isNotEmpty()) {
            Text(
                str(R.string.p_lately),
                style = OkType.label,
                modifier = Modifier.padding(top = Spacing.md, bottom = Spacing.sm).tourTarget("places.recent"),
            )
            val names = geofences.associate { it.id to it.name }
            LazyColumn(
                modifier = Modifier.heightIn(max = 180.dp),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                items(events, key = { it.id }) { e ->
                    val entered = e.transition == GeofenceTransition.ENTER
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (entered) Icons.AutoMirrored.Filled.Login else Icons.AutoMirrored.Filled.Logout,
                            contentDescription = null,
                            tint = if (entered) AppTheme.colors.success else AppTheme.colors.warn,
                        )
                        Column(modifier = Modifier.weight(1f).padding(start = Spacing.md)) {
                            Text(
                                placeEventTitle(entered, names[e.geofenceId], e.geofenceName),
                                style = OkType.body,
                            )
                            Text(
                                relativeTime(e.timestampMillis),
                                style = OkType.small,
                                color = AppTheme.colors.secondaryLabel,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** "Delete "School"?": asked before a place is removed, from this list and from its edit sheet. */
@Composable
internal fun DeletePlaceConfirm(place: Geofence, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    ConfirmDialog(
        title = str(R.string.p_delete_x, place.name),
        message = str(R.string.p_this_place_and_its_alerts_will_be),
        confirmText = str(R.string.p_delete),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}
