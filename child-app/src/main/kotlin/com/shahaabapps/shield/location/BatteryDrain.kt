package com.shahaabapps.shield.location

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager

/** Reads the battery's level, plug state, temperature and charge counter. */
internal class BatteryReadings(private val context: Context) {

    /** Current battery level 0-100, or 0 if unavailable. */
    fun percent(): Int {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager ?: return 0
        val pct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        return if (pct in 1..100) pct else 0
    }

    /**
     * Whether the device is plugged into power. Uses the sticky battery intent's
     * EXTRA_PLUGGED, which stays true at 100%/Full (unlike isCharging(), which can
     * read false when the battery is full while still plugged in — that would
     * falsely look like an unplug and end the charge session early).
     */
    fun isPlugged(): Boolean = runCatching {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        (intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
    }.getOrDefault(false)

    /** Battery temperature in tenths of °C from the sticky battery intent; 0 if unknown. */
    fun tempTenths(): Int = runCatching {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val t = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        if (t in 1..1000) t else 0 // plausible 0.1–100.0 °C
    }.getOrDefault(0)

    /** Remaining charge in µAh (fine-grained), or -1 when the device doesn't report it. */
    fun chargeCounterUah(): Int {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager ?: return -1
        val v = runCatching {
            bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
        }.getOrDefault(Int.MIN_VALUE)
        return if (v > 0) v else -1 // Integer.MIN_VALUE / 0 means unsupported
    }
}

/** Battery sampling for the drain-rate estimate reported to the parent. */
internal class BatteryDrainEstimator {
    private var lastBatteryPct = -1
    private var lastBatteryTime = 0L
    private var lastBatteryCounterUah = -1 // fine-grained charge (µAh), -1 if unavailable

    /** Recent discharge rate in %/hour (0 while charging or not yet known). */
    var drainPerHour = 0.0
        private set

    /**
     * Takes one reading. [chargeCounterUah] is read only while discharging with a
     * valid level.
     */
    fun sample(pct: Int, charging: Boolean, now: Long, chargeCounterUah: () -> Int) {
        // Estimate discharge rate over a window of at least DRAIN_WINDOW_HOURS.
        // Measuring over the ~2-min heartbeat makes a single 1% tick look like
        // ~30%/hr; a ≥15-min reference keeps it realistic.
        when {
            charging -> {
                drainPerHour = 0.0
                lastBatteryPct = -1
                lastBatteryTime = 0L
                lastBatteryCounterUah = -1
            }
            pct in 1..100 -> {
                val counterNow = chargeCounterUah()
                if (lastBatteryPct !in 1..100 || lastBatteryTime <= 0L) {
                    lastBatteryPct = pct
                    lastBatteryTime = now
                    lastBatteryCounterUah = counterNow
                } else {
                    val dtHours = (now - lastBatteryTime) / 3_600_000.0
                    if (dtHours >= DRAIN_WINDOW_HOURS) {
                        val rate = when {
                            // Precise: fine-grained charge-counter delta (µAh), scaled by
                            // the estimated full capacity — avoids 1% quantization.
                            lastBatteryCounterUah > 0 && counterNow in 1 until lastBatteryCounterUah -> {
                                val fullStart = lastBatteryCounterUah / (lastBatteryPct / 100.0)
                                val fullNow = counterNow / (pct / 100.0)
                                val fullCap = (fullStart + fullNow) / 2.0
                                if (fullCap > 0) {
                                    (lastBatteryCounterUah - counterNow) / fullCap * 100.0 / dtHours
                                } else {
                                    0.0
                                }
                            }
                            // Fallback: integer %-per-hour over the window.
                            pct < lastBatteryPct -> (lastBatteryPct - pct) / dtHours
                            else -> 0.0
                        }.coerceIn(0.0, 99.0)
                        if (rate > 0.0) {
                            drainPerHour = if (drainPerHour <= 0.0) rate else drainPerHour * 0.5 + rate * 0.5
                        }
                        // Restart the window from the current reading either way.
                        lastBatteryPct = pct
                        lastBatteryTime = now
                        lastBatteryCounterUah = counterNow
                    }
                }
            }
        }
    }

    private companion object {
        const val DRAIN_WINDOW_HOURS = 0.25 // ≥15 min window for a stable drain rate
    }
}
