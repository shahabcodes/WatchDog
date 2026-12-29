package com.shahaabapps.watchdog.feature.overview

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.BatterySample
import com.shahaabapps.core.model.BatteryStats
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppFonts
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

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

/** Child device battery: level, charging/drain, last charge, and highest/lowest readings. */
@Composable
internal fun BatteryCard(
    percentNow: Int,
    charging: Boolean,
    drainPerHour: Double,
    stats: BatteryStats?,
) {
    // The heartbeat's reading can be missing (not readable yet) while the hourly
    // history has one: use the newest of those rather than "No recent reading".
    val percent = percentNow.takeIf { it > 0 }
        ?: stats?.hourly?.maxByOrNull { it.atMillis }
            ?.takeIf { System.currentTimeMillis() - it.atMillis < 3 * 60 * 60_000L }?.percent
        ?: 0
    val low = percent in 1..15 && !charging
    val valueColor = if (low) AppTheme.colors.destructive else AppTheme.colors.accent
    val status = when {
        charging && percent >= 100 -> str(R.string.p_charged)
        charging -> str(R.string.p_charging)
        drainPerHour > 0.5 -> str(R.string.pa_draining_about_x_hr, drainPerHour.roundToInt())
        percent > 0 -> str(R.string.p_on_battery)
        else -> str(R.string.p_no_recent_reading)
    }
    val clock = remember { SimpleDateFormat("h a", Locale.getDefault()) }
    val insights = remember(stats?.hourly) { batteryInsights(stats?.hourly.orEmpty(), clock) }
    // Only the hourly "drainage by time" chart/list hides on collapse; the summary,
    // last-charge line and insights stay visible.
    val hasHourly = stats?.hourly?.isNotEmpty() == true
    var expanded by remember { mutableStateOf(false) }
    CupertinoCard {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = if (hasHourly) Modifier.clickable { expanded = !expanded } else Modifier,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(AppTheme.colors.accent.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (charging) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryStd,
                        contentDescription = null,
                        tint = AppTheme.colors.accent,
                    )
                }
                Column(modifier = Modifier.weight(1f).padding(start = Spacing.md)) {
                    Text(
                        if (percent > 0) "$percent%" else "—",
                        fontFamily = AppFonts.display,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 30.sp,
                        color = valueColor,
                    )
                    Text(status, style = MaterialTheme.typography.bodyMedium, color = AppTheme.colors.secondaryLabel)
                }
                if (hasHourly) {
                    Icon(
                        if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (expanded) str(R.string.p_collapse) else str(R.string.p_expand),
                        tint = AppTheme.colors.secondaryLabel,
                    )
                }
            }
            // Last charge session.
            stats?.takeIf { it.lastChargeEndMillis > 0 }?.let { s ->
                val gained = (s.lastChargeToPercent - s.lastChargeFromPercent).coerceAtLeast(0)
                Text(
                    str(
                        R.string.pa_last_charged,
                        relativeTime(s.lastChargeEndMillis), gained, s.lastChargeFromPercent, s.lastChargeToPercent,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppTheme.colors.secondaryLabel,
                )
            }
            // Insights: heaviest-use window + charge sessions, from the hourly data.
            if (insights.isNotEmpty()) {
                insights.forEach { ins ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (ins.charge) Icons.Filled.BatteryChargingFull else Icons.Filled.TrendingDown,
                            contentDescription = null,
                            tint = if (ins.charge) AppTheme.colors.success else AppTheme.colors.warn,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            ins.text,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(start = Spacing.sm),
                        )
                    }
                }
            }
            // Hourly chart is always visible; the per-hour list is expand-only.
            stats?.hourly?.takeIf { it.isNotEmpty() }?.let { hourly ->
                Text(
                    str(
                        if (hourly.size == 1) R.string.pa_battery_level_last_hour else R.string.pa_battery_level_last_hours,
                        hourly.size,
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = AppTheme.colors.accent,
                )
                Row(modifier = Modifier.fillMaxWidth().height(64.dp)) {
                    // Y-axis labels.
                    Column(
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier.fillMaxHeight().padding(end = 6.dp),
                    ) {
                        Text("100%", style = MaterialTheme.typography.labelSmall, color = AppTheme.colors.secondaryLabel)
                        Text("50%", style = MaterialTheme.typography.labelSmall, color = AppTheme.colors.secondaryLabel)
                        Text("0%", style = MaterialTheme.typography.labelSmall, color = AppTheme.colors.secondaryLabel)
                    }
                    // Bars.
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    ) {
                        hourly.forEach { sample ->
                            val chargingBar = sample.percent >= 100
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(fraction = (sample.percent / 100f).coerceIn(0.04f, 1f))
                                    .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                                    .background(
                                        when {
                                            sample.percent <= 15 -> AppTheme.colors.destructive
                                            chargingBar -> AppTheme.colors.success
                                            else -> AppTheme.colors.accent
                                        },
                                    ),
                            )
                        }
                    }
                }
                // Time axis: first reading → now.
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        clock.format(Date(hourly.first().atMillis)),
                        style = MaterialTheme.typography.labelSmall,
                        color = AppTheme.colors.secondaryLabel,
                    )
                    Text(
                        str(R.string.pa_now_x, hourly.last().percent),
                        style = MaterialTheme.typography.labelSmall,
                        color = AppTheme.colors.secondaryLabel,
                    )
                }
                // Expanded: highest, lowest and a few readings across the period
                // (a 24-row hour-by-hour list was too long to read).
                if (expanded) {
                    HorizontalDivider(color = AppTheme.colors.separator, modifier = Modifier.padding(top = 4.dp))
                    batteryReadings(hourly).forEach { (label, sample) ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                            Text(
                                clock.format(Date(sample.atMillis)).let { at -> if (label.isEmpty()) at else "$label · $at" },
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                "${sample.percent}%",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (sample.percent <= 15) AppTheme.colors.destructive else AppTheme.colors.accent,
                            )
                        }
                    }
                }
            }
        }
    }
}
