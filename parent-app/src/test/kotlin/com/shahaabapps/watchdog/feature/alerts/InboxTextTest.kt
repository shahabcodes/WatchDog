package com.shahaabapps.watchdog.feature.alerts

import com.shahaabapps.core.model.TimeRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InboxTextTest {

    @Test
    fun theTitleSaysWhatWaits() {
        assertEquals("One thing needs you", inboxTitle(1, loaded = true))
        assertEquals("3 things need you", inboxTitle(3, loaded = true))
        assertEquals("All caught up", inboxTitle(0, loaded = true))
        // Not "All caught up" before the asks have arrived.
        assertEquals("Inbox", inboxTitle(0, loaded = false))
    }

    @Test
    fun aFilterShowsOnlyItsKindOfRow() {
        val answered = FeedRow.Answered(TimeRequest(id = "a"))
        assertTrue(InboxFilter.ALL.shows(answered))
        assertTrue(InboxFilter.ASKS.shows(answered))
        assertFalse(InboxFilter.BLOCKED.shows(answered))
        assertFalse(InboxFilter.ARRIVALS.shows(answered))
        // "Alerts" is what needs a look now: no row of the history, and no ask, shows under it.
        assertFalse(InboxFilter.ALERTS.shows(answered))
        assertTrue(InboxFilter.ALERTS.showsNotices)
        assertTrue(InboxFilter.ALL.showsNotices)
        assertFalse(InboxFilter.ASKS.showsNotices)
        assertFalse(InboxFilter.ALERTS.showsAsks)
        assertTrue(InboxFilter.ASKS.showsAsks)
    }
}
