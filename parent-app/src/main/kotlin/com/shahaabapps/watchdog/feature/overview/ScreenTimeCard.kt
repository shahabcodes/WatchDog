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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.AppIcon
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.text.AppText
import com.shahaabapps.core.ui.text.shortDuration
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppFonts
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R
import java.time.format.TextStyle as DayLetter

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

internal fun formatDuration(minutes: Int): String = shortDuration(minutes)

/** Average minutes a day over every day shown (days without use count as 0). */
internal fun weeklyAverage(days: List<DayUsage>): Int =
    if (days.isEmpty()) 0 else days.sumOf { it.minutes } / days.size

/** The tallest bar of "Last 7 days", the room the letters under the bars take, and the whole chart's height. */
private val WEEK_BAR_MAX = 96.dp
private val WEEK_LETTER_ROOM = 26.dp
private val WEEK_HEIGHT = 134.dp

/** The room at the end of the chart, where the average is written on its line. */
private val WEEK_END_ROOM = 44.dp
private val WEEK_BAR_LEAST = 4.dp
private val WEEK_TODAY = Color(0xFF2F7BFF)
private val WEEK_TEXT = OkType.small.copy(fontSize = 14.5.sp, lineHeight = 18.sp, fontWeight = FontWeight.Normal)

/** A chart with no day over an hour is still drawn against an hour, so a few minutes do not fill it. */
private const val WEEK_LEAST_TOP = 60
private const val DASH_ON = 6f
private const val DASH_OFF = 5f

/**
 * "Last 7 days" as the design draws it, straight on the sheet: seven bars with the day's letter
 * under each, today's in blue, and a dashed line across at the daily average with the average
 * written at its end.
 */
@Composable
internal fun WeeklyTrendChart(days: List<DayUsage>) {
    val top = maxOf(days.maxOfOrNull { it.minutes } ?: 0, WEEK_LEAST_TOP)
    val average = weeklyAverage(days)
    val line = AppTheme.colors.strongLine
    val up = WEEK_LETTER_ROOM + WEEK_BAR_MAX * (average.toFloat() / top).coerceIn(0f, 1f)
    Box(Modifier.fillMaxWidth().height(WEEK_HEIGHT)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier.fillMaxWidth().fillMaxHeight().padding(end = WEEK_END_ROOM),
        ) {
            days.forEach { day -> WeekBar(day, top, if (day.isToday) WEEK_TODAY else line, Modifier.weight(1f)) }
        }
        // The average: a dashed line over the bars, its number on the sheet's own colour at the end.
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(bottom = up)
                .height(2.dp)
                .drawBehind {
                    drawLine(
                        line,
                        Offset(0f, size.height / 2f),
                        Offset(size.width, size.height / 2f),
                        strokeWidth = size.height,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(DASH_ON.dp.toPx(), DASH_OFF.dp.toPx())),
                    )
                },
        )
        Text(
            formatDuration(average),
            style = WEEK_TEXT.copy(fontWeight = FontWeight.SemiBold),
            color = AppTheme.colors.secondaryLabel,
            maxLines = 1,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = up - 8.dp)
                .background(AppTheme.colors.card)
                .padding(start = 6.dp),
        )
    }
}

/** One day: its bar standing on the letter of the day. */
@Composable
private fun WeekBar(day: DayUsage, top: Int, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxHeight(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Bottom,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(maxOf(WEEK_BAR_LEAST, WEEK_BAR_MAX * (day.minutes.toFloat() / top).coerceIn(0f, 1f)))
                .clip(RoundedCornerShape(8.dp))
                .background(color),
        )
        Text(
            day.date.dayOfWeek.getDisplayName(DayLetter.NARROW, AppText.locale()),
            style = if (day.isToday) WEEK_TEXT.copy(fontWeight = FontWeight.SemiBold) else WEEK_TEXT,
            color = if (day.isToday) MaterialTheme.colorScheme.onSurface else AppTheme.colors.secondaryLabel,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.height(WEEK_LETTER_ROOM).padding(top = 6.dp),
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
