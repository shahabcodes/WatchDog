package com.shahaabapps.watchdog.feature.usage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import com.shahaabapps.core.model.ChildLocks
import com.shahaabapps.core.model.PictureCheck
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.components.CupertinoSwitch
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R

/**
 * Check pictures: its switch, and with it on, how strict the check is and how
 * long the app then stays closed. Saved together on Done.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PicturesBox(
    on: Boolean,
    level: Int,
    holdMinutes: Int,
    onDone: (on: Boolean, level: Int, holdMinutes: Int) -> Unit,
    onHelp: () -> Unit,
    onDismiss: () -> Unit,
) {
    var checking by remember { mutableStateOf(on) }
    var strictness by remember { mutableIntStateOf(PictureCheck.level(level)) }
    var hold by remember { mutableIntStateOf(holdMinutes) }

    RuleBox(
        title = str(R.string.p_check_pictures),
        onDismiss = onDismiss,
        onHelp = onHelp,
        line = ruleHelpLine(RuleHelp.PICTURES, ""),
        trailing = {
            CupertinoSwitch(
                checked = checking,
                onCheckedChange = { checking = it },
                modifier = Modifier.semantics { contentDescription = str(R.string.p_check_pictures) },
            )
        },
    ) {
        if (checking) {
            BoxLabel(str(R.string.p_how_strict))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.selectableGroup()) {
                PictureCheck.LEVELS.forEach { (value, text) ->
                    RuleChip(
                        selected = strictness == value,
                        onClick = { strictness = value },
                        label = text.first,
                        modifier = Modifier.semantics { role = Role.RadioButton },
                    )
                }
            }
            Text(
                PictureCheck.LEVELS[strictness].second.second,
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.colors.secondaryLabel,
            )
            BoxLabel(str(R.string.p_how_long_closed))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.selectableGroup()) {
                // A time set on the phone that isn't one of the choices still shows as picked.
                (PictureCheck.HOLD_OPTIONS + hold).distinct().sorted().forEach { minutes ->
                    RuleChip(
                        selected = hold == minutes,
                        onClick = { hold = minutes },
                        label = ChildLocks.minutesLabel(minutes),
                        modifier = Modifier.semantics { role = Role.RadioButton },
                    )
                }
            }
        }
        CupertinoPrimaryButton(text = str(R.string.p_done), onClick = { onDone(checking, strictness, hold) })
    }
}
