package com.shahaabapps.shield.location

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import com.shahaabapps.shield.MILLIS_PER_HOUR

/** Reads the battery's level, plug state, temperature and charge counter. */
internal class BatteryReadings(private val context: Context) {

    /** Current battery level 0-100, or 0 if unavailable. */
    fun percent(): Int {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager ?: return 0
        val pct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        return if (pct in VALID_BATTERY_PERCENT) pct else 0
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
        if (t in 1..MAX_TEMP_TENTHS) t else 0 // plausible 0.1–100.0 °C
    }.getOrDefault(0)

    /** Remaining charge in µAh (fine-grained), or -1 when the device doesn't report it. */
    fun chargeCounterUah(): Int {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager ?: return -1
        val v = runCatching {
            bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
        }.getOrDefault(Int.MIN_VALUE)
        return if (v > 0) v else -1 // Integer.MIN_VALUE / 0 means unsupported
    }

    private companion object {
        /** Readings above this (tenths of °C, i.e. 100 °C) are bogus. */
        const val MAX_TEMP_TENTHS = 1000
    }
}

/** A valid battery level reading (0 and anything above 100 mean "unknown"). */
internal val VALID_BATTERY_PERCENT = 1..BatteryDrainEstimator.FULL_PERCENT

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
                restartWindow(-1, 0L, -1)
            }
            pct in VALID_BATTERY_PERCENT -> sampleDischarging(pct, now, chargeCounterUah())
        }
    }

    private fun sampleDischarging(pct: Int, now: Long, counterNow: Int) {
        if (lastBatteryPct !in VALID_BATTERY_PERCENT || lastBatteryTime <= 0L) {
            restartWindow(pct, now, counterNow)
            return
        }
        val dtHours = (now - lastBatteryTime) / MILLIS_PER_HOUR.toDouble()
        if (dtHours < DRAIN_WINDOW_HOURS) return
        val rate = rateOverWindow(pct, counterNow, dtHours)
        if (rate > 0.0) {
            drainPerHour = if (drainPerHour <= 0.0) rate else drainPerHour * SMOOTHING + rate * (1 - SMOOTHING)
        }
        // Restart the window from the current reading either way.
        restartWindow(pct, now, counterNow)
    }

    /** Discharge in %/hour since the window started, clamped to a plausible range. */
    private fun rateOverWindow(pct: Int, counterNow: Int, dtHours: Double): Double = when {
        // Precise: fine-grained charge-counter delta (µAh), scaled by
        // the estimated full capacity — avoids 1% quantization.
        lastBatteryCounterUah > 0 && counterNow in 1 until lastBatteryCounterUah -> {
            val fullStart = lastBatteryCounterUah / (lastBatteryPct / FULL_PERCENT_D)
            val fullNow = counterNow / (pct / FULL_PERCENT_D)
            val fullCap = (fullStart + fullNow) / 2.0
            if (fullCap > 0) {
                (lastBatteryCounterUah - counterNow) / fullCap * FULL_PERCENT_D / dtHours
            } else {
                0.0
            }
        }
        // Fallback: integer %-per-hour over the window.
        pct < lastBatteryPct -> (lastBatteryPct - pct) / dtHours
        else -> 0.0
    }.coerceIn(0.0, MAX_DRAIN_PER_HOUR)

    private fun restartWindow(pct: Int, now: Long, counterUah: Int) {
        lastBatteryPct = pct
        lastBatteryTime = now
        lastBatteryCounterUah = counterUah
    }

    companion object {
        const val FULL_PERCENT = 100
        private const val FULL_PERCENT_D = 100.0
        private const val DRAIN_WINDOW_HOURS = 0.25 // ≥15 min window for a stable drain rate

        /** Weight of the previous estimate when blending in a new window's rate. */
        private const val SMOOTHING = 0.5
        private const val MAX_DRAIN_PER_HOUR = 99.0
    }
}
