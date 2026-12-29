package com.shahaabapps.watchdog.feature.overview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.AppIcon
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppFonts
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.util.MINUTES_PER_HOUR

/** Screen-time card: big number, vs-yesterday delta, 7-day sparkline, stacked bar, app rows. */
@Composable
internal fun ScreenTimeCard(totalMinutes: Int, yesterdayMinutes: Int?, weekMinutes: List<Int>, apps: List<AppUsageItem>) {
    CupertinoCard {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(str(
                        R.string.p_screen_time_today,
                    ), style = MaterialTheme.typography.bodySmall, color = AppTheme.colors.secondaryLabel)
                    Text(
                        formatDuration(totalMinutes),
                        fontFamily = AppFonts.display,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 38.sp,
                        color = AppTheme.colors.accent,
                    )
                    yesterdayMinutes?.let { y ->
                        val diff = totalMinutes - y
                        val label = when {
                            diff == 0 -> str(R.string.p_same_as_yesterday)
                            diff < 0 -> str(R.string.p_x_less_than_yesterday, formatDuration(-diff))
                            else -> str(R.string.p_x_more_than_yesterday, formatDuration(diff))
                        }
                        Text(
                            label,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (diff <= 0) AppTheme.colors.accent else AppTheme.colors.warn,
                        )
                    }
                }
                if (weekMinutes.any { it > 0 }) {
                    val max = (weekMinutes.maxOrNull() ?: 1).coerceAtLeast(1)
                    val restBar = restBarColor()
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.height(52.dp),
                    ) {
                        weekMinutes.forEachIndexed { i, m ->
                            val isToday = i == weekMinutes.lastIndex
                            Box(
                                modifier = Modifier
                                    .width(10.dp)
                                    .fillMaxHeight(fraction = (m.toFloat() / max).coerceIn(0.08f, 1f))
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (isToday) AppTheme.colors.accent else restBar),
                            )
                        }
                    }
                }
            }
            if (apps.isNotEmpty()) {
                val sumTop = apps.sumOf { it.minutes }
                val other = (totalMinutes - sumTop).coerceAtLeast(0)
                Row(modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(50))) {
                    apps.forEachIndexed { i, a ->
                        Box(modifier = Modifier.weight(a.minutes.toFloat().coerceAtLeast(0.01f)).fillMaxHeight().background(usageColor(i)))
                    }
                    if (other > 0) {
                        val otherColor = AppTheme.colors.separator.copy(alpha = 0.5f)
                        Box(modifier = Modifier.weight(other.toFloat()).fillMaxHeight().background(otherColor))
                    }
                }
                apps.forEachIndexed { i, item ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(10.dp).clip(RoundedCornerShape(50)).background(usageColor(i)))
                        AppIcon(base64 = item.iconBase64, label = item.label, size = 28.dp, modifier = Modifier.padding(start = Spacing.sm))
                        Text(
                            item.label,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(start = Spacing.sm),
                        )
                        Text(
                            formatDuration(item.minutes),
                            style = MaterialTheme.typography.bodySmall,
                            color = AppTheme.colors.secondaryLabel,
                        )
                    }
                }
            } else {
                Text(
                    str(R.string.p_no_app_usage_recorded_today_yet),
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppTheme.colors.secondaryLabel,
                )
            }
        }
    }
}

/**
 * The i-th app's colour in the screen-time bar. The first follows the theme's
 * accent: fixed navy vanished on the dark card.
 */
@Composable
private fun usageColor(i: Int): Color = if (i % USAGE_PALETTE.size == 0) AppTheme.colors.accent else USAGE_PALETTE[i % USAGE_PALETTE.size]

// Navy shades + the brand gold + a neutral grey, so per-app bars stay
// distinguishable without introducing a third brand colour.
private val USAGE_PALETTE = listOf(
    Color(0xFF012169), // navy (accent)
    Color(0xFFF5B83D), // gold
    Color(0xFF1E4FB0), // mid navy
    Color(0xFF86A6E8), // light navy
    Color(0xFF8A919E), // neutral grey
)

internal fun formatDuration(minutes: Int): String {
    val h = minutes / MINUTES_PER_HOUR
    val m = minutes % MINUTES_PER_HOUR
    return when {
        h > 0 && m > 0 -> "${h}h ${m}m"
        h > 0 -> "${h}h"
        else -> "${m}m"
    }
}

private val WEEK_LETTERS = listOf("M", "T", "W", "T", "F", "S", "S")

/** Average minutes a day over every day shown (days without use count as 0). */
internal fun weeklyAverage(days: List<DayUsage>): Int =
    if (days.isEmpty()) 0 else days.sumOf { it.minutes } / days.size

/** The tallest bar in the This week chart; the value label sits in a band above it. */
private val WEEK_BAR_MAX = 96.dp
private val WEEK_VALUE_BAND = 26.dp

@Composable
internal fun WeeklyTrendChart(days: List<DayUsage>) {
    val max = (days.maxOfOrNull { it.minutes } ?: 0).coerceAtLeast(1)
    val total = days.sumOf { it.minutes }
    // Over every day shown: dividing by the days with data made 2 days of use
    // read as a 16-hour daily average under a 7-day chart.
    val average = weeklyAverage(days)
    val restBar = restBarColor()

    CupertinoCard {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        str(if (days.size == 1) R.string.pa_daily_average_over_x_day else R.string.pa_daily_average_over_x_days, days.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppTheme.colors.secondaryLabel,
                    )
                    Text(
                        formatDuration(average),
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Text(
                    str(R.string.pa_x_total, formatDuration(total)),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppTheme.colors.secondaryLabel,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                // Bars and their values share one fixed-height area, so a value
                // label can't push its day letter down (the tallest days lost theirs).
                Row(
                    modifier = Modifier.fillMaxWidth().height(WEEK_BAR_MAX + WEEK_VALUE_BAND),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    days.forEach { day ->
                        WeekBar(day, max, if (day.isToday) AppTheme.colors.accent else restBar, Modifier.weight(1f))
                    }
                }
                // Day letters in their own row, on one baseline.
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    days.forEach { day ->
                        Text(
                            WEEK_LETTERS[day.date.dayOfWeek.value - 1],
                            fontSize = 11.sp,
                            fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Normal,
                            color = if (day.isToday) AppTheme.colors.accent else AppTheme.colors.secondaryLabel,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekBar(day: DayUsage, max: Int, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxHeight(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Bottom,
    ) {
        if (day.minutes > 0) {
            Text(
                formatDuration(day.minutes),
                fontSize = 9.sp,
                lineHeight = 10.sp,
                color = AppTheme.colors.secondaryLabel,
                textAlign = TextAlign.Center,
                maxLines = 2,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(WEEK_BAR_MAX * (day.minutes.toFloat() / max).coerceIn(0.03f, 1f))
                .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 3.dp, bottomEnd = 3.dp))
                .background(color),
        )
    }
}

/**
 * Colour for the bars that aren't today. Strong enough for 3:1 against the card
 * in both themes (a faint tint, or the separator grey, all but vanished in dark).
 */
@Composable
private fun restBarColor(): Color {
    val dark = AppTheme.colors.card.luminance() < 0.5f
    return AppTheme.colors.accent.copy(alpha = if (dark) 0.6f else 0.3f)
}
