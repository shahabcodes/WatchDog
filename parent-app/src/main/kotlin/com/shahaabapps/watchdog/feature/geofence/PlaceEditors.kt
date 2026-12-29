package com.shahaabapps.watchdog.feature.geofence

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.model.Geofence
import com.shahaabapps.core.model.GeofenceShape
import com.shahaabapps.core.model.GeofenceTrigger
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.components.OkField
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R

/** The new-place sheet: name, size (drawn live on the map), icon and alerts. */
@Composable
internal fun CircleEditor(
    initialIcon: String = "place",
    initialName: String = "",
    childName: String?,
    radius: Float,
    onRadiusChange: (Float) -> Unit,
    onSave: (name: String, radius: Float, trigger: GeofenceTrigger, icon: String, active: Boolean) -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var icon by remember { mutableStateOf(initialIcon) }
    var notifyEnter by remember { mutableStateOf(true) }
    var notifyExit by remember { mutableStateOf(true) }
    val save = { onSave(name, radius, triggerFor(notifyEnter, notifyExit), icon, notifyEnter || notifyExit) }
    EditorColumn {
        // Save sits by the title so it's reachable while the sheet is half-height.
        Row(verticalAlignment = Alignment.CenterVertically) {
            EditorTitle(str(R.string.p_new_place), Modifier.weight(1f))
            TextButton(onClick = save, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(str(R.string.p_save), fontWeight = FontWeight.Bold)
            }
        }
        OkField(str(R.string.p_name), name, { name = it }, placeholder = str(R.string.p_e_g_school))
        // Size before the icon: it's what the parent watches on the map above the sheet.
        SizePicker(radius = radius, onChange = onRadiusChange)
        IconPicker(selected = icon, onSelect = { icon = it })
        AlertToggles(notifyEnter, notifyExit, { notifyEnter = it }, { notifyExit = it }, childName)
        CupertinoPrimaryButton(text = str(R.string.p_save_place), onClick = save)
    }
}

/** The sheet for naming a drawn area. */
@Composable
internal fun AreaEditor(
    childName: String?,
    onSave: (name: String, trigger: GeofenceTrigger, icon: String, active: Boolean) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var icon by remember { mutableStateOf("place") }
    var notifyEnter by remember { mutableStateOf(true) }
    var notifyExit by remember { mutableStateOf(true) }
    EditorColumn {
        EditorTitle(str(R.string.p_new_area))
        OkField(str(R.string.p_name), name, { name = it }, placeholder = str(R.string.p_e_g_neighbourhood))
        IconPicker(selected = icon, onSelect = { icon = it })
        AlertToggles(notifyEnter, notifyExit, { notifyEnter = it }, { notifyExit = it }, childName)
        CupertinoPrimaryButton(
            text = str(R.string.p_save_area),
            onClick = { onSave(name, triggerFor(notifyEnter, notifyExit), icon, notifyEnter || notifyExit) },
        )
    }
}

/** Editing a saved place: its name, size (circles only), icon and alerts. */
@Composable
internal fun EditGeofenceEditor(
    geofence: Geofence,
    childName: String?,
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
    EditorColumn {
        EditorTitle(str(R.string.p_edit_place))
        OkField(str(R.string.p_name), name, { name = it }, placeholder = str(R.string.p_e_g_school))
        if (geofence.shape == GeofenceShape.CIRCLE) {
            SizePicker(radius = radius, onChange = { radius = it })
        } else {
            Text(
                str(R.string.p_this_is_a_drawn_area_its_shape),
                style = OkType.small,
                color = AppTheme.colors.secondaryLabel,
            )
        }
        IconPicker(selected = icon, onSelect = { icon = it })
        AlertToggles(notifyEnter, notifyExit, { notifyEnter = it }, { notifyExit = it }, childName)
        CupertinoPrimaryButton(
            text = str(R.string.p_save_changes),
            onClick = {
                onSave(name, radius, icon, triggerFor(notifyEnter, notifyExit), notifyEnter || notifyExit)
            },
        )
    }
}

/** A place sheet's body: its parts one under another, scrolling when the sheet is short. */
@Composable
private fun EditorColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.lg)
            .padding(bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
        content = content,
    )
}

@Composable
private fun EditorTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = OkType.sheetTitle, color = MaterialTheme.colorScheme.onSurface, modifier = modifier.semantics { heading() })
}
