package com.shahaabapps.watchdog.feature.dashboard

import com.shahaabapps.core.model.PairingData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LinkLogicTest {
    private val now = 1_700_000_000_000L
    private val good = PairingData(childId = "c1", code = "123456", childPublicKey = "key")

    @Test fun verifyRejectsUnreadableCode() {
        assertEquals("That isn't a valid pairing code.", verifyQrProblem(null, null))
    }

    @Test fun verifyRejectsAnotherDevicesCode() {
        assertEquals("That code is for a different device.", verifyQrProblem(good, expectedChildId = "c2"))
    }

    @Test fun verifyNeedsTheKey() {
        assertEquals(
            "This device's app is out of date — update Okiddo Kids, then try again.",
            verifyQrProblem(good.copy(childPublicKey = null), "c1"),
        )
    }

    @Test fun verifyAcceptsAMatchingCode() {
        assertNull(verifyQrProblem(good, "c1"))
        assertNull(verifyQrProblem(good, null))
    }

    @Test fun approvalOutcomes() {
        assertEquals(LinkState.Success(null, "c1"), approvalOutcome(true, "c1"))
        assertEquals(true, (approvalOutcome(false, "c1") as LinkState.Error).message.contains("said no"))
        assertEquals(true, (approvalOutcome(null, "c1") as LinkState.Error).message.contains("in time"))
    }

    @Test fun restoreWithoutWaitIsZero() {
        assertEquals(0, restoreWaitMinutes(null, now))
        assertEquals(0, restoreWaitMinutes(mapOf("other" to 1), now))
        assertEquals(0, restoreWaitMinutes(mapOf("pendingUntilMillis" to 0L), now))
    }

    @Test fun restoreWaitRoundsDownButIsAtLeastOne() {
        assertEquals(30, restoreWaitMinutes(mapOf("pendingUntilMillis" to now + 30 * 60_000L + 59_000L), now))
        assertEquals(1, restoreWaitMinutes(mapOf("pendingUntilMillis" to now + 1_000), now))
        assertEquals(1, restoreWaitMinutes(mapOf("pendingUntilMillis" to now - 1_000), now))
        assertEquals(2, restoreWaitMinutes(mapOf("pendingUntilMillis" to (now + 120_000L).toDouble()), now))
    }

    @Test fun flaggedIdsKeepsTrueOnes() {
        assertEquals(setOf("a", "c"), flaggedIds(listOf("a", "b", "c"), arrayOf(true, false, true)))
        assertEquals(emptySet<String>(), flaggedIds(emptyList(), emptyArray()))
    }
}
