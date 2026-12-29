package com.shahaabapps.watchdog.feature.usage

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.CupertinoSwitch
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R

/** The daily limits offered as chips, shortest first, then no limit. */
internal val LIMIT_CHIPS: List<Int?> = LIMIT_OPTIONS.filterNotNull() + null

private const val OFF_ALPHA = 0.58f
private val OPEN_TITLE = OkType.label.copy(fontSize = 18.sp, fontWeight = OkWeight.Title)
private val OPEN_LINE = OkType.small.copy(fontSize = 15.sp, fontWeight = FontWeight.Normal)

/** How many chips show before the row has to scroll, on a narrow phone. */
private const val CHIPS_IN_VIEW = 3

/**
 * Whether the app can be opened, as one switch; while it can, a second switch
 * says whether screenshots are taken. Closing keeps the limit and times for
 * when it is opened again.
 */
@Composable
internal fun OpenCard(
    access: Access,
    /** What the whole rule does, in a sentence: "YouTube: 1 hour a day, not from 9 pm to 7 am." */
    sentence: String,
    onPick: (Access) -> Unit,
    onHelp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val open = access != Access.BLOCKED
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(AppTheme.colors.soft)) {
        SwitchRow(
            title = str(R.string.p_open),
            line = sentence,
            checked = open,
            onChange = { onPick(if (it) Access.ALLOWED else Access.BLOCKED) },
            trailing = { HelpMark(onClick = onHelp, about = str(R.string.p_open)) },
        )
        if (open) {
            Box(Modifier.padding(start = 16.dp).fillMaxWidth().height(1.dp).background(AppTheme.colors.separator))
            SwitchRow(
                title = str(R.string.p_with_screenshots),
                line = if (access == Access.WATCHED) str(R.string.p_you_get_screenshots_while_its_open) else str(R.string.p_no_screenshots),
                checked = access == Access.WATCHED,
                onChange = { onPick(if (it) Access.WATCHED else Access.ALLOWED) },
            )
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    line: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .heightIn(min = 48.dp)
            .padding(start = 16.dp, end = 14.dp, top = 4.dp, bottom = 4.dp),
    ) {
        Column(Modifier.weight(1f)) {
            // The prototype's sizes on the lines the page already had: it must keep to one screen.
            Text(title, style = OPEN_TITLE, color = MaterialTheme.colorScheme.onBackground)
            Text(line, style = OPEN_LINE, color = AppTheme.colors.secondaryLabel)
        }
        trailing()
        CupertinoSwitch(checked = checked, onCheckedChange = null)
    }
}

/** "Time a day": the daily limit as chips, with one for any other time. Dimmed while the app is closed. */
@Composable
internal fun LimitChips(
    limit: Int?,
    enabled: Boolean,
    onPick: (Int?) -> Unit,
    onCustom: () -> Unit,
    onHelp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val custom = isCustomLimit(limit)
    // One row: the name, then the chips, which scroll sideways on a narrow phone
    // (a line of its own for the name would push the page past one screen).
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier.alpha(if (enabled) 1f else OFF_ALPHA)) {
        Text(
            str(R.string.p_time_a_day),
            style = OPEN_TITLE,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.semantics { heading() },
        )
        HelpMark(onClick = onHelp, about = str(R.string.p_time_a_day))
        val scroll = rememberScrollState()
        // The chosen time may be past the edge (3h, No limit, another time): bring it into view.
        LaunchedEffect(limit, scroll.maxValue) {
            if (LIMIT_CHIPS.indexOf(limit) !in 0 until CHIPS_IN_VIEW) scroll.scrollTo(scroll.maxValue)
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            modifier = Modifier.weight(1f).horizontalScroll(scroll).selectableGroup(),
        ) {
            LIMIT_CHIPS.forEach { option ->
                RuleChip(
                    selected = limit == option,
                    onClick = { onPick(option) },
                    label = limitLabel(option),
                    enabled = enabled,
                    modifier = Modifier.semantics { role = Role.RadioButton },
                )
            }
            RuleChip(
                selected = custom,
                onClick = onCustom,
                label = if (custom) limitLabel(limit) else str(R.string.p_other_2),
                enabled = enabled,
                modifier = Modifier.semantics { role = Role.RadioButton },
            )
        }
    }
}
