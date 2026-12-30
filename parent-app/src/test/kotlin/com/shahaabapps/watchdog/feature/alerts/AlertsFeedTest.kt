package com.shahaabapps.watchdog.feature.alerts

import com.shahaabapps.core.model.Geofence
import com.shahaabapps.core.model.GeofenceEvent
import com.shahaabapps.core.model.InstallGuard
import com.shahaabapps.core.model.RequestKind
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.watchdog.messaging.BellLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

class AlertsFeedTest {
    private val now = 1_700_000_000_000L
    private val min = 60_000L

    private fun event(id: String, at: Long, geofenceId: String = "", name: String = "") =
        GeofenceEvent(id = id, geofenceId = geofenceId, geofenceName = name, timestampMillis = at)

    // --- alertItems

    @Test fun savedPlaceNameWins() {
        val items = alertItems(listOf("p1" to event("e", 1, "g1", "Old")), listOf(Geofence(id = "g1", name = "Home"))) { "" }
        assertEquals("Home", items.single().placeName)
        assertTrue(items.single().known)
    }

    @Test fun fallsBackToTheEventsOwnName() {
        val item = alertItems(listOf("p1" to event("e", 1, "gone", "School")), emptyList()) { "" }.single()
        assertEquals("School", item.placeName)
        assertTrue(item.known)
    }

    @Test fun unnamedUnsavedPlaceIsUnknown() {
        val item = alertItems(listOf("p1" to event("e", 1, "gone")), listOf(Geofence(id = "g1", name = "Home"))) { "" }.single()
        assertNull(item.placeName)
        assertEquals(false, item.known)
    }

    @Test fun newestFirstCappedAtEightyWithPhoneLabels() {
        val events = (1..100).map { (if (it % 2 == 0) "a" else "b") to event("e$it", it.toLong()) }
        val items = alertItems(events, emptyList()) { phone -> "Phone $phone" }
        assertEquals(80, items.size)
        assertEquals("e100", items.first().event.id)
        assertEquals("e21", items.last().event.id)
        assertEquals("Phone a", items.first().phone)
    }

    // --- approvedText

    @Test fun approvedForAWhile() {
        val request = TimeRequest(id = "r", kind = RequestKind.MORE_TIME, appLabel = "YouTube")
        assertEquals("Approved: Leo can use YouTube for 30 min", approvedText(request, now + 30 * min, "Leo", now))
        assertEquals("Approved: Leo can use YouTube for 1 hour", approvedText(request, now + 60 * min - 20_000, "Leo", now))
    }

    @Test fun approvedWithoutAnEndOrApp() {
        assertEquals("Approved for Your child", approvedText(TimeRequest(id = "r"), 0L, " ", now))
        assertEquals(
            "Approved: Leo can stay up later",
            approvedText(TimeRequest(id = "r", kind = RequestKind.EXTEND_BEDTIME), 0L, "Leo", now),
        )
    }

    @Test fun approvedUntilAClockTimeBeyondFourHours() {
        val request = TimeRequest(id = "r", kind = RequestKind.EXTEND_BEDTIME)
        val text = approvedText(request, now + 300 * min, "Leo", now, ZoneOffset.UTC)
        assertTrue(text, text.startsWith("Approved: Leo can stay up until "))
    }

    // --- guardAllowing

    @Test fun allowlistGainsThePackage() {
        val guard = InstallGuard(enabled = true, allowlist = true, packages = listOf("com.a"))
        assertEquals(listOf("com.a", "com.b"), guardAllowing(guard, "com.b")?.packages)
    }

    @Test fun blocklistLosesThePackage() {
        val guard = InstallGuard(enabled = true, allowlist = false, packages = listOf("com.a", "com.b"))
        assertEquals(listOf("com.a"), guardAllowing(guard, "com.b")?.packages)
    }

    @Test fun nothingToChangeWhenNotBlocked() {
        assertNull(guardAllowing(InstallGuard(enabled = false), "com.b"))
        assertNull(guardAllowing(InstallGuard(enabled = true, allowlist = false, packages = listOf("com.a")), "com.b"))
        assertNull(guardAllowing(InstallGuard(enabled = true, allowlist = true), ""))
    }

    // --- appOf

    @Test fun `a row about an app opens that app on the phone it came from`() {
        val asked = TimeRequest(id = "r", childId = "p2", kind = RequestKind.MORE_TIME, appPackage = "com.yt", appLabel = "YouTube")
        assertEquals("p2" to "com.yt", appOf(FeedRow.Answered(asked)))
        val tried = BellLog.Attempt("p1", "com.tt", "TikTok", "Closed by you", now, 1)
        assertEquals("p1" to "com.tt", appOf(FeedRow.Blocked(tried)))
    }

    @Test fun `rows about no app, or an app with no rule page, lead nowhere`() {
        // Staying up is about no app, even when the ask carries one.
        val bedtime = TimeRequest(id = "r", childId = "p1", kind = RequestKind.EXTEND_BEDTIME, appPackage = "com.yt", appLabel = "YouTube")
        assertNull(appOf(FeedRow.Answered(bedtime)))
        // An app that was only asked to be installed has no rule page yet.
        val install = TimeRequest(id = "r", childId = "p1", kind = RequestKind.ALLOW_INSTALL, appPackage = "com.x", appLabel = "X")
        assertNull(appOf(FeedRow.Answered(install)))
        // No package, or no phone to open it for.
        assertNull(appOf(FeedRow.Answered(TimeRequest(id = "r", childId = "p1", kind = RequestKind.MORE_TIME, appLabel = "YouTube"))))
        assertNull(appOf(FeedRow.Blocked(BellLog.Attempt("", "com.tt", "TikTok", "Closed by you", now, 1))))
        assertNull(appOf(FeedRow.Place(AlertItem(event("e", 1), "Home", known = true))))
    }
}
