package com.shahaabapps.core.firebase.usage

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class ChildDayTest {

    // 22:30 UTC on 1 March 2026.
    private val instant = Instant.parse("2026-03-01T22:30:00Z")
    private val utcClock = Clock.fixed(instant, ZoneId.of("UTC"))

    @Test fun dateFollowsTheChildsZone() {
        assertEquals(LocalDate.of(2026, 3, 2), ChildDay.childDate("Asia/Dubai", utcClock))
        assertEquals(LocalDate.of(2026, 3, 1), ChildDay.childDate("America/New_York", utcClock))
        assertEquals(LocalDate.of(2026, 3, 1), ChildDay.childDate("UTC", utcClock))
    }

    @Test fun unsetOrUnknownZoneUsesThePhonesZone() {
        val tokyoClock = Clock.fixed(instant, ZoneId.of("Asia/Tokyo"))
        assertEquals(LocalDate.of(2026, 3, 2), ChildDay.childDate(null, tokyoClock))
        assertEquals(LocalDate.of(2026, 3, 2), ChildDay.childDate("Not/AZone", tokyoClock))
        assertEquals(LocalDate.of(2026, 3, 2), ChildDay.childDate("", tokyoClock))
        assertEquals(LocalDate.of(2026, 3, 1), ChildDay.childDate(null, utcClock))
    }

    // ---- screenTimeMinutes ----

    @Test fun onlyKnownAppsCount() {
        val usage = mapOf("a" to 10, "b" to 5, "launcher" to 100)
        assertEquals(15, screenTimeMinutes(usage, setOf("a", "b", "c")))
        assertEquals(10, screenTimeMinutes(usage, setOf("a")))
    }

    @Test fun noKnownAppsMeansZero() {
        assertEquals(0, screenTimeMinutes(mapOf("a" to 10), emptySet()))
        assertEquals(0, screenTimeMinutes(emptyMap(), setOf("a")))
    }
}
