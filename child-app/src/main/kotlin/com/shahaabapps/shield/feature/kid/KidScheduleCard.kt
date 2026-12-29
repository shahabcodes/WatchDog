package com.shahaabapps.shield.feature.kid

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.core.model.FocusWindow
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.shield.DAYS_PER_WEEK
import com.shahaabapps.shield.R
import com.shahaabapps.shield.feature.rules.DAY_SHORT_NAMES
import com.shahaabapps.shield.feature.rules.WEEKDAYS
import com.shahaabapps.shield.feature.rules.WEEKEND
import com.shahaabapps.shield.feature.rules.clock

// Kid tabs follow Shield's Appearance setting (light or dark), see KidColors.
private val NAVY2: Color @Composable get() = kidColors.accent
private val MUTED: Color @Composable get() = kidColors.muted

/**
 * Shows the child's focus times (Bedtime / School) so the day is predictable.
 * [focus] is null until they load, which is not "No focus times yet."
 */
@Composable
internal fun ScheduleCard(focus: FocusSettings?, onRules: () -> Unit) {
    KidCard {
        KidLabel(str(R.string.kz_bedtime_and_school), modifier = Modifier.padding(top = 4.dp))
        if (focus == null) {
            Text(str(R.string.k_loading), color = MUTED, fontSize = 15.sp, modifier = Modifier.padding(vertical = 8.dp))
        } else if (!focus.hasAnyFocusTime()) {
            Text(str(R.string.k_no_focus_times_yet), color = MUTED, fontSize = 15.sp, modifier = Modifier.padding(vertical = 8.dp))
        } else {
            val rows = buildList {
                if (focus.bedtime.enabled) add(ScheduleLine(OkIcons.Moon, KidHues.Violet, str(R.string.k_bedtime), focus.bedtime))
                if (focus.school.enabled) add(ScheduleLine(OkIcons.School, KidHues.Blue, str(R.string.k_school), focus.school))
                focus.schoolTimes.forEach { add(ScheduleLine(OkIcons.School, KidHues.Blue, str(R.string.k_school_you_added), it)) }
                focus.quietTimes.forEach { add(ScheduleLine(OkIcons.Head, KidHues.Violet, str(R.string.k_quiet_time_you_added), it)) }
            }
            rows.forEachIndexed { index, row ->
                KidRow(
                    title = row.name,
                    sub = "${clock(row.window.startMinute)} – ${clock(row.window.endMinute)} · ${daysLabel(row.window.days)}",
                    leading = { KidIconBox(row.icon, row.hue) },
                    divider = index > 0,
                )
            }
        }
        Text(
            str(R.string.k_see_all_rules),
            color = NAVY2,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            modifier = Modifier
                .clip(Shapes.card)
                .clickable(role = Role.Button, onClick = onRules)
                .heightIn(min = 48.dp)
                .padding(horizontal = 2.dp, vertical = 14.dp),
        )
    }
}

private class ScheduleLine(val icon: ImageVector, val hue: KidHue, val name: String, val window: FocusWindow)

private fun FocusSettings.hasAnyFocusTime(): Boolean =
    bedtime.enabled || school.enabled || quietTimes.isNotEmpty() || schoolTimes.isNotEmpty()

/** Like the Rules tab's days label, but no days reads as nothing at all. */
private fun daysLabel(days: Set<Int>): String = when {
    days.size == DAYS_PER_WEEK -> str(R.string.k_every_day)
    days == WEEKDAYS -> str(R.string.k_weekdays)
    days == WEEKEND -> str(R.string.k_weekends)
    else -> days.sorted().joinToString(", ") { DAY_SHORT_NAMES.getOrElse(it) { "" } }
}
