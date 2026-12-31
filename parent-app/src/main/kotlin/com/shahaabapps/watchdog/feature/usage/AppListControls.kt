package com.shahaabapps.watchdog.feature.usage

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.CupertinoTextButton
import com.shahaabapps.core.ui.components.OkChoiceDot
import com.shahaabapps.core.ui.components.OkSheet
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.ui.shell.Hue

/** Why the app list is empty and what to do next, or (no filter) that it's still on its way. */
@Composable
internal fun EmptyApps(filter: AppFilter, query: String, onShowAll: () -> Unit, modifier: Modifier = Modifier) {
    // Say why the list is empty and what to do next.
    val message = emptyAppsMessage(filter, query)
    val (title, body) = message ?: (str(R.string.p_waiting_for_app_list) to str(R.string.p_open_okiddo_kids_on_the_childs))
    val dark = AppTheme.colors.dark
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .tourTarget("activity.waiting")
            .fillMaxWidth()
            .clip(EMPTY_SHAPE)
            .background(AppTheme.colors.card)
            .padding(horizontal = 20.dp, vertical = 34.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(88.dp).clip(RoundedCornerShape(30.dp)).background(Hue.VIOLET.fill(dark)),
        ) {
            Icon(OkIcons.Grid, contentDescription = null, tint = Hue.VIOLET.ink(dark), modifier = Modifier.size(44.dp))
        }
        Text(
            title,
            style = OkType.label.copy(fontSize = 19.sp, lineHeight = 24.sp, fontWeight = OkWeight.Title),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 14.dp),
        )
        Text(
            body,
            style = OkType.body.copy(fontSize = 16.sp, lineHeight = 22.sp),
            color = AppTheme.colors.secondaryLabel,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 6.dp),
        )
        // A search is undone in its own box; a filter with nothing in it offers the way back.
        if (message != null && query.isBlank()) {
            CupertinoTextButton(text = str(R.string.p_show_all_apps), onClick = onShowAll)
        }
    }
}

private val EMPTY_SHAPE = RoundedCornerShape(26.dp)

/** The app search box: white, 54 tall, a search icon at its start and a clear button once it holds words. Blue-edged while typed in. */
@Composable
internal fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = str(R.string.p_search_apps),
) {
    var focused by remember { mutableStateOf(false) }
    TextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        placeholder = { Text(placeholder, maxLines = 1, style = OkType.body.copy(fontSize = 17.sp)) },
        leadingIcon = { Icon(OkIcons.Search, contentDescription = null, modifier = Modifier.size(22.dp)) },
        trailingIcon = if (value.isNotEmpty()) {
            {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(OkIcons.Close, contentDescription = str(R.string.p_clear_search), modifier = Modifier.size(22.dp))
                }
            }
        } else {
            null
        },
        textStyle = OkType.body.copy(fontSize = 17.sp),
        shape = Shapes.field,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = AppTheme.colors.card,
            unfocusedContainerColor = AppTheme.colors.card,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
            unfocusedLeadingIconColor = AppTheme.colors.secondaryLabel,
            focusedLeadingIconColor = AppTheme.colors.accent,
            unfocusedPlaceholderColor = AppTheme.colors.secondaryLabel,
            focusedPlaceholderColor = AppTheme.colors.secondaryLabel,
        ),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .onFocusChanged { focused = it.isFocused }
            .border(2.dp, if (focused) AppTheme.colors.primary else Color.Transparent, Shapes.field),
    )
}

/** "Sort": a small button beside the day's total. It opens a sheet with the three orders, the chosen one marked. */
@Composable
internal fun SortMenu(sort: AppSort, onSort: (AppSort) -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(AppTheme.colors.soft)
            .clickable(role = Role.Button) { open = true }
            .padding(horizontal = 15.dp)
            .semantics { contentDescription = str(R.string.p_sort_by_x_change_order, sort.label) },
    ) {
        Icon(
            Icons.Filled.SwapVert,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.size(18.dp),
        )
        Text(
            str(R.string.p_sort),
            style = OkType.label.copy(fontSize = 15.sp),
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(start = 9.dp),
        )
    }
    if (open) {
        OkSheet(str(R.string.px_sort_by), onDismiss = { open = false }) {
            AppSort.entries.forEach { option ->
                val chosen = option == sort
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 60.dp)
                        .clip(Shapes.field)
                        .background(if (chosen) AppTheme.colors.soft else Color.Transparent)
                        .selectable(selected = chosen, role = Role.RadioButton) { open = false; onSort(option) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    Text(
                        option.label,
                        style = OkType.label.copy(fontSize = 16.5.sp, lineHeight = 21.sp),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    OkChoiceDot(chosen)
                }
            }
        }
    }
}

/**
 * The choice chip of the Apps filters and an app's rule boxes: white with a thin
 * edge, and the page's ink with pale words once chosen. 48 tall. No tick: the fill says it.
 */
@Composable
internal fun RuleChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    /** One of several equal chips sharing a row: little room at its sides. */
    tight: Boolean = false,
) {
    val shape = RoundedCornerShape(16.dp)
    val fill = if (selected) MaterialTheme.colorScheme.onBackground else AppTheme.colors.card
    val ink = if (selected) AppTheme.colors.groupedBackground else MaterialTheme.colorScheme.onBackground
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = CHIP_HEIGHT)
            .alpha(if (enabled) 1f else CHIP_OFF)
            .clip(shape)
            .background(fill)
            .then(if (selected) Modifier else Modifier.border(1.5.dp, AppTheme.colors.strongLine, shape))
            .selectable(selected = selected, enabled = enabled, role = Role.Checkbox, onClick = onClick)
            .padding(horizontal = if (tight) 4.dp else 16.dp),
    ) {
        Text(label, style = OkType.label.copy(fontSize = 15.sp), color = ink, maxLines = 1)
    }
}

private val CHIP_HEIGHT = 48.dp
private const val CHIP_OFF = 0.45f
