package com.shahaabapps.watchdog.feature.usage

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.CupertinoSwitch
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.kids.LocalDeviceSwitch

private const val QUARTER_HOUR = 15
private const val HALF_HOUR = 30
private const val ONE_HOUR = 60
private const val TWO_HOURS = 120

/** The daily limits offered as chips, shortest first, then no limit. Any other time is set on the bar under them. */
internal val LIMIT_CHIPS: List<Int?> = listOf(QUARTER_HOUR, HALF_HOUR, ONE_HOUR, TWO_HOURS, null)

/** What a chip says: "15 m", "1 h", "No limit". */
internal fun limitChipLabel(limit: Int?): String = when (limit) {
    null -> str(R.string.p_no_limit)
    QUARTER_HOUR -> str(R.string.py_15_m)
    HALF_HOUR -> str(R.string.py_30_m)
    ONE_HOUR -> str(R.string.py_1_h)
    TWO_HOURS -> str(R.string.py_2_h)
    else -> formatDuration(limit)
}

private val CARD_SHAPE = RoundedCornerShape(24.dp)
private val CHIP_SHAPE = RoundedCornerShape(17.dp)
private val OPEN_TITLE = OkType.label.copy(fontSize = 18.sp, lineHeight = 22.sp, fontWeight = OkWeight.Title)
private val OPEN_LINE = OkType.small.copy(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal)
private val HEADING = OkType.label.copy(fontSize = 20.sp, lineHeight = 24.sp, fontWeight = OkWeight.Title)
private val CHIP_WORDS = OkType.label.copy(fontSize = 15.sp, lineHeight = 17.sp)

/**
 * Whether the app can be opened, as one switch: "Open" (or "Closed") over the
 * sentence that says what the whole rule does. Closing keeps the limit and hours
 * for when it is opened again. Held, it explains itself.
 */
@OptIn(ExperimentalFoundationApi::class)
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
    val on = str(R.string.p_on)
    val off = str(R.string.p_off)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(CARD_SHAPE)
            .background(AppTheme.colors.soft)
            .combinedClickable(
                role = Role.Switch,
                onLongClickLabel = str(R.string.p_what_is_this),
                onLongClick = onHelp,
                onClick = { onPick(if (open) Access.BLOCKED else Access.ALLOWED) },
            )
            .semantics {
                toggleableState = ToggleableState(open)
                stateDescription = if (open) on else off
            }
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                if (open) str(R.string.p_open) else str(R.string.p_closed),
                style = OPEN_TITLE,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(sentence, style = OPEN_LINE, color = AppTheme.colors.secondaryLabel, modifier = Modifier.padding(top = 2.dp))
        }
        CupertinoSwitch(checked = open, onCheckedChange = null)
    }
}

/**
 * "Time a day": the heading, then the daily limit as five equal chips. While the app
 * is closed none is chosen and none can be tapped (the limit is kept for when it opens).
 */
@Composable
internal fun LimitChips(limit: Int?, enabled: Boolean, onPick: (Int?) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.padding(top = 8.dp)) {
        Text(
            str(R.string.p_time_a_day),
            style = HEADING,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.semantics { heading() },
        )
        // A child with several devices: the rule is shared, the minutes are not.
        if (LocalDeviceSwitch.current != null) {
            Text(
                str(R.string.py_the_same_rule_on_every_device),
                style = OkType.small.copy(fontSize = 14.5.sp, lineHeight = 19.sp),
                color = AppTheme.colors.secondaryLabel,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(top = 12.dp).fillMaxWidth().selectableGroup(),
        ) {
            LIMIT_CHIPS.forEach { option ->
                LimitChip(
                    label = limitChipLabel(option),
                    selected = enabled && limit == option,
                    enabled = enabled,
                    onClick = { onPick(option) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** One of the five: white with a thin edge, the page's ink once chosen. 52 tall. */
@Composable
private fun LimitChip(label: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val fill = if (selected) MaterialTheme.colorScheme.onBackground else AppTheme.colors.card
    val ink = if (selected) AppTheme.colors.groupedBackground else MaterialTheme.colorScheme.onBackground
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(52.dp)
            .clip(CHIP_SHAPE)
            .background(fill)
            .then(if (selected) Modifier else Modifier.border(1.5.dp, AppTheme.colors.separator, CHIP_SHAPE))
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 3.dp),
    ) {
        Text(label, style = CHIP_WORDS, color = ink, textAlign = TextAlign.Center, maxLines = 2)
    }
}
