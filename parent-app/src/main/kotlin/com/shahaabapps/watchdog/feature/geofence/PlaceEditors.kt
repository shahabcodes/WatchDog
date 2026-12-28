package com.shahaabapps.watchdog.feature.geofence

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.model.Geofence
import com.shahaabapps.core.model.GeofenceShape
import com.shahaabapps.core.model.GeofenceTrigger
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.CupertinoListRow
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.components.CupertinoSwitch
import com.shahaabapps.core.ui.components.CupertinoTextField
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R

/** The new-place sheet: name, radius (drawn live on the map), type and alerts. */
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
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.lg)
            .padding(bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        // Save sits by the title so it's reachable while the sheet is half-height.
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(str(R.string.p_new_place), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
            TextButton(
                onClick = { onSave(name, radius, triggerFor(notifyEnter, notifyExit), icon, notifyEnter || notifyExit) },
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(str(R.string.p_save), fontWeight = FontWeight.Bold) }
        }
        NameField(value = name, onValueChange = { name = it }, placeholder = str(R.string.p_e_g_school))
        // Radius first: it's what the parent watches on the map above the sheet.
        RadiusSlider(radius = radius, onChange = onRadiusChange)
        Text(str(R.string.p_type), style = MaterialTheme.typography.titleMedium)
        IconPicker(selected = icon, onSelect = { icon = it })
        AlertToggles(notifyEnter, notifyExit, { notifyEnter = it }, { notifyExit = it }, childName)
        CupertinoPrimaryButton(
            text = str(R.string.p_save_place),
            onClick = { onSave(name, radius, triggerFor(notifyEnter, notifyExit), icon, notifyEnter || notifyExit) },
        )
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
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg).padding(bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Text(str(R.string.p_new_area), style = MaterialTheme.typography.headlineMedium)
        NameField(value = name, onValueChange = { name = it }, placeholder = str(R.string.p_e_g_neighbourhood))
        Text(str(R.string.p_type), style = MaterialTheme.typography.titleMedium)
        IconPicker(selected = icon, onSelect = { icon = it })
        AlertToggles(notifyEnter, notifyExit, { notifyEnter = it }, { notifyExit = it }, childName)
        CupertinoPrimaryButton(
            text = str(R.string.p_save_area),
            onClick = { onSave(name, triggerFor(notifyEnter, notifyExit), icon, notifyEnter || notifyExit) },
        )
    }
}

/** Editing a saved place: its name, type, radius (circles only) and alerts. */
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
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg).padding(bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Text(str(R.string.p_edit_place), style = MaterialTheme.typography.headlineMedium)
        NameField(value = name, onValueChange = { name = it }, placeholder = str(R.string.p_e_g_school))
        Text(str(R.string.p_type), style = MaterialTheme.typography.titleMedium)
        IconPicker(selected = icon, onSelect = { icon = it })
        if (geofence.shape == GeofenceShape.CIRCLE) {
            RadiusSlider(radius = radius, onChange = { radius = it })
        } else {
            Text(
                str(R.string.p_this_is_a_drawn_area_its_shape),
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.colors.secondaryLabel,
            )
        }
        AlertToggles(notifyEnter, notifyExit, { notifyEnter = it }, { notifyExit = it }, childName)
        CupertinoPrimaryButton(
            text = str(R.string.p_save_changes),
            onClick = {
                onSave(name, radius, icon, triggerFor(notifyEnter, notifyExit), notifyEnter || notifyExit)
            },
        )
    }
}

@Composable
private fun AlertToggles(
    enter: Boolean,
    exit: Boolean,
    onEnter: (Boolean) -> Unit,
    onExit: (Boolean) -> Unit,
    childName: String?,
) {
    Text(str(R.string.p_alerts), style = MaterialTheme.typography.titleMedium)
    CupertinoCard {
        Column {
            AlertToggleRow(
                title = alertToggleTitle(childName, arrive = true),
                checked = enter,
                onChange = onEnter,
                showDivider = true,
            )
            AlertToggleRow(
                title = alertToggleTitle(childName, arrive = false),
                checked = exit,
                onChange = onExit,
                showDivider = false,
            )
        }
    }
}

/** A whole-row switch: the row toggles, and is read out as one switch with its state. */
@Composable
private fun AlertToggleRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit, showDivider: Boolean) {
    CupertinoListRow(
        title = title,
        showDivider = showDivider,
        modifier = Modifier.toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
        trailing = {
            CupertinoSwitch(
                checked = checked,
                onCheckedChange = onChange,
                modifier = Modifier.clearAndSetSemantics { },
            )
        },
    )
}

/** A labelled name field ("Name" above the box). */
@Composable
private fun NameField(value: String, onValueChange: (String) -> Unit, placeholder: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(str(R.string.p_name), style = MaterialTheme.typography.titleMedium)
        CupertinoTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = placeholder,
            modifier = Modifier.semantics { contentDescription = str(R.string.p_name) },
        )
    }
}

@Composable
private fun RadiusSlider(radius: Float, onChange: (Float) -> Unit) {
    Text(radiusLabel(radius), style = MaterialTheme.typography.bodyMedium)
    Slider(
        value = radius,
        onValueChange = onChange,
        valueRange = 50f..1000f,
        modifier = Modifier.semantics { stateDescription = radiusDescription(radius) },
    )
}

@Composable
private fun IconPicker(selected: String, onSelect: (String) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        // The same types, names and order as the + menu.
        PlaceIcons.options.forEach { (key, vector) ->
            val isSelected = key == selected
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(64.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(key) })
                    .padding(vertical = 2.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (isSelected) AppTheme.colors.accent.copy(alpha = 0.18f)
                            else MaterialTheme.colorScheme.surfaceVariant,
                        )
                        .then(
                            if (isSelected) Modifier.border(
                                1.5.dp,
                                AppTheme.colors.accent,
                                RoundedCornerShape(12.dp),
                            ) else Modifier,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        vector,
                        contentDescription = null,
                        tint = if (isSelected) AppTheme.colors.accent else AppTheme.colors.secondaryLabel,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Text(
                    PlaceIcons.nameFor(key),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isSelected) AppTheme.colors.accent else AppTheme.colors.secondaryLabel,
                    maxLines = 2,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}
