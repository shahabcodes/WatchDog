package com.shahaabapps.shield.enforcement

import com.shahaabapps.core.model.RequestKind
import com.shahaabapps.core.model.RequestStatus
import com.shahaabapps.core.model.TimeRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockTextTest {

    private val pkg = "com.example.game"
    private val shownAt = 1_000L
    private val now = shownAt + 10

    private fun answered(
        status: RequestStatus,
        at: Long,
        kind: RequestKind = RequestKind.MORE_TIME,
        app: String = pkg,
    ) = TimeRequest(kind = kind, appPackage = app, status = status, respondedAtMillis = at)

    @Test
    fun `hours blocks offer to remove the set hours`() {
        val ask = secondAskFor(BlockVariant.TIMESUP, pkg, "Outside allowed hours (8:00 AM – 9:00 AM)")
        assertEquals(RequestKind.LIFT_HOURS, ask?.kind)
        assertEquals("Ask to remove the set hours", ask?.title)
    }

    @Test
    fun `plain blocks offer supervised use`() {
        val ask = secondAskFor(BlockVariant.BLOCKED, pkg, "Blocked by parent")
        assertEquals(RequestKind.SUPERVISED_ACCESS, ask?.kind)
    }

    @Test
    fun `a new app has no second ask, and its first ask is still there`() {
        val reason = "This new app is waiting for your parent to allow it."
        val variant = variantFor(reason)
        assertNull(secondAskFor(variant, pkg, reason))
        assertEquals(RequestKind.UNLOCK_APP, askRequestFor(variant, pkg, "Game", reason)?.kind)
        assertEquals("Ask to open it", askLabelFor(variant))
    }

    @Test
    fun `every other second ask is as it was`() {
        assertEquals(RequestKind.SUPERVISED_ACCESS, secondAskFor(BlockVariant.BLOCKED, pkg, "This app is blocked")?.kind)
        assertEquals(RequestKind.LIFT_HOURS, secondAskFor(BlockVariant.BLOCKED, pkg, "Blocked at this time")?.kind)
        assertEquals(RequestKind.LIFT_HOURS, secondAskFor(BlockVariant.BLOCKED, pkg, OUTSIDE_HOURS_REASON)?.kind)
        assertNull(secondAskFor(BlockVariant.TIMESUP, pkg, DAILY_LIMIT_REASON))
        assertNull(secondAskFor(BlockVariant.BEDTIME, pkg, "Bedtime — time to wind down 😴"))
        assertNull(secondAskFor(BlockVariant.SCHOOL, pkg, "School time — stay focused 📚"))
        assertNull(secondAskFor(BlockVariant.CLOSED_NOW, pkg, closedNowReason(0L)))
    }

    @Test
    fun `install blocks, blank packages and time limits have no second ask`() {
        assertNull(secondAskFor(BlockVariant.BLOCKED, pkg, INSTALL_GUARD_REASON))
        assertNull(secondAskFor(BlockVariant.BLOCKED, "", "Blocked by parent"))
        assertNull(secondAskFor(BlockVariant.TIMESUP, pkg, "Daily limit reached"))
    }

    @Test
    fun `an approval for this app after the screen appeared counts`() {
        assertTrue(approvedForBlockScreen(listOf(answered(RequestStatus.APPROVED, shownAt + 1)), pkg, shownAt, now))
    }

    @Test
    fun `older approvals, other apps and lifted hours do not count`() {
        val requests = listOf(
            answered(RequestStatus.APPROVED, shownAt - 1),
            answered(RequestStatus.APPROVED, shownAt + 1, app = "com.other"),
            answered(RequestStatus.APPROVED, shownAt + 1, kind = RequestKind.LIFT_HOURS),
            answered(RequestStatus.DENIED, shownAt + 1),
        )
        assertFalse(approvedForBlockScreen(requests, pkg, shownAt, now))
    }

    @Test
    fun `an approval voided by a later rule change does not count`() {
        val approval = answered(RequestStatus.APPROVED, shownAt + 1)
        assertFalse(approvedForBlockScreen(listOf(approval), pkg, shownAt, now, ruleUpdatedAt = shownAt + 2))
        assertTrue(approvedForBlockScreen(listOf(approval), pkg, shownAt, now, ruleUpdatedAt = shownAt + 1))
    }

    @Test
    fun `an approval whose time has run out does not count`() {
        val approval = answered(RequestStatus.APPROVED, shownAt + 1).copy(minutes = 1)
        assertTrue(approvedForBlockScreen(listOf(approval), pkg, shownAt, now = shownAt + 59_000))
        assertFalse(approvedForBlockScreen(listOf(approval), pkg, shownAt, now = shownAt + 61_001))
    }

    @Test
    fun `supervised access counts though it gives no time`() {
        val approval = answered(RequestStatus.APPROVED, shownAt + 1, kind = RequestKind.SUPERVISED_ACCESS)
        assertTrue(approvedForBlockScreen(listOf(approval), pkg, shownAt, now = shownAt + 99_000_000))
    }

    @Test
    fun `a bedtime approval counts on any app's screen`() {
        val bedtime = answered(RequestStatus.APPROVED, shownAt, kind = RequestKind.EXTEND_BEDTIME, app = "")
        assertTrue(approvedForBlockScreen(listOf(bedtime), pkg, shownAt, now))
    }

    @Test
    fun `a blank package screen ignores app requests with no package`() {
        assertFalse(approvedForBlockScreen(listOf(answered(RequestStatus.APPROVED, shownAt, app = "")), "", shownAt, now))
    }

    @Test
    fun `the latest denial for this screen is reported`() {
        val requests = listOf(
            answered(RequestStatus.DENIED, shownAt + 5),
            answered(RequestStatus.DENIED, shownAt + 9),
            answered(RequestStatus.DENIED, shownAt + 20, app = "com.other"),
            answered(RequestStatus.DENIED, shownAt - 1),
        )
        assertEquals(shownAt + 9, lastDeniedForBlockScreen(requests, pkg, shownAt))
    }

    @Test
    fun `no denial gives null`() {
        assertNull(lastDeniedForBlockScreen(listOf(answered(RequestStatus.APPROVED, shownAt + 1)), pkg, shownAt))
    }

    @Test
    fun `a waiting ask for this app can be cancelled from the block screen`() {
        val mine = TimeRequest(id = "a", kind = RequestKind.UNLOCK_APP, appPackage = pkg)
        val requests = listOf(
            TimeRequest(id = "b", kind = RequestKind.UNLOCK_APP, appPackage = "com.other"),
            mine,
            TimeRequest(id = "c", kind = RequestKind.EXTEND_BEDTIME),
        )
        assertEquals("a", waitingForBlockScreen(requests, pkg, bedtime = false)?.id)
        assertEquals("c", waitingForBlockScreen(requests, pkg, bedtime = true)?.id)
        assertNull(waitingForBlockScreen(listOf(mine.copy(status = RequestStatus.DENIED)), pkg, bedtime = false))
    }

    @Test
    fun `a quiet-time page never matches a stay-up ask, grant or not now`() {
        val granted = answered(RequestStatus.APPROVED, shownAt + 1, kind = RequestKind.EXTEND_BEDTIME, app = "").copy(minutes = 15)
        // The same grant closes a bedtime page (and any other); it leaves a quiet-time page up.
        assertTrue(approvedForBlockScreen(listOf(granted), pkg, shownAt, now))
        assertFalse(approvedForBlockScreen(listOf(granted), pkg, shownAt, now, stayUp = false))
        assertFalse(isForBlockScreen(granted, pkg, shownAt, stayUp = false))

        val denied = granted.copy(status = RequestStatus.DENIED)
        assertNull(lastDeniedForBlockScreen(listOf(denied), pkg, shownAt, stayUp = false))
        assertEquals(0L, notNowForAskAgain(listOf(denied), pkg, bedtime = false))

        val waiting = TimeRequest(id = "c", kind = RequestKind.EXTEND_BEDTIME)
        assertNull(waitingForBlockScreen(listOf(waiting), pkg, bedtime = false))
    }

    @Test
    fun `an answer about the app itself is read on a quiet-time page as on any other`() {
        val approval = answered(RequestStatus.APPROVED, shownAt + 1)
        assertTrue(approvedForBlockScreen(listOf(approval), pkg, shownAt, now, stayUp = false))
        assertFalse(approvedForBlockScreen(listOf(approval), pkg, shownAt, now, ruleUpdatedAt = shownAt + 2, stayUp = false))
        val denial = answered(RequestStatus.DENIED, shownAt + 3)
        assertEquals(shownAt + 3, lastDeniedForBlockScreen(listOf(denial), pkg, shownAt, stayUp = false))
    }

    @Test
    fun `after not now the ask buttons stay away for an hour`() {
        val deniedAt = 10 * HOUR_MS
        assertTrue(askAgainHeld(deniedAt, deniedAt))
        assertTrue(askAgainHeld(deniedAt, deniedAt + 59 * MINUTE_MS))
        assertTrue(askAgainHeld(deniedAt, deniedAt + HOUR_MS - 1))
        assertFalse(askAgainHeld(deniedAt, deniedAt + HOUR_MS))
        assertFalse(askAgainHeld(deniedAt, deniedAt + 61 * MINUTE_MS))
    }

    @Test
    fun `a clock that reads before the not now does not bring the buttons back`() {
        val deniedAt = 10 * HOUR_MS
        assertTrue(askAgainHeld(deniedAt, deniedAt - 1))
        assertTrue(askAgainHeld(deniedAt, deniedAt - 5 * HOUR_MS))
        assertTrue(askAgainHeld(deniedAt, 0L))
    }

    @Test
    fun `with no not now the buttons are there`() {
        assertFalse(askAgainHeld(0L, 0L))
        assertFalse(askAgainHeld(0L, 10 * HOUR_MS))
        assertEquals(0L, notNowForAskAgain(emptyList(), pkg, bedtime = false))
        assertEquals(0L, notNowForAskAgain(listOf(answered(RequestStatus.APPROVED, 5)), pkg, bedtime = false))
    }

    @Test
    fun `the hour counts from the newest not now for this app, even from before the page came up`() {
        val requests = listOf(
            answered(RequestStatus.DENIED, shownAt - 500),
            answered(RequestStatus.DENIED, shownAt - 900, kind = RequestKind.SUPERVISED_ACCESS),
            answered(RequestStatus.DENIED, shownAt + 20, app = "com.other"),
            answered(RequestStatus.DENIED, shownAt + 30, app = ""),
            answered(RequestStatus.APPROVED, shownAt + 40),
        )
        assertEquals(shownAt - 500, notNowForAskAgain(requests, pkg, bedtime = false))
        assertEquals(0L, notNowForAskAgain(requests, "", bedtime = false))
    }

    @Test
    fun `a not now to staying up holds the bedtime page only`() {
        val stayUp = answered(RequestStatus.DENIED, shownAt + 7, kind = RequestKind.EXTEND_BEDTIME, app = "")
        assertEquals(shownAt + 7, notNowForAskAgain(listOf(stayUp), pkg, bedtime = true))
        assertEquals(0L, notNowForAskAgain(listOf(stayUp), pkg, bedtime = false))
    }

    @Test
    fun `the sent card says how long ago the ask went`() {
        val askedAt = 10 * HOUR_MS
        assertEquals("Just now.", sentAgo(askedAt, askedAt + MINUTE_MS - 1))
        assertEquals("1 min ago.", sentAgo(askedAt, askedAt + MINUTE_MS))
        assertEquals("59 min ago.", sentAgo(askedAt, askedAt + HOUR_MS - 1))
        // Not known yet, or a clock that reads before the ask: no number is made up.
        assertEquals("Just now.", sentAgo(0L, askedAt))
        assertEquals("Just now.", sentAgo(askedAt, askedAt - HOUR_MS))
    }

    private companion object {
        const val MINUTE_MS = 60_000L
        const val HOUR_MS = 60 * MINUTE_MS
    }
}
