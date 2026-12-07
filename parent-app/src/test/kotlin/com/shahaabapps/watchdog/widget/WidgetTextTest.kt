package com.shahaabapps.watchdog.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.ZonedDateTime

class WidgetTextTest {

    private val min = 60_000L

    private fun child(id: String, lat: Double? = 1.0, battery: Int = 50, charging: Boolean = false) =
        WidgetChild(id, "Kid $id", lat, lat, locationAtMillis = 0L, batteryPercent = battery, charging = charging)

    private fun app(pending: Boolean = false, blocked: Boolean = false, installedAt: Long = 0L) =
        WidgetApp("c1", "Leo", "com.yt", "YouTube", null, installedAt, pending, blocked)

    @Test
    fun `ages count minutes, hours then days`() {
        val now = 100 * 24 * 60 * min
        assertEquals("a while ago", ago(0L, now))
        assertEquals("just now", ago(now - 30_000L, now))
        assertEquals("5m ago", ago(now - 5 * min, now))
        assertEquals("3h ago", ago(now - 200 * min, now))
        assertEquals("2d ago", ago(now - 2 * 24 * 60 * min, now))
    }

    @Test
    fun `clock times show the day once they're not today`() {
        val today = LocalDate.of(2026, 3, 10) // a Tuesday
        fun at(d: Int, h: Int) = ZonedDateTime.of(2026, 3, d, h, 0, 0, 0, ZoneOffset.UTC).toInstant().toEpochMilli()
        assertEquals("", clock(0L, today, ZoneOffset.UTC))
        val todayTime = clock(at(10, 14), today, ZoneOffset.UTC)
        assertTrue(todayTime.isNotBlank() && !todayTime.contains("Mar"))
        // Within the week: the weekday and the time.
        val monday = clock(at(9, 14), today, ZoneOffset.UTC)
        assertTrue(monday, monday.endsWith(todayTime) && monday.length > todayTime.length)
        // Older: just the date.
        assertTrue(clock(at(3, 14), today, ZoneOffset.UTC).let { it.startsWith("Mar") || it.contains("3") })
    }

    @Test
    fun `the avatar letter is the name's first`() {
        assertEquals("L", avatarInitial(" leo"))
        assertEquals("?", avatarInitial("  "))
    }

    @Test
    fun `the map shows the chosen child, else the first, and steps round`() {
        val kids = listOf(child("a"), child("b"), child("c"))
        assertEquals("b", shownChild(kids, "b")?.id)
        assertEquals("a", shownChild(kids, "gone")?.id)
        assertEquals("a", shownChild(kids, null)?.id)
        assertNull(shownChild(emptyList(), "a"))

        assertEquals("c", nextChildId(kids, "b"))
        assertEquals("a", nextChildId(kids, "c"))
        // Nothing chosen (or gone) counts as the first.
        assertEquals("b", nextChildId(kids, null))
        assertNull(nextChildId(emptyList(), "a"))
    }

    @Test
    fun `two or three children get avatars on a wide map`() {
        assertFalse(showChildPickers(narrow = false, children = 1))
        assertTrue(showChildPickers(narrow = false, children = 2))
        assertTrue(showChildPickers(narrow = false, children = 3))
        assertFalse(showChildPickers(narrow = false, children = 4))
        assertFalse(showChildPickers(narrow = true, children = 2))
    }

    @Test
    fun `the map says when the location was seen`() {
        val clockText = { _: Long -> "2:41 PM" }
        assertEquals("Seen 2:41 PM", seenLine(child("a"), narrow = false, clockText = clockText))
        assertEquals("Seen 2:41 PM", seenLine(child("a"), narrow = true, clockText = clockText))
        assertEquals("Waiting for a location", seenLine(child("a", lat = null), narrow = false, clockText = clockText))
        assertEquals("No location yet", seenLine(child("a", lat = null), narrow = true, clockText = clockText))
    }

    @Test
    fun `an old location is called out and a long name is shortened`() {
        val now = 100 * 60_000L
        assertTrue(isLocationStale(child("a").copy(locationAtMillis = now - 11 * 60_000L), now))
        assertFalse(isLocationStale(child("a").copy(locationAtMillis = now - 5 * 60_000L), now))
        assertEquals("Leo", fitName("Leo", 12))
        assertEquals("Leopold Max…", fitName("Leopold Maximilian", 12))
    }

    @Test
    fun `battery is low at 15 percent unless charging`() {
        assertTrue(isBatteryLow(child("a", battery = 15)))
        assertFalse(isBatteryLow(child("a", battery = 16)))
        assertFalse(isBatteryLow(child("a", battery = 5, charging = true)))
        assertEquals("Battery 40%", batteryDescription(child("a", battery = 40)))
        assertEquals("Battery 40%, charging", batteryDescription(child("a", battery = 40, charging = true)))
    }

    @Test
    fun `new apps show their state before when they arrived`() {
        val now = 1_000 * min
        assertEquals(AppTone.BLOCKED, appTone(app(pending = true, blocked = true)))
        assertEquals(AppTone.REVIEW, appTone(app(pending = true)))
        assertEquals(AppTone.MUTED, appTone(app()))
        assertEquals("Blocked", appTileLine(app(pending = true, blocked = true), now))
        assertEquals("Review", appTileLine(app(pending = true), now))
        assertEquals("10m ago", appTileLine(app(installedAt = now - 10 * min), now))

        assertEquals("To review", appListLine(app(pending = true), narrow = true, now = now))
        assertEquals("Leo", appListLine(app(), narrow = true, now = now))
        assertEquals("Leo · 10m ago", appListLine(app(pending = true, installedAt = now - 10 * min), narrow = false, now = now))
        assertEquals(AppTone.REVIEW, appListTone(app(pending = true), narrow = true))
        assertEquals(AppTone.MUTED, appListTone(app(pending = true), narrow = false))

        assertNull(appsSubtitle(narrow = true, toReview = 2))
        assertEquals("2 waiting for your review", appsSubtitle(narrow = false, toReview = 2))
        assertEquals("Installed in the last 14 days", appsSubtitle(narrow = false, toReview = 0))
    }

    @Test
    fun `requests count the ones beyond the first`() {
        assertNull(moreLabel(0))
        assertNull(moreLabel(1))
        assertEquals("+1 more", moreLabel(2))
        assertEquals("+4 more", moreLabel(5))
        assertEquals("1 ask waiting", requestsWaiting(1))
        assertEquals("3 asks waiting", requestsWaiting(3))
        assertEquals("request", requestsNoun(1))
        assertEquals("requests", requestsNoun(2))
        assertEquals("Approve for 30 min", widgetApproveLabel(30))
        assertEquals("Approve", widgetApproveLabel(0))
    }
}
