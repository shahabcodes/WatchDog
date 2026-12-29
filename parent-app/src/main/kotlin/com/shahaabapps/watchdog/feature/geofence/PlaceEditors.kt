package com.shahaabapps.watchdog.feature.geofence

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.Geofence
import com.shahaabapps.core.model.GeofenceShape
import com.shahaabapps.core.model.GeofenceTrigger
import com.shahaabapps.core.ui.components.OkDangerButton
import com.shahaabapps.core.ui.components.OkField
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.util.MapStyle

/**
 * The page of a new place (prototype "Edit a place", before it is saved): its
 * still map, name, size, icon and alerts, then Save. Back leaves without saving.
 */
@Composable
internal fun CircleEditor(
    lat: Double,
    lng: Double,
    mapStyle: MapStyle,
    initialIcon: String = "place",
    initialName: String = "",
    radius: Float,
    onRadiusChange: (Float) -> Unit,
    onSave: (name: String, radius: Float, trigger: GeofenceTrigger, icon: String, active: Boolean) -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var icon by remember { mutableStateOf(initialIcon) }
    var notifyEnter by remember { mutableStateOf(true) }
    var notifyExit by remember { mutableStateOf(true) }
    PlacePreview(lat, lng, radius, emptyList(), icon, mapStyle)
    NameField(name) { name = it }
    SizePicker(radius = radius, onChange = onRadiusChange)
    IconPicker(selected = icon, onSelect = { icon = it })
    AlertToggles(notifyEnter, notifyExit, { notifyEnter = it }, { notifyExit = it })
    PageButton(
        str(R.string.p_save),
        onClick = { onSave(name, radius, triggerFor(notifyEnter, notifyExit), icon, notifyEnter || notifyExit) },
    )
}

/** The page of an area just drawn: its still map, name, icon and alerts, then Save. */
@Composable
internal fun AreaEditor(
    /** The corners just drawn (lat, lng), for the still map at the top. */
    area: List<Pair<Double, Double>>,
    mapStyle: MapStyle,
    onSave: (name: String, trigger: GeofenceTrigger, icon: String, active: Boolean) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var icon by remember { mutableStateOf("place") }
    var notifyEnter by remember { mutableStateOf(true) }
    var notifyExit by remember { mutableStateOf(true) }
    areaMiddle(area)?.let { (lat, lng) -> PlacePreview(lat, lng, 0f, area, icon, mapStyle) }
    NameField(name) { name = it }
    DrawnAreaNote()
    IconPicker(selected = icon, onSelect = { icon = it })
    AlertToggles(notifyEnter, notifyExit, { notifyEnter = it }, { notifyExit = it })
    PageButton(
        str(R.string.p_save),
        onClick = { onSave(name, triggerFor(notifyEnter, notifyExit), icon, notifyEnter || notifyExit) },
    )
}

/** The page of a saved place: its still map, name, size (circles only), icon and alerts, then Delete and Save. */
@Composable
internal fun EditGeofenceEditor(
    geofence: Geofence,
    mapStyle: MapStyle,
    /** "Delete" was tapped; the caller asks "are you sure" before anything is removed. */
    onDelete: () -> Unit,
    onSave: (name: String, radius: Float, icon: String, trigger: GeofenceTrigger, active: Boolean) -> Unit,
) {
    var name by remember { mutableStateOf(geofence.name) }
    var radius by remember { mutableFloatStateOf(geofence.radiusMeters) }
    var icon by remember { mutableStateOf(geofence.icon) }
    var notifyEnter by remember {
        mutableStateOf(geofence.active && geofence.trigger != GeofenceTrigger.EXIT)
    }
    var notifyExit by remember {
        mutableStateOf(geofence.active && geofence.trigger != GeofenceTrigger.ENTER)
    }
    val area = remember(geofence.points) { geofence.points.map { it.latitude to it.longitude } }
    PlacePreview(geofence.latitude, geofence.longitude, radius, area, icon, mapStyle)
    NameField(name) { name = it }
    if (geofence.shape == GeofenceShape.CIRCLE) {
        SizePicker(radius = radius, onChange = { radius = it })
    } else {
        DrawnAreaNote()
    }
    IconPicker(selected = icon, onSelect = { icon = it })
    AlertToggles(notifyEnter, notifyExit, { notifyEnter = it }, { notifyExit = it })
    DeleteAndSave(
        onDelete = onDelete,
        onSave = { onSave(name, radius, icon, triggerFor(notifyEnter, notifyExit), notifyEnter || notifyExit) },
    )
}

/** "Name", with the prototype's examples in the empty field. */
@Composable
private fun NameField(name: String, onChange: (String) -> Unit) {
    OkField(str(R.string.p_name), name, onChange, placeholder = str(R.string.py_home_school_swimming))
}

/** Under the name of a drawn area: its shape can't be changed, only drawn again. */
@Composable
private fun DrawnAreaNote() {
    Text(str(R.string.p_this_is_a_drawn_area_its_shape), style = OkType.body, color = AppTheme.colors.secondaryLabel)
}

/** The foot of the edit sheet: Delete beside Save, as in the prototype. */
@Composable
private fun DeleteAndSave(onDelete: () -> Unit, onSave: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OkDangerButton(str(R.string.p_delete), onDelete, Modifier.weight(1f))
        // The same 54 dp height and corner as Delete beside it.
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .weight(1f)
                .height(54.dp)
                .clip(Shapes.secondButton)
                .background(AppTheme.colors.primary)
                .clickable(role = Role.Button, onClick = onSave),
        ) {
            Text(str(R.string.p_save), style = OkType.label.copy(fontSize = 17.sp), color = AppTheme.colors.onPrimary, maxLines = 1)
        }
    }
}

/** The middle of a drawn area's corners, or nothing while there are none. */
private fun areaMiddle(area: List<Pair<Double, Double>>): Pair<Double, Double>? =
    if (area.isEmpty()) null else {
        (area.maxOf { it.first } + area.minOf { it.first }) / 2 to (area.maxOf { it.second } + area.minOf { it.second }) / 2
    }
