package com.shahaabapps.shield.location

import com.shahaabapps.core.model.TrackingMode
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocationSamplerTest {

    private val still = LocationSampler.STILL_TIMEOUT_MS

    @Test
    fun `saver is never dense and high always is`() {
        assertFalse(LocationSampler.desiredDense(TrackingMode.SAVER, 1_000L, 1_000L))
        assertTrue(LocationSampler.desiredDense(TrackingMode.HIGH, 10 * still, 0L))
    }

    @Test
    fun `adaptive is dense only shortly after moving`() {
        assertTrue(LocationSampler.desiredDense(TrackingMode.ADAPTIVE, 10 * still, 10 * still - 1))
        assertTrue(LocationSampler.desiredDense(TrackingMode.ADAPTIVE, 10 * still, 9 * still + 1))
        assertFalse(LocationSampler.desiredDense(TrackingMode.ADAPTIVE, 10 * still, 9 * still))
    }

    @Test
    fun `the request already there when watching starts is not honoured`() {
        val gate = FreshRequestGate()
        assertFalse(gate.accept(nonce = 1_000L, now = 1_000L))
    }

    @Test
    fun `a newer recent request is honoured once`() {
        val gate = FreshRequestGate()
        gate.accept(1_000L, 1_000L)
        assertTrue(gate.accept(2_000L, 2_500L))
        assertFalse(gate.accept(2_000L, 2_600L))
    }

    @Test
    fun `a stale or older request is ignored`() {
        val gate = FreshRequestGate()
        gate.accept(10_000L, 10_000L)
        assertFalse(gate.accept(20_000L, 20_000L + FreshRequestGate.FRESH_REQUEST_MS))
        assertFalse(gate.accept(5_000L, 6_000L))
    }
}
