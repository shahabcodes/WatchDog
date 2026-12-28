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
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Whatshot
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

/** The phone reports battery temperature in tenths of a degree. */
private const val TENTHS_PER_DEGREE = 10f

/** Battery temperature as tenths of °C → "25.3°C". */
internal fun tempLabel(tenthsC: Int): String =
    String.format(Locale.getDefault(), "%.1f°C", tenthsC / TENTHS_PER_DEGREE)

/** Child device temperature: current reading plus the hourly history, like Battery. */
@Composable
internal fun TemperatureCard(currentTenthsC: Int, stats: BatteryStats?) {
    // Prefer the fine-grained temperature series; fall back to the hourly battery
    // samples' temperature (older data) if the finer series isn't present yet.
    val samples = remember(stats?.temperatureHistory, stats?.hourly) {
        val fine = stats?.temperatureHistory.orEmpty().filter { it.tempTenthsC > 0 }
        fine.ifEmpty { stats?.hourly.orEmpty().filter { it.tempTenthsC > 0 } }
    }
    // Prefer the live heartbeat reading; fall back to the newest hourly sample.
    val current = if (currentTenthsC > 0) currentTenthsC else samples.lastOrNull()?.tempTenthsC ?: 0
    if (current <= 0) return
    val clock = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }
    val peak = samples.maxByOrNull { it.tempTenthsC }
    // Capture composable colours into plain locals so the non-composable tint()
    // helper can read them.
    val hotColor = AppTheme.colors.destructive
    val warmColor = AppTheme.colors.warn
    val normalColor = AppTheme.colors.accent
    fun tint(tenths: Int) = when {
        tenths >= 450 -> hotColor
        tenths >= 400 -> warmColor
        else -> normalColor
    }
    val status = when {
        current >= 450 -> str(R.string.p_running_hot)
        current >= 400 -> str(R.string.p_warm)
        else -> str(R.string.p_normal)
    }
    // Scale the bars across a 10–50 °C window.
    val floor = 100
    val ceil = 500
    fun frac(t: Int) = ((t - floor).toFloat() / (ceil - floor)).coerceIn(0.04f, 1f)
    var expanded by remember { mutableStateOf(false) }

    CupertinoCard {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            val hasHistory = samples.isNotEmpty()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = if (hasHistory) Modifier.clickable { expanded = !expanded } else Modifier,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(tint(current).copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Thermostat, contentDescription = null, tint = tint(current))
                }
                Column(modifier = Modifier.weight(1f).padding(start = Spacing.md)) {
                    Text(
                        tempLabel(current),
                        fontFamily = AppFonts.display,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 30.sp,
                        color = tint(current),
                    )
                    Text(status, style = MaterialTheme.typography.bodyMedium, color = AppTheme.colors.secondaryLabel)
                }
                if (hasHistory) {
                    Icon(
                        if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (expanded) str(R.string.p_collapse) else str(R.string.p_expand),
                        tint = AppTheme.colors.secondaryLabel,
                    )
                }
            }
            peak?.takeIf { it.tempTenthsC > 0 }?.let { p ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Filled.Whatshot,
                        contentDescription = null,
                        tint = tint(p.tempTenthsC),
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        str(R.string.p_peak_x_at_x, tempLabel(p.tempTenthsC), clock.format(Date(p.atMillis))),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(start = Spacing.sm),
                    )
                }
            }
            if (!hasHistory) {
                Text(
                    str(R.string.p_collecting_history),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppTheme.colors.secondaryLabel,
                )
            }
            if (hasHistory) {
                Text(
                    str(R.string.p_recent_temperature),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = AppTheme.colors.accent,
                )
                Row(modifier = Modifier.fillMaxWidth().height(64.dp)) {
                    Column(
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier.fillMaxHeight().padding(end = 6.dp),
                    ) {
                        Text("50°", style = MaterialTheme.typography.labelSmall, color = AppTheme.colors.secondaryLabel)
                        Text("30°", style = MaterialTheme.typography.labelSmall, color = AppTheme.colors.secondaryLabel)
                        Text("10°", style = MaterialTheme.typography.labelSmall, color = AppTheme.colors.secondaryLabel)
                    }
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    ) {
                        samples.forEach { sample ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(fraction = frac(sample.tempTenthsC))
                                    .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                                    .background(tint(sample.tempTenthsC)),
                            )
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        clock.format(Date(samples.first().atMillis)),
                        style = MaterialTheme.typography.labelSmall,
                        color = AppTheme.colors.secondaryLabel,
                    )
                    Text(
                        str(R.string.p_now_x, tempLabel(current)),
                        style = MaterialTheme.typography.labelSmall,
                        color = AppTheme.colors.secondaryLabel,
                    )
                }
            }
            if (expanded && hasHistory) {
                HorizontalDivider(color = AppTheme.colors.separator, modifier = Modifier.padding(top = 4.dp))
                val reversed = samples.asReversed()
                reversed.forEachIndexed { i, sample ->
                    val prev = reversed.getOrNull(i + 1)
                    val delta = prev?.let { sample.tempTenthsC - it.tempTenthsC }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                        Text(
                            clock.format(Date(sample.atMillis)),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        if (delta != null && delta != 0) {
                            Text(
                                String.format(Locale.getDefault(), "%+.1f°", delta / 10f),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (delta > 0) AppTheme.colors.warn else AppTheme.colors.secondaryLabel,
                                modifier = Modifier.padding(end = Spacing.sm),
                            )
                        }
                        Text(
                            tempLabel(sample.tempTenthsC),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = tint(sample.tempTenthsC),
                        )
                    }
                }
            }
        }
    }
}
