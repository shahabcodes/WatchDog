package com.shahaabapps.watchdog.feature.geofence

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.CupertinoListRow
import com.shahaabapps.core.ui.components.CupertinoSwitch
import com.shahaabapps.core.ui.components.OkChoiceTile
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R

/** The name of a part of a place sheet: "Size", "Icon". */
@Composable
private fun PartLabel(text: String) {
    Text(text, style = OkType.label, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.semantics { heading() })
}

/** "Size": the radius in big figures, "from the middle" beside it, and the slider. */
@Composable
internal fun SizePicker(radius: Float, onChange: (Float) -> Unit) {
    Column {
        PartLabel(str(R.string.pe_size))
        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            // The slider says the size itself, in whole words.
            modifier = Modifier.padding(top = Spacing.sm).clearAndSetSemantics { },
        ) {
            Text(
                str(R.string.pe_x_m, radius.toInt()),
                style = OkType.cardNumber,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.alignByBaseline(),
            )
            Text(
                str(R.string.pe_from_the_middle),
                style = OkType.small,
                color = AppTheme.colors.secondaryLabel,
                modifier = Modifier.alignByBaseline(),
            )
        }
        Slider(
            value = radius,
            onValueChange = onChange,
            valueRange = 50f..1000f,
            modifier = Modifier.semantics { stateDescription = radiusDescription(radius) },
        )
    }
}

/** "Icon": the place types in a row that scrolls sideways, the chosen one edged in blue. */
@Composable
internal fun IconPicker(selected: String, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        PartLabel(str(R.string.pe_icon))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            // The same types, names and order as the + menu.
            PlaceIcons.options.forEach { (key, vector) ->
                val isSelected = key == selected
                OkChoiceTile(selected = isSelected, onClick = { onSelect(key) }, modifier = Modifier.width(84.dp)) {
                    Icon(
                        vector,
                        contentDescription = null,
                        tint = if (isSelected) AppTheme.colors.accent else AppTheme.colors.secondaryLabel,
                        modifier = Modifier.size(24.dp),
                    )
                    Text(
                        PlaceIcons.nameFor(key),
                        style = OkType.small,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }
    }
}

/** The two alerts of a place, each a switch with how long it waits under it. */
@Composable
internal fun AlertToggles(
    enter: Boolean,
    exit: Boolean,
    onEnter: (Boolean) -> Unit,
    onExit: (Boolean) -> Unit,
    childName: String?,
) {
    CupertinoCard {
        Column {
            AlertToggleRow(
                title = alertToggleTitle(childName, arrive = true),
                subtitle = str(R.string.pe_after_3_minutes_inside),
                checked = enter,
                onChange = onEnter,
                showDivider = true,
            )
            AlertToggleRow(
                title = alertToggleTitle(childName, arrive = false),
                subtitle = str(R.string.pe_after_2_minutes_outside),
                checked = exit,
                onChange = onExit,
                showDivider = false,
            )
        }
    }
}

/** A whole-row switch: the row toggles, and is read out as one switch with its state. */
@Composable
private fun AlertToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit, showDivider: Boolean) {
    CupertinoListRow(
        title = title,
        subtitle = subtitle,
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
