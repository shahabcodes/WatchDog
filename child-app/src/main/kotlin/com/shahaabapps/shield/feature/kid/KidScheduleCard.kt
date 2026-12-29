package com.shahaabapps.shield.feature.kid

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.core.model.FocusWindow
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.AppText
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.DAYS_PER_WEEK
import com.shahaabapps.shield.R
import com.shahaabapps.shield.feature.rules.DAY_SHORT_NAMES
import com.shahaabapps.shield.feature.rules.WEEKDAYS
import com.shahaabapps.shield.feature.rules.WEEKEND
import com.shahaabapps.shield.feature.rules.clock

// Kid tabs follow Shield's Appearance setting (light or dark), see KidColors.
private val MUTED: Color @Composable get() = kidColors.muted

/**
 * "Bedtime and school", so the day is predictable: Bedtime and School always have a row
 * (saying "Off" when a parent has not turned one on), then the times the child added.
 * [focus] is null until they load, which is not "Off".
 */
@Composable
internal fun ScheduleCard(focus: FocusSettings?) {
    KidCard {
        KidLabel(str(R.string.kz_bedtime_and_school), modifier = Modifier.padding(top = 4.dp))
        if (focus == null) {
            Text(str(R.string.k_loading), color = MUTED, fontSize = 15.sp, modifier = Modifier.padding(vertical = 8.dp))
        } else {
            val rows = buildList {
                add(ScheduleLine(OkIcons.Moon, KidHues.Violet, str(R.string.k_bedtime), focus.bedtime))
                add(ScheduleLine(OkIcons.School, KidHues.Blue, str(R.string.k_school), focus.school))
                focus.schoolTimes.forEach { add(ScheduleLine(OkIcons.School, KidHues.Blue, str(R.string.kv_school_yours), it)) }
                focus.quietTimes.forEach { add(ScheduleLine(OkIcons.Head, KidHues.Violet, str(R.string.kv_quiet_time_yours), it)) }
            }
            rows.forEachIndexed { index, row ->
                KidRow(
                    title = row.name,
                    sub = scheduleLine(row.window),
                    leading = { KidIconBox(row.icon, row.hue) },
                    divider = index > 0,
                )
            }
        }
    }
}

private class ScheduleLine(val icon: ImageVector, val hue: KidHue, val name: String, val window: FocusWindow)

/** "9:00 PM to 7:00 AM, every day", or "Off" for a time that is not turned on. */
internal fun scheduleLine(window: FocusWindow): String =
    if (!window.enabled) {
        str(R.string.kv_off)
    } else {
        str(
            R.string.kv_x_to_x_days,
            clock(window.startMinute),
            clock(window.endMinute),
            daysLabel(window.days).lowercase(AppText.locale()),
        )
    }

/** Like the Rules tab's days label, but no days reads as nothing at all. */
private fun daysLabel(days: Set<Int>): String = when {
    days.size == DAYS_PER_WEEK -> str(R.string.k_every_day)
    days == WEEKDAYS -> str(R.string.k_weekdays)
    days == WEEKEND -> str(R.string.k_weekends)
    else -> days.sorted().joinToString(", ") { DAY_SHORT_NAMES.getOrElse(it) { "" } }
}
