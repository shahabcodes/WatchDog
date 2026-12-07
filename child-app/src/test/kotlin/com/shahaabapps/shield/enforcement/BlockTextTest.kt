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
}
