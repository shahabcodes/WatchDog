package com.shahaabapps.watchdog.feature.usage

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.components.AppIcon
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.CupertinoListRow
import com.shahaabapps.core.ui.components.StatusChip
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing

/** One app in the list: icon, name, today's use against its limit, a usage bar and its status. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AppCard(
    row: AppRow,
    /** An approved ask lets it through until then (0 = none). */
    allowedUntilMillis: Long,
    showInstalled: Boolean,
    fraction: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    CupertinoCard(modifier = modifier, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIcon(base64 = row.app.icon, label = row.app.label, size = 40.dp, modifier = Modifier.padding(end = Spacing.md))
            Column(modifier = Modifier.weight(1f)) {
                // Name and a short usage figure share the top line, and the status
                // chip sits under the bar, so nothing overlaps at large font sizes.
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = row.app.label.ifBlank { row.app.packageName },
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = if (row.usageKnown) usageLabel(row.minutes, row.rule?.dailyLimitMinutes.takeIf { !row.blocked }) else "–",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = AppTheme.colors.secondaryLabel,
                        maxLines = 1,
                        modifier = Modifier.padding(start = Spacing.sm),
                    )
                }
                // Relative usage bar (busiest app fills the track) — prototype style.
                Box(
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(AppTheme.colors.separator),
                ) {
                    if (fraction > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(AppTheme.colors.accent),
                        )
                    }
                }
                val status: Pair<String, Color>? = appStatus(row, allowedUntilMillis)?.let { (text, tone) ->
                    text to when (tone) {
                        StatusTone.ALLOWED -> AppTheme.colors.success
                        StatusTone.BLOCKED -> AppTheme.colors.destructive
                        StatusTone.SUPERVISED -> AppTheme.colors.gold
                        StatusTone.RESTRICTED -> AppTheme.colors.accent
                    }
                }
                val installed = showInstalled && row.app.installedAtMillis > 0
                if (status != null || installed) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(top = 6.dp),
                    ) {
                        status?.let { (text, color) -> StatusChip(text = text, color = color) }
                        if (installed) {
                            Text(
                                text = "Installed ${dateLabel(row.app.installedAtMillis)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = AppTheme.colors.secondaryLabel,
                                modifier = Modifier.align(Alignment.CenterVertically),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Top of the list while any app is watched: opens all its screenshots. */
@Composable
internal fun WatchedCard(apps: Int, shotsToday: Int, onClick: () -> Unit) {
    CupertinoCard(onClick = onClick) {
        CupertinoListRow(
            title = "Supervised apps",
            subtitle = watchedSubtitle(apps, shotsToday),
            leadingIcon = Icons.Filled.Visibility,
            showDivider = false,
            trailing = {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = AppTheme.colors.secondaryLabel)
            },
        )
    }
}
