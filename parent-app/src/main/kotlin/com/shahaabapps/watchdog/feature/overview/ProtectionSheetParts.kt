package com.shahaabapps.watchdog.feature.overview

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.shahaabapps.core.model.MultiWindowBlock
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.CupertinoListRow
import com.shahaabapps.core.ui.components.CupertinoSwitch
import com.shahaabapps.core.ui.components.OkChoiceDot
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R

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
        Triple(MultiWindowBlock.OFF, str(R.string.p_allow_pop_ups),
            str(R.string.p_apps_can_open_in_a_pop_up_split)),
        Triple(MultiWindowBlock.FOCUS, str(R.string.p_block_during_focus_times),
            str(R.string.p_during_bedtime_and_school_any_app)),
        Triple(MultiWindowBlock.ALWAYS, str(R.string.p_always_block),
            str(R.string.p_any_app_opened_that_way_is_covered)),
    )
    Column {
        // Same heading style as "New apps" and "Alerts" in this sheet.
        Text(
            str(R.string.p_pop_up_and_split_screen_view),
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
                    trailing = { OkChoiceDot(option == value) },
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
