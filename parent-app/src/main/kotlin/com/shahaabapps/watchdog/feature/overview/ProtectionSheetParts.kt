package com.shahaabapps.watchdog.feature.overview

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import com.shahaabapps.core.model.MultiWindowBlock
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.CupertinoListRow
import com.shahaabapps.core.ui.components.CupertinoSwitch
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing

// Rows of the Protection sheet: the pop-up blocking picker and alert switches.

/**
 * "Pop-up and split-screen view": one row per choice (title + what it means),
 * with a check on the chosen one, like the map-style list in Settings.
 */
@Composable
internal fun MultiWindowBlockPicker(
    value: MultiWindowBlock,
    onSelect: (MultiWindowBlock) -> Unit,
) {
    val options = listOf(
        // "Off — apps can open in a pop-up" read as the opposite of what Off meant.
        Triple(MultiWindowBlock.OFF, "Allow pop-ups",
            "Apps can open in a pop-up, split screen or picture-in-picture."),
        Triple(MultiWindowBlock.FOCUS, "Block during Focus times",
            "During Bedtime and School, any app opened that way is covered and closed."),
        Triple(MultiWindowBlock.ALWAYS, "Always block",
            "Any app opened that way is covered and closed. Calls still work."),
    )
    Column {
        // Same heading style as "New apps" and "Alerts" in this sheet.
        Text(
            "Pop-up and split-screen view",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(bottom = Spacing.xs),
        )
        CupertinoCard {
            options.forEachIndexed { index, (option, title, subtitle) ->
                CupertinoListRow(
                    title = title,
                    subtitle = subtitle,
                    showDivider = index < options.lastIndex,
                    onClick = { onSelect(option) },
                    trailing = {
                        if (option == value) {
                            Icon(Icons.Filled.Check, contentDescription = "Selected", tint = AppTheme.colors.accent)
                        }
                    },
                )
            }
        }
    }
}

@Composable
internal fun AlertRow(title: String, subtitle: String, checked: Boolean, showDivider: Boolean = true, onChange: (Boolean) -> Unit) {
    CupertinoListRow(
        title = title,
        subtitle = subtitle,
        showDivider = showDivider,
        trailing = { CupertinoSwitch(checked = checked, onCheckedChange = onChange) },
    )
}
