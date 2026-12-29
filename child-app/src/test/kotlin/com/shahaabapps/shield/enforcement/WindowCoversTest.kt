package com.shahaabapps.shield.enforcement

import com.shahaabapps.core.model.BlockAttemptReason
import com.shahaabapps.core.model.RequestKind
import com.shahaabapps.core.model.TimeRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which covers of a small window get "Open … full screen": only those whose app is open. */
class WindowCoversTest {

    private val pkg = "com.example.video"

    /** Every reason an app is closed with, and no reason at all. */
    private val closedReasons = listOf(
        DAILY_LIMIT_REASON,
        withFacts(DAILY_LIMIT_REASON, HOUR),
        "Blocked at this time",
        OUTSIDE_HOURS_REASON,
        "This app is blocked",
        "This new app is waiting for your parent to allow it.",
        INSTALL_GUARD_REASON,
        PICTURE_REASON,
        pictureReason(MINUTE_MS),
        HIDDEN_REASON,
        "Bedtime — time to wind down 😴",
        "School time — stay focused 📚",
        QUIET_REASON,
        quietReason(HOUR),
        closedNowReason(0L),
        "It's off-limits right now.",
        // Even a closed app's reason that reads like the small-window rule gets no button.
        "multi-window off",
        "floating player off",
        null,
    )

    @Test
    fun `a cover for an app closed by any rule never gets the open full screen button`() {
        for (reason in closedReasons) {
            for (kind in BlockAttemptReason.entries) {
                val cover = closedAppCover(pkg, BlockDecision("YouTube", reason, kind))
                assertNull("$reason $kind", cover.windowRule)
                assertFalse("$reason $kind", cover.offersFullScreen)
            }
        }
    }

    @Test
    fun `a closed app's cover keeps the closed page's words and ask`() {
        val closed = closedAppCover(pkg, BlockDecision("YouTube", "This app is blocked", BlockAttemptReason.BLOCKED))
        assertEquals("YouTube is closed", closed.title)
        assertEquals(RequestKind.UNLOCK_APP, closed.ask?.kind)
        assertEquals(pkg, closed.ask?.appPackage)

        val bedtime = closedAppCover(pkg, BlockDecision("YouTube", "Bedtime — time to wind down 😴", BlockAttemptReason.BEDTIME))
        assertTrue(bedtime.dark)
        assertEquals(RequestKind.EXTEND_BEDTIME, bedtime.ask?.kind)

        val picture = closedAppCover(pkg, BlockDecision("YouTube", pictureReason(MINUTE_MS), BlockAttemptReason.PICTURE))
        assertNull(picture.ask)
        assertNull(picture.askLabel)
        assertFalse(picture.offersFullScreen)
    }

    @Test
    fun `only the small-window and the floating-video covers get the button`() {
        val small = windowRuleCover(WindowRule.SMALL_WINDOW, pkg, "YouTube")
        assertTrue(small.offersFullScreen)
        assertEquals("No small windows for YouTube", small.title)
        assertEquals("multi-window off", small.reason)
        assertEquals(BlockAttemptReason.MULTI_WINDOW, small.kind)

        val floating = windowRuleCover(WindowRule.FLOATING, pkg, "YouTube")
        assertTrue(floating.offersFullScreen)
        assertEquals("YouTube can't float", floating.title)
        assertEquals("The small video over other apps is off. Open it full screen instead.", floating.message)
        assertEquals("floating player off", floating.reason)

        for (cover in listOf(small, floating)) {
            assertNull(cover.ask)
            assertNull(cover.askLabel)
            assertFalse(cover.dark)
            assertEquals(pkg, cover.pkg)
        }
    }

    @Test
    fun `the small-window words say rest times only where that is the rule`() {
        val always = windowRuleCover(WindowRule.SMALL_WINDOW, pkg, "YouTube")
        val restTimes = windowRuleCover(WindowRule.SMALL_WINDOW, pkg, "YouTube", restTimesOnly = true)
        assertEquals("Pop-up and split-screen view are turned off by your parent.", always.message)
        assertEquals("Pop-ups and split screen are off at rest times.", restTimes.message)
        assertTrue(restTimes.offersFullScreen)
    }

    @Test
    fun `the button is decided from what the cover is, never from its words`() {
        val small = windowRuleCover(WindowRule.SMALL_WINDOW, pkg, "YouTube")
        // The same words on a cover that is not a small-window cover: no button.
        assertFalse(small.copy(windowRule = null).offersFullScreen)
        assertFalse(small.copy(kind = BlockAttemptReason.BLOCKED).offersFullScreen)
        assertFalse(small.copy(kind = BlockAttemptReason.BEDTIME).offersFullScreen)
        // A cover with something to ask for is a closed app's cover.
        val ask = TimeRequest(kind = RequestKind.UNLOCK_APP, appPackage = pkg)
        assertFalse(small.copy(ask = ask).offersFullScreen)
        assertFalse(small.copy(askLabel = "Ask to open it").offersFullScreen)
        // A closed app's cover with a small-window title is still a closed app's cover.
        val closed = closedAppCover(pkg, BlockDecision("YouTube", "This app is blocked", BlockAttemptReason.MULTI_WINDOW))
        assertFalse(closed.copy(title = small.title, message = small.message, reason = small.reason).offersFullScreen)
    }

    private companion object {
        const val HOUR = 60
        const val MINUTE_MS = 60_000L
    }
}
