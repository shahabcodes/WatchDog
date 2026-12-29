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
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.watchdog.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/** The phone reports battery temperature in tenths of a degree. */
private const val TENTHS_PER_DEGREE = 10f

/** Battery temperature as tenths of °C → "25.3°C". */
internal fun tempLabel(tenthsC: Int): String =
    String.format(Locale.getDefault(), "%.1f°C", tenthsC / TENTHS_PER_DEGREE)

/** Battery temperature as tenths of °C → "25°", as the tile and its sheet say it. */
internal fun tempShort(tenthsC: Int): String = "${(tenthsC / TENTHS_PER_DEGREE).roundToInt()}°"

/** From here the phone is warm, and from here it is running hot (tenths of a degree). */
private const val WARM_TENTHS = 400
private const val HOT_TENTHS = 450

/** The chart runs from 20° at its foot to 42° at its top. */
private const val CHART_FLOOR_TENTHS = 200
private const val CHART_SPAN_TENTHS = 220f
private val TEMPERATURE_LINE = Color(0xFFF2487A)

/** The readings the temperature tile and its sheet are drawn from: the fine series, or the hourly one. */
internal fun temperatureSamples(stats: BatteryStats?): List<BatterySample> {
    val fine = stats?.temperatureHistory.orEmpty().filter { it.tempTenthsC > 0 }
    return fine.ifEmpty { stats?.hourly.orEmpty().filter { it.tempTenthsC > 0 } }
}

/**
 * The temperature tile: the reading now, a word for it, and the day's highest.
 * A tap opens the readings one by one.
 */
@Composable
internal fun TemperatureCard(currentTenthsC: Int, stats: BatteryStats?, modifier: Modifier = Modifier) {
    // Prefer the fine-grained temperature series; fall back to the hourly battery
    // samples' temperature (older data) if the finer series isn't present yet.
    val samples = remember(stats?.temperatureHistory, stats?.hourly) { temperatureSamples(stats) }
    // Prefer the live heartbeat reading; fall back to the newest hourly sample.
    val current = if (currentTenthsC > 0) currentTenthsC else samples.lastOrNull()?.tempTenthsC ?: 0
    val peak = samples.maxByOrNull { it.tempTenthsC }
    val status = when {
        current <= 0 -> str(R.string.p_no_recent_reading)
        current >= HOT_TENTHS -> str(R.string.p_running_hot)
        current >= WARM_TENTHS -> str(R.string.p_warm)
        else -> str(R.string.p_normal)
    }
    var open by remember { mutableStateOf(false) }
    PhoneStat(
        icon = OkIcons.Temperature,
        tint = Hue.CORAL.ink(AppTheme.colors.dark),
        value = if (current > 0) tempShort(current) else "—",
        lines = listOfNotNull(status, peak?.let { str(R.string.px_highest_today_x, tempShort(it.tempTenthsC)) }),
        modifier = modifier,
        valueColor = when {
            current >= HOT_TENTHS -> AppTheme.colors.destructive
            current >= WARM_TENTHS -> AppTheme.colors.warn
            else -> MaterialTheme.colorScheme.onSurface
        },
        opens = str(R.string.px_temperature_hour_by_hour).takeIf { samples.isNotEmpty() },
        onClick = { open = true },
    )
    if (open) {
        val clock = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }
        OkSheet(str(R.string.px_temperature_hour_by_hour), onDismiss = { open = false }) {
            Spark(samples.map { (it.tempTenthsC - CHART_FLOOR_TENTHS) / CHART_SPAN_TENTHS }, TEMPERATURE_LINE)
            Column {
                samples.takeLast(HOUR_ROWS).reversed().forEachIndexed { i, sample ->
                    HourRow(clock.format(Date(sample.atMillis)), tempShort(sample.tempTenthsC), first = i == 0)
                }
            }
        }
    }
}
