package com.shahaabapps.shield.enforcement

import com.shahaabapps.core.model.RequestKind
import com.shahaabapps.core.model.RequestStatus
import com.shahaabapps.core.model.TimeRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** The yes a closed page shows before it closes: only ever for an approval the page's own check counts. */
class BlockYesTest {

    private val pkg = "com.example.game"
    private val shownAt = 1_000L
    private val now = shownAt + 10

    private fun answered(
        status: RequestStatus,
        at: Long,
        kind: RequestKind = RequestKind.MORE_TIME,
        app: String = pkg,
        label: String = "Game",
    ) = TimeRequest(kind = kind, appPackage = app, appLabel = label, status = status, respondedAtMillis = at)

    @Test
    fun `the yes is the approval the page's check counts`() {
        val yes = answered(RequestStatus.APPROVED, shownAt + 1)
        val requests = listOf(answered(RequestStatus.DENIED, shownAt + 2), yes)
        assertEquals(yes, yesForBlockScreen(requests, pkg, shownAt, now))
    }

    @Test
    fun `there is a yes exactly when the page's check says the app is open`() {
        val cases = listOf(
            listOf(answered(RequestStatus.APPROVED, shownAt + 1)),
            listOf(answered(RequestStatus.APPROVED, shownAt - 1)),
            listOf(answered(RequestStatus.APPROVED, shownAt + 1, app = "com.other")),
            listOf(answered(RequestStatus.APPROVED, shownAt + 1, kind = RequestKind.LIFT_HOURS)),
            listOf(answered(RequestStatus.DENIED, shownAt + 1)),
            listOf(answered(RequestStatus.PENDING, 0L)),
            listOf(answered(RequestStatus.APPROVED, shownAt + 1, kind = RequestKind.SUPERVISED_ACCESS)),
            listOf(answered(RequestStatus.APPROVED, shownAt, kind = RequestKind.EXTEND_BEDTIME, app = "")),
            emptyList(),
        )
        for (requests in cases) {
            for (ruleUpdatedAt in listOf(0L, shownAt + 1, shownAt + 2)) {
                for (stayUp in listOf(true, false)) {
                    val closes = approvedForBlockScreen(requests, pkg, shownAt, now, ruleUpdatedAt, stayUp)
                    val yes = yesForBlockScreen(requests, pkg, shownAt, now, ruleUpdatedAt, stayUp)
                    assertEquals("$requests $ruleUpdatedAt $stayUp", closes, yes != null)
                }
            }
        }
    }

    @Test
    fun `not now, an old yes and a yes that has run out are never a yes`() {
        assertNull(yesForBlockScreen(listOf(answered(RequestStatus.DENIED, shownAt + 1)), pkg, shownAt, now))
        assertNull(yesForBlockScreen(listOf(answered(RequestStatus.APPROVED, shownAt - 1)), pkg, shownAt, now))
        val short = answered(RequestStatus.APPROVED, shownAt + 1).copy(minutes = 1)
        assertNotNull(yesForBlockScreen(listOf(short), pkg, shownAt, now = shownAt + 59_000))
        assertNull(yesForBlockScreen(listOf(short), pkg, shownAt, now = shownAt + 61_001))
    }

    @Test
    fun `a yes that gives minutes says how many and which app`() {
        val yes = answered(RequestStatus.APPROVED, shownAt + 1).copy(minutes = 15)
        assertEquals(SaidYes("+15 min", "Game is open again"), saidYesWords(yes, "Other"))
    }

    @Test
    fun `the minutes are the ones the parent gave, not the ones asked for`() {
        val yes = answered(RequestStatus.APPROVED, shownAt).copy(minutes = 15, grantUntilMillis = shownAt + 30 * 60_000L)
        assertEquals("+30 min", saidYesWords(yes, "").title)
    }

    @Test
    fun `a yes to staying up says so`() {
        val yes = answered(RequestStatus.APPROVED, shownAt, kind = RequestKind.EXTEND_BEDTIME, app = "", label = "").copy(minutes = 15)
        assertEquals(SaidYes("+15 min", "You can stay up a little longer"), saidYesWords(yes, "Game"))
    }

    @Test
    fun `a yes that changes a rule has no minutes`() {
        val yes = answered(RequestStatus.APPROVED, shownAt + 1, kind = RequestKind.SUPERVISED_ACCESS)
        assertEquals(SaidYes("Game is open again", ""), saidYesWords(yes, ""))
    }

    @Test
    fun `an ask that names no app takes the page's app, and with neither the page keeps its own title`() {
        val yes = answered(RequestStatus.APPROVED, shownAt + 1, label = "").copy(minutes = 15)
        assertEquals("Maps is open again", saidYesWords(yes, "Maps").line)
        assertEquals(SaidYes("", ""), saidYesWords(null, ""))
    }
}
