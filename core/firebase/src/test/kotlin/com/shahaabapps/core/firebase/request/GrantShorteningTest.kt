package com.shahaabapps.core.firebase.request

import com.shahaabapps.core.model.RequestKind
import com.shahaabapps.core.model.RequestStatus
import com.shahaabapps.core.model.TimeRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GrantShorteningTest {
    private val minute = 60_000L
    private val now = 1_000 * minute

    /** An approved ask for [pkg], approved [agoMin] minutes ago for [minutes], or until [until] when set. */
    private fun grant(
        id: String,
        pkg: String = "a",
        agoMin: Long = 0,
        minutes: Int = 30,
        until: Long = 0L,
        kind: RequestKind = RequestKind.MORE_TIME,
        status: RequestStatus = RequestStatus.APPROVED,
    ) = TimeRequest(
        id = id, kind = kind, appPackage = pkg, minutes = minutes, status = status,
        createdAtMillis = now - agoMin * minute, respondedAtMillis = now - agoMin * minute, grantUntilMillis = until,
    )

    @Test
    fun aGrantEndsWhenTheParentSaid_elseSoManyMinutesAfterItWasApproved() {
        assertEquals(now + 30 * minute, grant("g").grantEndMillis())
        assertEquals(now + 5 * minute, grant("g", until = now + 5 * minute).grantEndMillis())
        // Asked at one time and answered later: counted from the answer, as the phone does.
        val answeredLater = grant("g", agoMin = 10).copy(respondedAtMillis = now)
        assertEquals(now + 30 * minute, answeredLater.grantEndMillis())
        assertEquals(0L, grant("g", status = RequestStatus.PENDING).grantEndMillis())
        assertEquals(0L, grant("g", status = RequestStatus.DENIED).grantEndMillis())
        // No length of its own: the phone's default, which is not known here.
        assertEquals(0L, grant("g", minutes = 0).grantEndMillis())
    }

    @Test
    fun onlyAppsWithExtraTimeStillRunningCanBeShortened() {
        val requests = listOf(
            grant("1", pkg = "a"),
            grant("2", pkg = "b", agoMin = 45),
            grant("3", pkg = "c", status = RequestStatus.PENDING),
            grant("4", pkg = "", kind = RequestKind.EXTEND_BEDTIME, minutes = 60),
            grant("5", pkg = "d", kind = RequestKind.LIFT_HOURS),
        )
        assertEquals(setOf("a"), shortenable(requests, now))
        assertEquals(now + 30 * minute, runningGrantEnd(requests, "a", now))
        assertEquals(0L, runningGrantEnd(requests, "b", now))
        assertEquals(0L, runningGrantEnd(requests, "", now))
    }

    @Test
    fun fifteenMinutesComeOffTheEnd_andNothingElseIsWritten() {
        val cuts = shortenPlan(listOf(grant("1"), grant("2", pkg = "b")), "a", now)
        assertEquals(listOf(GrantCut("1", now + 15 * minute)), cuts)
    }

    @Test
    fun aGrantWithLessThanFifteenMinutesLeftEndsNow_neverEarlier() {
        val cuts = shortenPlan(listOf(grant("1", agoMin = 25)), "a", now)
        assertEquals(listOf(GrantCut("1", now)), cuts)
    }

    @Test
    fun everyChangeIsEarlierThanBefore_andNoneIsZero() {
        val requests = listOf(
            grant("new", agoMin = 1, minutes = 20),
            grant("long", agoMin = 5, until = now + 40 * minute),
            grant("short", agoMin = 20, minutes = 25),
            grant("other", pkg = "b"),
        )
        val cuts = shortenPlan(requests, "a", now)
        val before = requests.associate { it.id to it.grantEndMillis() }
        assertTrue(cuts.isNotEmpty())
        cuts.forEach { cut ->
            assertTrue("${cut.id} must end earlier", cut.untilMillis < before.getValue(cut.id))
            assertTrue(cut.untilMillis >= now - 1)
        }
        // "short" ended before the new end anyway, and another app's grant is never touched.
        assertEquals(setOf("long"), cuts.map { it.id }.toSet())
        assertEquals(now + 25 * minute, cuts.single().untilMillis)
    }

    @Test
    fun theApprovalThePhoneGoesByStaysInCharge() {
        // The phone goes by the longest (the first of equals) and by when that one was approved.
        // Were a newer one left to outlast it, a rule change that voided the old one would be undone.
        val requests = listOf(
            grant("newer", agoMin = 1, minutes = 31),
            grant("older", agoMin = 30, until = now + 40 * minute),
        )
        val cuts = shortenPlan(requests, "a", now).associate { it.id to it.untilMillis }
        assertEquals(now + 25 * minute, cuts["older"])
        assertEquals(now + 25 * minute - 1, cuts["newer"])
        val after = requests.map { it.copy(grantUntilMillis = cuts[it.id] ?: it.grantUntilMillis) }
        assertEquals("older", after.maxBy { it.grantEndMillis() }.id)
        assertEquals(now + 25 * minute, runningGrantEnd(after, "a", now))
    }

    @Test
    fun nothingIsShortenedWhenNothingRuns_orALengthIsNotKnown() {
        assertEquals(emptyList<GrantCut>(), shortenPlan(emptyList(), "a", now))
        assertEquals(emptyList<GrantCut>(), shortenPlan(listOf(grant("1", agoMin = 45)), "a", now))
        assertEquals(emptyList<GrantCut>(), shortenPlan(listOf(grant("1")), "", now))
        assertEquals(emptyList<GrantCut>(), shortenPlan(listOf(grant("1")), "a", now, minutes = 0))
        // An approval without a length may be the one in charge on the phone: hands off.
        val unknown = grant("2", kind = RequestKind.UNLOCK_APP, minutes = 0, agoMin = 10)
        assertEquals(emptyList<GrantCut>(), shortenPlan(listOf(grant("1"), unknown), "a", now))
        // A day later it is surely over, and no longer in the way.
        val old = grant("3", kind = RequestKind.UNLOCK_APP, minutes = 0, agoMin = 2 * 24 * 60)
        assertEquals(listOf(GrantCut("1", now + 15 * minute)), shortenPlan(listOf(grant("1"), old), "a", now))
    }

    @Test
    fun bedtimeIsOpenWhileAnApprovedStayUpRuns() {
        val stayUp = grant("1", pkg = "", kind = RequestKind.EXTEND_BEDTIME, minutes = 60, agoMin = 20)
        assertEquals(now + 40 * minute, stayUpUntil(listOf(stayUp), now))
        assertEquals(0L, stayUpUntil(listOf(stayUp), now + 41 * minute))
        assertEquals(0L, stayUpUntil(listOf(stayUp.copy(status = RequestStatus.PENDING)), now))
        // More time for one app is not bedtime opened.
        assertEquals(0L, stayUpUntil(listOf(grant("2")), now))
        // A bedtime hour is never something "- 15 min" takes from.
        assertEquals(emptySet<String>(), shortenable(listOf(stayUp), now))
    }
}
