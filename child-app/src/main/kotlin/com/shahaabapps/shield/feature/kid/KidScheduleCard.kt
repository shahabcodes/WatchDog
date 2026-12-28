package com.shahaabapps.shield.feature.kid

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.DAYS_PER_WEEK
import com.shahaabapps.shield.R
import com.shahaabapps.shield.feature.rules.DAY_SHORT_NAMES
import com.shahaabapps.shield.feature.rules.WEEKDAYS
import com.shahaabapps.shield.feature.rules.WEEKEND
import com.shahaabapps.shield.feature.rules.clock

// Kid tabs follow Shield's Appearance setting (light or dark), see KidColors.
private val CARD: Color @Composable get() = kidColors.card
private val NAVY: Color @Composable get() = kidColors.ink
private val NAVY2: Color @Composable get() = kidColors.accent
private val MUTED: Color @Composable get() = kidColors.muted
private val CHIP: Color @Composable get() = kidColors.chip

/**
 * Shows the child's focus times (Bedtime / School) so the day is predictable.
 * [focus] is null until they load, which is not "No focus times yet."
 */
@Composable
internal fun ScheduleCard(focus: FocusSettings?, onRules: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(CARD).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(str(R.string.k_focus_times), color = MUTED, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        if (focus == null) {
            Text(str(R.string.k_loading), color = MUTED, fontSize = 13.sp)
        } else if (!focus.hasAnyFocusTime()) {
            Text(str(R.string.k_no_focus_times_yet), color = MUTED, fontSize = 13.sp)
        } else {
            if (focus.school.enabled) {
                ScheduleRow(Icons.Filled.School, str(
                    R.string.k_school,
                ), focus.school.startMinute, focus.school.endMinute, focus.school.days)
            }
            if (focus.bedtime.enabled) {
                ScheduleRow(Icons.Filled.Bedtime, str(
                    R.string.k_bedtime,
                ), focus.bedtime.startMinute, focus.bedtime.endMinute, focus.bedtime.days)
            }
            focus.schoolTimes.forEach { q ->
                ScheduleRow(Icons.Filled.School, str(R.string.k_school_you_added), q.startMinute, q.endMinute, q.days)
            }
            focus.quietTimes.forEach { q ->
                ScheduleRow(Icons.Filled.Bedtime, str(R.string.k_quiet_time_you_added), q.startMinute, q.endMinute, q.days)
            }
        }
        Text(
            str(R.string.k_see_all_rules),
            color = NAVY2,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            modifier = Modifier.clickable(onClick = onRules).padding(vertical = 2.dp),
        )
    }
}

@Composable
private fun ScheduleRow(icon: ImageVector, name: String, startMinute: Int, endMinute: Int, days: Set<Int>) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(CHIP),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = NAVY2, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(name, color = NAVY, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text("${clock(startMinute)} – ${clock(endMinute)} · ${daysLabel(days)}", color = MUTED, fontSize = 12.sp)
        }
    }
}

private fun FocusSettings.hasAnyFocusTime(): Boolean =
    bedtime.enabled || school.enabled || quietTimes.isNotEmpty() || schoolTimes.isNotEmpty()

/** Like the Rules tab's days label, but no days reads as nothing at all. */
private fun daysLabel(days: Set<Int>): String = when {
    days.size == DAYS_PER_WEEK -> str(R.string.k_every_day)
    days == WEEKDAYS -> str(R.string.k_weekdays)
    days == WEEKEND -> str(R.string.k_weekends)
    else -> days.sorted().joinToString(", ") { DAY_SHORT_NAMES.getOrElse(it) { "" } }
}
