package com.shahaabapps.watchdog.feature.focus

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.core.model.FocusWindow
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.StatusChip
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing

/** Compact summary card shown on the dashboard; tap to edit. */
@Composable
fun FocusCard(settings: FocusSettings?, onEdit: () -> Unit, zones: ChildZones = ChildZones(), childName: String = "") {
    CupertinoCard(onClick = onEdit) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            ZoneNote(zones, childName)
            FocusSummaryRow(
                icon = Icons.Filled.Bedtime,
                tint = BEDTIME_TINT,
                title = "Bedtime",
                window = settings?.bedtime,
            )
            FocusSummaryRow(
                icon = Icons.Filled.School,
                tint = SCHOOL_TINT,
                title = "School",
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
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                when {
                    window == null -> "Checking…"
                    window.enabled -> "${clock(window.startMinute)} – ${clock(window.endMinute)} · ${daysSummary(window.days)}"
                    else -> "Tap to set a schedule"
                },
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.colors.secondaryLabel,
            )
        }
        StatusChip(
            text = when (window?.enabled) { null -> "…"; true -> "On"; false -> "Off" },
            color = if (window?.enabled == true) AppTheme.colors.success else AppTheme.colors.secondaryLabel,
        )
    }
}

/** "Times are Emma's time (Dubai)" — plus a warning when the phone is elsewhere. */
@Composable
private fun ZoneNote(zones: ChildZones, childName: String) {
    if (zones.home.isBlank()) return
    val who = childName.ifBlank { "your child" }
    Column {
        Text(
            "Times are $who's time (${zoneCity(zones.home)})",
            style = MaterialTheme.typography.bodySmall,
            color = AppTheme.colors.secondaryLabel,
        )
        if (zones.away) {
            Text(
                "$who's phone is on ${zoneCity(zones.phone)} time · tap to change",
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.colors.destructive,
            )
        }
    }
}
