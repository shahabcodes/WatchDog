package com.shahaabapps.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimeRequestTest {

    private fun ask(kind: RequestKind, label: String = "TikTok", minutes: Int = 15) =
        TimeRequest(kind = kind, appLabel = label, minutes = minutes)

    @Test fun summaries() {
        assertEquals("15 more minutes of TikTok", ask(RequestKind.MORE_TIME).summary)
        assertEquals("15 more minutes", ask(RequestKind.MORE_TIME, label = " ").summary)
        assertEquals("to unlock TikTok", ask(RequestKind.UNLOCK_APP).summary)
        assertEquals("to stay up 15 more minutes", ask(RequestKind.EXTEND_BEDTIME).summary)
        assertEquals("to use TikTok during school", ask(RequestKind.USE_IN_SCHOOL).summary)
        assertEquals("to use TikTok with supervision (you get screenshots)", ask(RequestKind.SUPERVISED_ACCESS).summary)
        assertEquals("to remove the set hours on TikTok", ask(RequestKind.LIFT_HOURS).summary)
        assertEquals("to install TikTok from outside the Play Store", ask(RequestKind.ALLOW_INSTALL).summary)
    }

    @Test fun blankLabelSaysAnApp() {
        RequestKind.entries.filter { it != RequestKind.MORE_TIME && it != RequestKind.EXTEND_BEDTIME }.forEach {
            assertTrue(it.name, ask(it, label = "").summary.contains("an app"))
        }
    }

    // ---- activeGrants ----

    private fun grant(pkg: String, until: Long, status: RequestStatus = RequestStatus.APPROVED) =
        TimeRequest(appPackage = pkg, status = status, grantUntilMillis = until)

    @Test fun noRequestsNoGrants() = assertEquals(emptyMap<String, Long>(), activeGrants(emptyList(), 100))

    @Test fun onlyApprovedRunningAppGrantsCount() {
        val grants = activeGrants(
            listOf(
                grant("a", 200),
                grant("b", 100), // ends now: over
                grant("c", 50),
                grant("d", 500, RequestStatus.PENDING),
                grant("e", 500, RequestStatus.DENIED),
                grant("", 500),
                grant(" ", 500),
                grant("f", 0),
            ),
            nowMillis = 100,
        )
        assertEquals(mapOf("a" to 200L), grants)
    }

    @Test fun latestGrantPerAppWins() {
        val grants = activeGrants(listOf(grant("a", 200), grant("a", 900), grant("a", 50), grant("b", 300)), 100)
        assertEquals(mapOf("a" to 900L, "b" to 300L), grants)
    }
}
