package com.shahaabapps.shield.location

import org.junit.Assert.assertEquals
import org.junit.Test

class BatteryDrainEstimatorTest {

    private val minute = 60_000L
    private val noCounter = { -1 }

    @Test
    fun `a window shorter than fifteen minutes gives no rate yet`() {
        val e = BatteryDrainEstimator()
        e.sample(80, charging = false, now = minute, chargeCounterUah = noCounter)
        e.sample(79, charging = false, now = 10 * minute, chargeCounterUah = noCounter)
        assertEquals(0.0, e.drainPerHour, 0.0)
    }

    @Test
    fun `the percent fallback measures drain over the window and smooths it`() {
        val e = BatteryDrainEstimator()
        e.sample(80, charging = false, now = minute, chargeCounterUah = noCounter)
        e.sample(79, charging = false, now = 16 * minute, chargeCounterUah = noCounter)
        assertEquals(4.0, e.drainPerHour, 1e-9)
        e.sample(77, charging = false, now = 31 * minute, chargeCounterUah = noCounter)
        assertEquals(6.0, e.drainPerHour, 1e-9)
    }

    @Test
    fun `the charge counter gives a precise rate`() {
        val e = BatteryDrainEstimator()
        e.sample(80, charging = false, now = minute, chargeCounterUah = { 4_000_000 })
        e.sample(79, charging = false, now = 16 * minute, chargeCounterUah = { 3_950_000 })
        assertEquals(4.0, e.drainPerHour, 1e-6)
    }

    @Test
    fun `charging resets the rate`() {
        val e = BatteryDrainEstimator()
        e.sample(80, charging = false, now = minute, chargeCounterUah = noCounter)
        e.sample(79, charging = false, now = 16 * minute, chargeCounterUah = noCounter)
        e.sample(79, charging = true, now = 17 * minute, chargeCounterUah = noCounter)
        assertEquals(0.0, e.drainPerHour, 0.0)
    }

    @Test
    fun `implausible rates are capped`() {
        val e = BatteryDrainEstimator()
        e.sample(100, charging = false, now = minute, chargeCounterUah = noCounter)
        e.sample(1, charging = false, now = 16 * minute, chargeCounterUah = noCounter)
        assertEquals(99.0, e.drainPerHour, 0.0)
    }

    @Test
    fun `invalid readings are ignored`() {
        val e = BatteryDrainEstimator()
        e.sample(0, charging = false, now = minute, chargeCounterUah = noCounter)
        e.sample(150, charging = false, now = 16 * minute, chargeCounterUah = noCounter)
        assertEquals(0.0, e.drainPerHour, 0.0)
    }
}
