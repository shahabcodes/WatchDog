package com.shahaabapps.shield.feature.ask

import com.shahaabapps.core.model.RequestKind
import com.shahaabapps.core.model.TimeRequest
import org.junit.Assert.assertEquals
import org.junit.Test

class AskTextTest {

    @Test
    fun askedAgoReadsPlainly() {
        val now = 10_000_000_000L
        assertEquals("Asked just now", askedAgo(now - 20_000, now))
        assertEquals("Asked 5 min ago", askedAgo(now - 5 * 60_000, now))
        assertEquals("Asked 2 h ago", askedAgo(now - 125 * 60_000, now))
        assertEquals("Asked just now", askedAgo(0L, now))
    }

    @Test
    fun summarySpeaksToTheChild() {
        assertEquals(
            "to use YouTube while your parent sees screenshots",
            kidAskSummary(TimeRequest(kind = RequestKind.SUPERVISED_ACCESS, appLabel = "YouTube")),
        )
        assertEquals("for 30 more minutes", kidAskSummary(TimeRequest(kind = RequestKind.MORE_TIME, minutes = 30)))
    }
}
