package com.shahaabapps.watchdog.feature.focus

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.core.model.FocusWindow
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.StatusChip
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R

/** Compact summary card shown on the dashboard; tap to edit. */
@Composable
fun FocusCard(settings: FocusSettings?, onEdit: () -> Unit, zones: ChildZones = ChildZones(), childName: String = "") {
    CupertinoCard(onClick = onEdit) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            if (settings != null) DayStrip(settings)
            ZoneNote(zones, childName)
            FocusSummaryRow(
                icon = Icons.Filled.Bedtime,
                tint = BEDTIME_TINT,
                title = str(R.string.p_bedtime),
                window = settings?.bedtime,
            )
            FocusSummaryRow(
                icon = Icons.Filled.School,
                tint = SCHOOL_TINT,
                title = str(R.string.p_school),
                window = settings?.school,
            )
        }
    }
}

@Composable
private fun FocusSummaryRow(icon: ImageVector, tint: Color, title: String, window: FocusWindow?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(tint.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = tint)
        }
        Column(modifier = Modifier.weight(1f).padding(start = Spacing.md)) {
            Text(title, style = OkType.label.copy(fontSize = 16.sp), color = MaterialTheme.colorScheme.onSurface)
            Text(
                when {
                    window == null -> str(R.string.p_checking)
                    window.enabled -> "${clock(window.startMinute)} – ${clock(window.endMinute)} · ${daysSummary(window.days)}"
                    else -> str(R.string.p_tap_to_set_a_schedule)
                },
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.colors.secondaryLabel,
            )
        }
        StatusChip(
            text = when (window?.enabled) { null -> "…"; true -> str(R.string.p_on); false -> str(R.string.p_off) },
            color = if (window?.enabled == true) AppTheme.colors.success else AppTheme.colors.secondaryLabel,
        )
    }
}

/** "Times are Emma's time (Dubai)" — plus a warning when the phone is elsewhere. */
@Composable
private fun ZoneNote(zones: ChildZones, childName: String) {
    if (zones.home.isBlank()) return
    val who = childName.ifBlank { str(R.string.pb_your_child) }
    Column {
        Text(
            str(R.string.p_times_are_x_s_time_x, who, zoneCity(zones.home)),
            style = MaterialTheme.typography.bodySmall,
            color = AppTheme.colors.secondaryLabel,
        )
        if (zones.away) {
            Text(
                str(R.string.p_x_s_phone_is_on_x_time_tap_to, who, zoneCity(zones.phone)),
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.colors.destructive,
            )
        }
    }
}

/** Where the day strip starts: 4 AM, so a night's bedtime shows in one piece. */
private const val STRIP_START = 4 * 60
private const val DAY = 24 * 60
private val STRIP_NIGHT = Color(0xFF1E2A5E)
private val STRIP_SCHOOL = Color(0xFFF5B921)
private val STRIP_NOW = Color(0xFFE5484D)

/** The parts of a 4 AM to 4 AM day a window covers, as fractions of the strip's width. */
internal fun stripParts(window: FocusWindow): List<Pair<Float, Float>> {
    if (!window.enabled || window.startMinute == window.endMinute) return emptyList()
    val from = (window.startMinute - STRIP_START + DAY) % DAY
    val to = (window.endMinute - STRIP_START + DAY) % DAY
    val parts = if (from < to) listOf(from to to) else listOf(from to DAY, 0 to to)
    return parts.filter { it.first < it.second }.map { it.first / DAY.toFloat() to it.second / DAY.toFloat() }
}

/**
 * The day at a glance: bedtime in navy, school in yellow, the rest free, and a red
 * line for now. It shows the set times, whichever days they are on.
 */
@Composable
private fun DayStrip(settings: FocusSettings) {
    val now = remember { java.time.LocalTime.now().let { it.hour * 60 + it.minute } }
    val free = AppTheme.colors.accent.copy(alpha = 0.14f)
    Column(Modifier.clearAndSetSemantics { }) {
        Canvas(Modifier.fillMaxWidth().height(40.dp).clip(RoundedCornerShape(12.dp))) {
            drawRect(free)
            fun band(window: FocusWindow, color: Color) = stripParts(window).forEach { (a, b) ->
                drawRect(color, topLeft = Offset(size.width * a, 0f), size = Size(size.width * (b - a), size.height))
            }
            band(settings.school, STRIP_SCHOOL)
            band(settings.bedtime, STRIP_NIGHT)
            val x = size.width * (((now - STRIP_START + DAY) % DAY) / DAY.toFloat())
            drawRect(STRIP_NOW, topLeft = Offset(x - 1.dp.toPx(), 0f), size = Size(2.dp.toPx(), size.height))
        }
        Row(Modifier.fillMaxWidth().padding(top = 5.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf(
                "4 ${str(R.string.time_am)}",
                str(R.string.time_noon_label),
                "8 ${str(R.string.time_pm)}",
                "4 ${str(R.string.time_am)}",
            ).forEach {
                Text(it, style = OkType.small.copy(fontSize = 12.sp), color = AppTheme.colors.secondaryLabel)
            }
        }
    }
}
