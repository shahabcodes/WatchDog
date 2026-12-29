package com.shahaabapps.watchdog.feature.usage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.PictureCheck
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.components.CupertinoSegmentedControl
import com.shahaabapps.core.ui.components.OkSheet
import com.shahaabapps.core.ui.text.LockWords
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.watchdog.R

private val SHEET_LINE = OkType.small.copy(fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.Normal)

/**
 * "Pictures in Chrome", in a sheet over the app's page: how strict the check is, as
 * one three-part control with a line saying what the chosen part closes on, then how
 * long the app stays closed after it. Saved together on Done; closing the sheet any
 * other way leaves both as they were.
 */
@Composable
internal fun PicturesSheet(
    appLabel: String,
    level: Int,
    holdMinutes: Int,
    onDone: (level: Int, holdMinutes: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var strictness by remember { mutableIntStateOf(PictureCheck.level(level)) }
    var hold by remember { mutableIntStateOf(holdMinutes) }
    val levels = PictureCheck.LEVELS.map { it.first }

    OkSheet(title = str(R.string.py_pictures_in_x, appLabel), onDismiss = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CupertinoSegmentedControl(
                options = levels.map { LockWords.level(it).first },
                selectedIndex = levels.indexOf(strictness).coerceAtLeast(0),
                onSelect = { strictness = levels[it] },
                modifier = Modifier.fillMaxWidth(),
            )
            Text(LockWords.level(strictness).second, style = SHEET_LINE, color = AppTheme.colors.secondaryLabel)
            BoxLabel(str(R.string.py_stay_closed_for))
            // A time set on the phone that isn't one of the choices still shows as picked.
            val holds = (PictureCheck.HOLD_OPTIONS + hold).distinct().sorted()
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().selectableGroup()) {
                holds.forEachIndexed { index, minutes ->
                    RuleChip(
                        selected = hold == minutes,
                        onClick = { hold = minutes },
                        // The first says the unit for all of them: "1 min", then "5", "15".
                        label = if (index == 0) LockWords.minutes(minutes) else minutes.toString(),
                        tight = true,
                        modifier = Modifier.weight(1f).semantics { role = Role.RadioButton },
                    )
                }
            }
            PageNote(str(R.string.py_the_phone_looks_by_itself))
            CupertinoPrimaryButton(
                text = str(R.string.p_done),
                onClick = { onDone(strictness, hold) },
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}
