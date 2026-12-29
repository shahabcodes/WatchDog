package com.shahaabapps.watchdog.feature.geofence

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.Geofence
import com.shahaabapps.core.model.GeofenceEvent
import com.shahaabapps.core.model.GeofenceTransition
import com.shahaabapps.core.ui.components.ChildFace
import com.shahaabapps.core.ui.components.ConfirmDialog
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R

/**
 * The places sheet (prototype "Places"): saved places and areas (focus, edit,
 * delete), "Add a place", then the latest arrivals and departures.
 */
@Composable
internal fun PlacesList(
    geofences: List<Geofence>,
    events: List<GeofenceEvent>,
    /** The child shown: their face leads each arrival. */
    faceKey: String?,
    onDelete: (String) -> Unit,
    onEdit: (Geofence) -> Unit,
    onFocus: (Geofence) -> Unit,
    onAdd: () -> Unit,
    loaded: Boolean = true,
) {
    var pendingDelete by remember { mutableStateOf<Geofence?>(null) }
    pendingDelete?.let { target ->
        DeletePlaceConfirm(target, onConfirm = { onDelete(target.id); pendingDelete = null }, onDismiss = { pendingDelete = null })
    }
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg).padding(bottom = Spacing.xl)) {
        Text(
            str(R.string.p_places),
            style = OkType.sheetTitle,
            modifier = Modifier.padding(top = 6.dp, bottom = Spacing.md).semantics { heading() },
        )
        if (geofences.isEmpty()) {
            Text(
                if (loaded) str(R.string.p_none_yet_tap_at_the_top_of_the_map) else str(R.string.p_loading_your_places),
                color = AppTheme.colors.secondaryLabel,
                modifier = Modifier.tourTarget("places.list"),
            )
        } else {
            LazyColumn(modifier = Modifier.heightIn(max = 300.dp).tourTarget("places.list")) {
                itemsIndexed(geofences, key = { _, place -> place.id }) { i, g ->
                    if (i > 0) RowLine()
                    PlaceRow(g, onFocus = { onFocus(g) }, onEdit = { onEdit(g) }, onDelete = { pendingDelete = g })
                }
            }
        }
        CupertinoPrimaryButton(text = str(R.string.p_add_a_place), onClick = onAdd, modifier = Modifier.padding(top = Spacing.md))

        if (events.isNotEmpty()) {
            Text(
                str(R.string.px_latest_arrivals),
                style = OkType.sheetTitle.copy(fontSize = 20.sp, lineHeight = 25.sp),
                modifier = Modifier.padding(top = Spacing.lg, bottom = Spacing.xs).tourTarget("places.recent").semantics { heading() },
            )
            val names = geofences.associate { it.id to it.name }
            LazyColumn(modifier = Modifier.heightIn(max = 200.dp)) {
                itemsIndexed(events, key = { _, event -> event.id }) { i, e ->
                    if (i > 0) RowLine()
                    val entered = e.transition == GeofenceTransition.ENTER
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 66.dp).padding(vertical = 10.dp),
                    ) {
                        if (faceKey != null) {
                            ChildFace(name = "", childKey = faceKey, modifier = Modifier.padding(horizontal = 3.dp), size = 38.dp)
                        } else {
                            Icon(
                                if (entered) OkIcons.Arrive else OkIcons.Leave,
                                contentDescription = null,
                                tint = AppTheme.colors.accent,
                                modifier = Modifier.padding(horizontal = 10.dp).size(24.dp),
                            )
                        }
                        Text(
                            placeEventTitle(entered, names[e.geofenceId], e.geofenceName),
                            style = OkType.label.copy(fontSize = 16.5.sp, lineHeight = 21.sp),
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            relativeTime(e.timestampMillis),
                            style = OkType.small.copy(fontWeight = FontWeight.Normal),
                            color = AppTheme.colors.secondaryLabel,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/** The hairline between two rows, starting after the icon as in the design's lists. */
@Composable
private fun RowLine() {
    Box(Modifier.padding(start = 58.dp).fillMaxWidth().height(1.dp).background(AppTheme.colors.separator))
}

/** One saved place: its icon on a pale tile, its name, which messages it sends, and the menu to edit or delete it. */
@Composable
private fun PlaceRow(g: Geofence, onFocus: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().heightIn(min = 66.dp).clickable(onClick = onFocus).padding(vertical = 10.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(15.dp)).background(AppTheme.colors.selected),
        ) {
            Icon(PlaceIcons.forKey(g.icon), contentDescription = null, tint = AppTheme.colors.accent)
        }
        Column(modifier = Modifier.weight(1f).padding(start = 14.dp)) {
            Text(g.name, style = OkType.label.copy(fontSize = 16.5.sp, lineHeight = 21.sp))
            Text(
                placeMessagesLine(g),
                style = OkType.small.copy(fontSize = 14.5.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal),
                color = AppTheme.colors.secondaryLabel,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        var menuOpen by remember { mutableStateOf(false) }
        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(Icons.Filled.MoreVert, contentDescription = str(R.string.p_more), tint = AppTheme.colors.secondaryLabel)
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text(str(R.string.p_edit)) },
                    onClick = { menuOpen = false; onEdit() },
                    leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null, tint = AppTheme.colors.accent) },
                )
                DropdownMenuItem(
                    text = { Text(str(R.string.p_delete), color = AppTheme.colors.destructive) },
                    onClick = { menuOpen = false; onDelete() },
                    leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null, tint = AppTheme.colors.destructive) },
                )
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
