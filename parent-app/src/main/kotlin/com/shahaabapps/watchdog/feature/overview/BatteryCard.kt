package com.shahaabapps.watchdog.feature.overview

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.shahaabapps.core.model.BatterySample
import com.shahaabapps.core.model.BatteryStats
import com.shahaabapps.core.ui.components.OkSheet
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.AppText
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.geofence.timeLabel
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import kotlin.math.roundToInt

/** "8 AM" in the app's language, for the start of the day's chart. */
internal fun hourLabel(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
    Instant.ofEpochMilli(millis).atZone(zone).toLocalTime().format(DateTimeFormatter.ofPattern("h a", AppText.locale()))

internal data class BatteryInsight(val charge: Boolean, val text: String)

/** A charge run is worth mentioning once it adds this many percent. */
private const val MIN_CHARGE_RISE_PERCENT = 10

/** An hour's drop of at least this many percent is called out as heavy use. */
private const val MIN_HEAVY_USE_DROP_PERCENT = 8

/** Plain-English battery insights from the hourly series: charge runs + heaviest drain. */
internal fun batteryInsights(
    hourly: List<BatterySample>,
    clock: SimpleDateFormat,
): List<BatteryInsight> {
    if (hourly.size < 2) return emptyList()
    fun t(ms: Long) = clock.format(Date(ms))
    val out = mutableListOf<BatteryInsight>()

    // Charge runs: a non-decreasing stretch with a net rise of at least 10%.
    var i = 0
    while (i < hourly.lastIndex) {
        if (hourly[i + 1].percent > hourly[i].percent) {
            var j = i
            while (j < hourly.lastIndex && hourly[j + 1].percent >= hourly[j].percent) j++
            val from = hourly[i].percent
            val to = hourly[j].percent
            if (to - from >= MIN_CHARGE_RISE_PERCENT) {
                out += BatteryInsight(true, str(R.string.pa_on_charge, t(hourly[i].atMillis), t(hourly[j].atMillis), from, to))
            }
            i = j
        } else {
            i++
        }
    }

    // Heaviest discharge between two consecutive readings.
    var maxDrop = 0
    var a: BatterySample? = null
    var b: BatterySample? = null
    for (k in 0 until hourly.lastIndex) {
        val d = hourly[k].percent - hourly[k + 1].percent
        if (d > maxDrop) { maxDrop = d; a = hourly[k]; b = hourly[k + 1] }
    }
    if (maxDrop >= MIN_HEAVY_USE_DROP_PERCENT && a != null && b != null) {
        out += BatteryInsight(false, str(R.string.pa_heaviest_use, t(a.atMillis), t(b.atMillis), maxDrop))
    }
    return out
}

/** How many evenly spaced readings the expanded battery card lists besides highest/lowest. */
private const val SPACED_READINGS = 4

/**
 * The expanded battery card's rows: "Highest", "Lowest", then a few readings
 * spread across the period (oldest first, unlabelled).
 */
internal fun batteryReadings(hourly: List<BatterySample>): List<Pair<String, BatterySample>> {
    if (hourly.isEmpty()) return emptyList()
    val high = hourly.maxBy { it.percent }
    val low = hourly.minBy { it.percent }
    val step = ((hourly.size - 1) / (SPACED_READINGS - 1)).coerceAtLeast(1)
    val spaced = (0 until hourly.size step step).map { hourly[it] }.take(SPACED_READINGS - 1) + hourly.last()
    return buildList {
        add(str(R.string.pa_highest) to high)
        if (low != high) add(str(R.string.pa_lowest) to low)
        spaced.distinct().forEach { add("" to it) }
    }
}

/** The newest reading counts as "now" for this long when the heartbeat brought none. */
private const val RECENT_READING_MS = 3 * 60 * 60_000L
private const val LOW_PERCENT = 15
private const val FULL_PERCENT = 100
private const val DRAIN_WORTH_SAYING = 0.5

/** How many hours the "hour by hour" sheets list, newest first. */
internal const val HOUR_ROWS = 6

/** The line of the battery chart, and of the tile above it. */
internal val BATTERY_LINE = Color(0xFF2F7BFF)

/** The battery level to show: the heartbeat's, or the newest hourly reading while it is still recent. */
internal fun batteryPercent(percentNow: Int, stats: BatteryStats?, now: Long = System.currentTimeMillis()): Int =
    percentNow.takeIf { it > 0 }
        ?: stats?.hourly?.maxByOrNull { it.atMillis }?.takeIf { now - it.atMillis < RECENT_READING_MS }?.percent
        ?: 0

/**
 * The battery tile: the level, whether it is charging or how fast it drains, and
 * when it was last charged. A tap opens the level hour by hour.
 */
@Composable
internal fun BatteryCard(
    percentNow: Int,
    charging: Boolean,
    drainPerHour: Double,
    stats: BatteryStats?,
    modifier: Modifier = Modifier,
) {
    // The heartbeat's reading can be missing (not readable yet) while the hourly
    // history has one: use the newest of those rather than "No recent reading".
    val percent = batteryPercent(percentNow, stats)
    val low = percent in 1..LOW_PERCENT && !charging
    val status = when {
        charging && percent >= FULL_PERCENT -> str(R.string.p_charged)
        charging -> str(R.string.p_charging)
        drainPerHour > DRAIN_WORTH_SAYING -> str(R.string.px_draining_x_an_hour, drainPerHour.roundToInt())
        percent > 0 -> str(R.string.p_on_battery)
        else -> str(R.string.p_no_recent_reading)
    }
    val lastCharged = stats?.takeIf { it.lastChargeEndMillis > 0 }
        ?.let { str(R.string.px_last_charged_x, relativeTime(it.lastChargeEndMillis)) }
    val hourly = stats?.hourly.orEmpty()
    var open by remember { mutableStateOf(false) }
    PhoneStat(
        icon = OkIcons.Battery,
        tint = Hue.GREEN.ink(AppTheme.colors.dark),
        value = if (percent > 0) "$percent%" else "—",
        lines = listOfNotNull(status, lastCharged),
        modifier = modifier,
        valueColor = if (low) AppTheme.colors.destructive else MaterialTheme.colorScheme.onSurface,
        opens = str(R.string.px_battery_hour_by_hour).takeIf { hourly.isNotEmpty() },
        onClick = { open = true },
    )
    if (open) {
        OkSheet(str(R.string.px_battery_hour_by_hour), onDismiss = { open = false }) {
            Spark(hourly.map { it.percent / FULL_PERCENT.toFloat() }, BATTERY_LINE)
            Column {
                hourly.takeLast(HOUR_ROWS).reversed().forEachIndexed { i, sample ->
                    HourRow(timeLabel(sample.atMillis), "${sample.percent}%", first = i == 0)
                }
            }
        }
    }
}

/** The day's battery as a line across the page, with where it starts and "Now" under it. */
@Composable
internal fun BatteryChart(hourly: List<BatterySample>) {
    if (hourly.size < 2) return
    Column {
        Spark(hourly.map { it.percent / FULL_PERCENT.toFloat() }, BATTERY_LINE)
        SparkAxis(hourLabel(hourly.first().atMillis), str(R.string.px_battery_today))
    }
}
