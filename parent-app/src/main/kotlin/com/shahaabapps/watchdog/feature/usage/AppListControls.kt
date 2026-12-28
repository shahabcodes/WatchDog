package com.shahaabapps.watchdog.feature.usage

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.CupertinoTextButton
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppFonts
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.ui.Anim
import com.shahaabapps.watchdog.ui.AnimatedEmpty

/** Why the app list is empty and what to do next, or (no filter) that it's still on its way. */
@Composable
internal fun EmptyApps(filter: AppFilter, query: String, onShowAll: () -> Unit) {
    CupertinoCard(modifier = Modifier.padding(horizontal = Spacing.lg).tourTarget("activity.waiting")) {
        val message = emptyAppsMessage(filter, query)
        if (message != null) {
            // Say why the list is empty and what to do next.
            val (title, body) = message
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(body, style = MaterialTheme.typography.bodyMedium, color = AppTheme.colors.secondaryLabel)
                CupertinoTextButton(text = str(R.string.p_show_all_apps), onClick = onShowAll)
            }
        } else {
            AnimatedEmpty(
                anim = Anim.CORGI_BOX,
                title = str(R.string.p_waiting_for_app_list),
                body = str(R.string.p_open_okiddo_kids_on_the_childs),
            )
        }
    }
}

/** The app search box, with a leading search icon and a clear button. */
@Composable
internal fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = str(R.string.p_search_apps),
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        placeholder = { Text(placeholder, maxLines = 1) },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon = if (value.isNotEmpty()) {
            {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(Icons.Filled.Close, contentDescription = str(R.string.p_clear_search))
                }
            }
        } else {
            null
        },
        textStyle = MaterialTheme.typography.bodyLarge,
        shape = RoundedCornerShape(14.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = AppTheme.colors.card,
            unfocusedContainerColor = AppTheme.colors.card,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
            unfocusedLeadingIconColor = AppTheme.colors.secondaryLabel,
            focusedLeadingIconColor = AppTheme.colors.accent,
        ),
        modifier = modifier.fillMaxWidth().heightIn(min = 50.dp),
    )
}

/** "Sort: Used time ▾" — a menu, so it isn't mistaken for another filter chip. */
@Composable
internal fun SortMenu(sort: AppSort, onSort: (AppSort) -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        // A white pill beside the day's total; the order it names is in the menu and read aloud.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .height(46.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(AppTheme.colors.card)
                .clickable(role = Role.Button) { open = true }
                .padding(horizontal = 14.dp)
                .semantics { contentDescription = str(R.string.p_sort_by_x_change_order, sort.label) },
        ) {
            Icon(
                Icons.AutoMirrored.Filled.Sort,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(20.dp),
            )
            Text(
                str(R.string.p_sort),
                color = MaterialTheme.colorScheme.onBackground,
                fontFamily = AppFonts.body,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            AppSort.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label) },
                    onClick = { open = false; onSort(option) },
                    trailingIcon = if (option == sort) {
                        { Icon(Icons.Filled.Check, contentDescription = str(R.string.p_selected), tint = AppTheme.colors.accent) }
                    } else {
                        null
                    },
                )
            }
        }
    }
}

/**
 * Watch Dog's choice chip, for the Apps filters and an app's rule boxes: navy when
 * selected, with a check so the choice doesn't rest on colour alone, in the
 * app's own typeface.
 */
@Composable
internal fun RuleChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    // The chosen chip is navy with white words (white on navy in the dark theme
    // turns round); the others are white with a thin edge. No tick: the fill says it.
    val dark = AppTheme.colors.dark
    val chosenFill = if (dark) Color.White else CHIP_NAVY
    val chosenInk = if (dark) CHIP_NAVY else Color.White
    FilterChip(
        selected = selected,
        onClick = onClick,
        enabled = enabled,
        label = { Text(label, fontFamily = AppFonts.body, fontWeight = FontWeight.SemiBold, fontSize = 15.sp) },
        shape = RoundedCornerShape(15.dp),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = AppTheme.colors.card,
            labelColor = MaterialTheme.colorScheme.onBackground,
            selectedContainerColor = chosenFill,
            selectedLabelColor = chosenInk,
        ),
        modifier = modifier.height(CHIP_HEIGHT),
    )
}

private val CHIP_NAVY = Color(0xFF14213D)
private val CHIP_HEIGHT = 46.dp
