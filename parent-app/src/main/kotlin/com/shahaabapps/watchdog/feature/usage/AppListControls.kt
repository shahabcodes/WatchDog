package com.shahaabapps.watchdog.feature.usage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.ArrowDropDown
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.CupertinoTextButton
import com.shahaabapps.core.ui.theme.AppFonts
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.tourTarget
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
                CupertinoTextButton(text = "Show all apps", onClick = onShowAll)
            }
        } else {
            AnimatedEmpty(
                anim = Anim.CORGI_BOX,
                title = "Waiting for app list",
                body = "Open Shield on the child's phone — its apps appear here.",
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
    placeholder: String = "Search apps",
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
                    Icon(Icons.Filled.Close, contentDescription = "Clear search")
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
        TextButton(
            onClick = { open = true },
            modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Sort by ${sort.label}. Change order" },
        ) {
            Icon(
                Icons.AutoMirrored.Filled.Sort,
                contentDescription = null,
                tint = AppTheme.colors.accent,
                modifier = Modifier.size(18.dp),
            )
            Text(
                "Sort: ${sort.label}",
                color = AppTheme.colors.accent,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 6.dp),
            )
            Icon(Icons.Filled.ArrowDropDown, contentDescription = null, tint = AppTheme.colors.accent)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            AppSort.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label) },
                    onClick = { open = false; onSort(option) },
                    trailingIcon = if (option == sort) {
                        { Icon(Icons.Filled.Check, contentDescription = "Selected", tint = AppTheme.colors.accent) }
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
    FilterChip(
        selected = selected,
        onClick = onClick,
        enabled = enabled,
        label = { Text(label, fontFamily = AppFonts.body, fontWeight = FontWeight.SemiBold) },
        leadingIcon = if (selected) {
            { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
        } else {
            null
        },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = AppTheme.colors.card,
            labelColor = MaterialTheme.colorScheme.onBackground,
            selectedContainerColor = AppTheme.colors.accentFill,
            selectedLabelColor = AppTheme.colors.onAccent,
            selectedLeadingIconColor = AppTheme.colors.onAccent,
        ),
        modifier = modifier,
    )
}
