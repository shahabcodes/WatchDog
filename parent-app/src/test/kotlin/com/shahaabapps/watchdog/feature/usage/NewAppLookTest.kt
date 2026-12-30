package com.shahaabapps.watchdog.feature.usage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The four one-tap answers about a new app: each is a rule its own page could have saved. */
class NewAppLookTest {

    /** A new app's page as it opens: held with screenshots, or closed, until the parent decides. */
    private fun start(closed: Boolean) = RuleDraft.of(rule = null, newApp = true, newAppBlocked = closed)

    private fun saved(answer: LookAnswer, closed: Boolean = true) = start(closed).answered(answer).toRule("com.chat", "Chat")

    @Test
    fun `thirty minutes a day opens it with that limit and no screenshots`() {
        val rule = saved(LookAnswer.LIMIT)
        assertFalse(rule.blocked)
        assertEquals(LOOK_LIMIT_MINUTES, rule.dailyLimitMinutes)
        assertEquals(0, rule.watchEverySeconds)
    }

    @Test
    fun `with screenshots opens it watched and unlimited`() {
        val rule = saved(LookAnswer.SCREENSHOTS)
        assertFalse(rule.blocked)
        assertNull(rule.dailyLimitMinutes)
        assertTrue(rule.watchEverySeconds > 0)
    }

    @Test
    fun `open fully leaves nothing on it`() {
        val rule = saved(LookAnswer.OPEN, closed = false)
        assertFalse(rule.blocked)
        assertNull(rule.dailyLimitMinutes)
        assertEquals(0, rule.watchEverySeconds)
        assertTrue(rule.schedule.isEmpty())
    }

    @Test
    fun `keep closed closes it, whichever way it was held`() {
        assertTrue(saved(LookAnswer.CLOSED, closed = true).blocked)
        val fromWatched = saved(LookAnswer.CLOSED, closed = false)
        assertTrue(fromWatched.blocked)
        // Nothing is promised for when it is opened later: no screenshots are kept in store.
        assertEquals(0, fromWatched.watchEverySeconds)
    }

    @Test
    fun `the note says whether it is open or stays closed`() {
        assertEquals("Chat is open", lookSavedNote("Chat", LookAnswer.LIMIT))
        assertEquals("Chat is open", lookSavedNote("Chat", LookAnswer.OPEN))
        assertEquals("Chat stays closed", lookSavedNote("Chat", LookAnswer.CLOSED))
    }
}
