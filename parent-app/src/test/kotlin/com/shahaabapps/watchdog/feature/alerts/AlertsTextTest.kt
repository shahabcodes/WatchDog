package com.shahaabapps.watchdog.feature.alerts

import com.shahaabapps.core.model.RequestKind
import com.shahaabapps.watchdog.messaging.WatchdogMessagingService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.util.TimeZone

class AlertsTextTest {

    private val utc = TimeZone.getTimeZone("UTC")
    private fun utcMillis(y: Int, mo: Int, d: Int, h: Int, mi: Int) =
        ZonedDateTime.of(y, mo, d, h, mi, 0, 0, ZoneOffset.UTC).toInstant().toEpochMilli()

    @Test
    fun `each kind opens its own approve step`() {
        assertEquals(ApproveFlow.SUPERVISED, approveFlowFor(RequestKind.SUPERVISED_ACCESS))
        assertEquals(ApproveFlow.LIFT_HOURS, approveFlowFor(RequestKind.LIFT_HOURS))
        assertEquals(ApproveFlow.ALLOW_INSTALL, approveFlowFor(RequestKind.ALLOW_INSTALL))
        assertEquals(ApproveFlow.OPTIONS, approveFlowFor(RequestKind.MORE_TIME))
        assertEquals(ApproveFlow.OPTIONS, approveFlowFor(RequestKind.UNLOCK_APP))
    }

    @Test
    fun `the usual lengths are offered, with what was asked for slotted in`() {
        assertEquals(listOf(15, 30, 60, 120), approveDurations(0))
        assertEquals(listOf(15, 30, 45, 60, 120), approveDurations(45))
        assertEquals(listOf(15, 30, 60, 120), approveDurations(30))
        assertEquals(listOf(15, 30, 60, 120, 180), approveDurations(180))
    }

    @Test
    fun `the options open on what one tap would grant`() {
        assertEquals(Grant.For(30), defaultGrant(RequestKind.MORE_TIME, 0))
        assertEquals(Grant.For(45), defaultGrant(RequestKind.UNLOCK_APP, 45))
        assertEquals(Grant.For(0), defaultGrant(RequestKind.SUPERVISED_ACCESS, 10))
    }

    @Test
    fun `only an unlock for a known app can be allowed for good`() {
        assertTrue(canApproveForGood(RequestKind.UNLOCK_APP, "com.yt"))
        assertTrue(!canApproveForGood(RequestKind.UNLOCK_APP, " "))
        assertTrue(!canApproveForGood(RequestKind.MORE_TIME, "com.yt"))
    }

    @Test
    fun `the confirm button names the choice`() {
        assertEquals("Always allow", approveConfirmText(Grant.Always))
        assertEquals("Allow with screenshots", approveConfirmText(Grant.Supervised))
        assertEquals("Approve", approveConfirmText(Grant.For(15)))
        assertEquals("Approve", approveConfirmText(Grant.Until))
        assertEquals("Allow 30 min", quickApproveLabel(30))
        assertEquals("Look", quickApproveLabel(0))
    }

    @Test
    fun `a waiting ask reads as a sentence about the child`() {
        assertEquals("Leo asks for 15 more minutes of YouTube", askLine("Leo", RequestKind.MORE_TIME, "YouTube", 15))
        assertEquals("Leo asks to open an app", askLine("Leo", RequestKind.UNLOCK_APP, "", 0))
        assertEquals("Leo asks to stay up 30 more minutes", askLine("Leo", RequestKind.EXTEND_BEDTIME, "", 30))
        assertEquals("Leo asks to install Roblox", askLine("Leo", RequestKind.ALLOW_INSTALL, "Roblox", 0))
        val now = 1_700_000_000_000L
        assertEquals("3 min ago, on Tablet", askWhen(now - 3 * 60_000L, now, "Tablet"))
        assertEquals("Just now", askWhen(now, now, ""))
    }

    @Test
    fun `a closed app that was tried names the child and counts the tries`() {
        assertEquals("Leo tried Chrome", triedLine("Leo", "Chrome", "Daily limit reached", 1))
        assertEquals("Leo tried Chrome, 3 times", triedLine("Leo", "Chrome", "Blocked", 3))
        // Not a plain try: the row keeps its own words.
        assertEquals("Chrome — updated", triedLine("Leo", "Chrome", WatchdogMessagingService.UPDATED_OUTSIDE, 2))
        assertEquals("Tried to open a closed app", triedLine("Leo", "", "Blocked", 1))
    }

    @Test
    fun `an answered row keeps its time for the end of the row`() {
        val at = 1_700_000_000_000L
        assertEquals("Not now", answeredDetail(approved = false, grantUntilMillis = 0L, respondedAtMillis = at, withTime = false))
        assertEquals(timeLabel(at), answeredTime(approved = false, grantUntilMillis = 0L, respondedAtMillis = at))
        // "Approved until 9:00 PM" already says when.
        assertEquals("", answeredTime(approved = true, grantUntilMillis = at + 6 * 60 * 60_000L, respondedAtMillis = at))
        assertEquals("", answeredTime(approved = false, grantUntilMillis = 0L, respondedAtMillis = 0L))
    }

    @Test
    fun `install and hours messages name the app, the phone and the package`() {
        assertEquals(
            "Chess can then be installed from outside the Play Store on Pixel. Only allow apps you trust.\n\ncom.chess",
            allowInstallMessage("Chess", "Pixel", "com.chess"),
        )
        assertEquals(
            "The app can then be installed from outside the Play Store. Only allow apps you trust.",
            allowInstallMessage("", "", ""),
        )
        assertEquals(
            "The app will work at any time. Its daily limit, if it has one, stays.",
            liftHoursMessage(" "),
        )
    }

    @Test
    fun `place rows say arrived or left, and call unknown places so`() {
        assertEquals("Arrived at Home", placeAlertTitle(entered = true, known = true, placeName = "Home"))
        assertEquals("Left School", placeAlertTitle(entered = false, known = true, placeName = "School"))
        assertEquals("Arrived at an unknown place", placeAlertTitle(entered = true, known = false, placeName = "Home"))
        assertEquals("Left an unknown place", placeAlertTitle(entered = false, known = true, placeName = null))
    }

    @Test
    fun `answered rows say what was decided`() {
        assertEquals("Not now", answeredDecision(approved = false, grantUntilMillis = 123L))
        assertEquals("Approved", answeredDecision(approved = true, grantUntilMillis = 0L))
        assertTrue(answeredDecision(approved = true, grantUntilMillis = 1_700_000_000_000L).startsWith("Approved until "))
        val at = 1_700_000_000_000L
        assertEquals("Approved for 30 min", answeredDecision(approved = true, grantUntilMillis = at + 30 * 60_000L, respondedAtMillis = at))
        val long = answeredDecision(approved = true, grantUntilMillis = at + 6 * 60 * 60_000L, respondedAtMillis = at)
        assertTrue(long.startsWith("Approved until "))
    }

    @Test
    fun `answered rows show one time`() {
        val at = 1_700_000_000_000L
        val short = answeredDetail(approved = true, grantUntilMillis = at + 30 * 60_000L, respondedAtMillis = at)
        assertTrue(short.startsWith("Approved for 30 min · "))
        assertEquals(2, short.split(" · ").size)
        val long = answeredDetail(approved = true, grantUntilMillis = at + 6 * 60 * 60_000L, respondedAtMillis = at)
        assertEquals(1, long.split(" · ").size)
        assertTrue(answeredDetail(approved = false, grantUntilMillis = 0L, respondedAtMillis = at).startsWith("Not now · "))
        assertTrue(answeredDetail(approved = true, grantUntilMillis = 0L, respondedAtMillis = at, given = true).startsWith("Given · "))
    }

    @Test
    fun `blocked rows tell an update from outside the store apart`() {
        val outside = WatchdogMessagingService.UPDATED_OUTSIDE
        assertEquals("Chrome — tried to open", blockedTitle("Chrome", "Daily limit reached"))
        assertEquals("Tried to open a closed app", blockedTitle("", "Blocked"))
        assertEquals("Chrome — updated", blockedTitle("Chrome", outside))
        assertEquals("tried 3 times", attemptsLabel(3, "Blocked"))
        assertEquals("", attemptsLabel(1, "Blocked"))
        assertEquals("", attemptsLabel(3, outside))
    }

    @Test
    fun `history splits into today and earlier, keeping its order`() {
        val today = LocalDate.of(2026, 3, 10)
        val rows = listOf(
            utcMillis(2026, 3, 10, 9, 0),
            utcMillis(2026, 3, 9, 23, 59),
            utcMillis(2026, 3, 10, 0, 1),
            utcMillis(2026, 2, 1, 12, 0),
        )
        val grouped = groupByToday(rows, today, ZoneOffset.UTC) { it }
        assertEquals(listOf(rows[0], rows[2]), grouped[true])
        assertEquals(listOf(rows[1], rows[3]), grouped[false])
        assertNull(groupByToday(rows.take(1), today, ZoneOffset.UTC) { it }[false])
    }

    @Test
    fun `an until time is the next one of that clock time`() {
        val now = utcMillis(2026, 3, 10, 10, 0)
        assertEquals(utcMillis(2026, 3, 10, 11, 30), minuteOfDayToFutureMillis(11 * 60 + 30, now, utc))
        assertEquals(utcMillis(2026, 3, 11, 9, 0), minuteOfDayToFutureMillis(9 * 60, now, utc))
        // Exactly now has passed: tomorrow.
        assertEquals(utcMillis(2026, 3, 11, 10, 0), minuteOfDayToFutureMillis(10 * 60, now, utc))
    }

    @Test
    fun `the until picker starts an hour from now`() {
        assertEquals(11 * 60 + 30, minuteOfDayInAnHour(utcMillis(2026, 3, 10, 10, 30), utc))
        assertEquals(30, minuteOfDayInAnHour(utcMillis(2026, 3, 10, 23, 30), utc))
    }

    @Test
    fun `asks say how long ago they came in`() {
        val now = utcMillis(2026, 3, 10, 12, 0)
        assertEquals("", agoLabel(0L, now))
        assertEquals("just now", agoLabel(now - 30_000L, now))
        assertEquals("just now", agoLabel(now + 60_000L, now))
        assertEquals("5 min ago", agoLabel(now - 5 * 60_000L, now))
        assertEquals("2 h ago", agoLabel(now - 150 * 60_000L, now))
        assertEquals("", timeLabel(0L))
    }
}
