package com.shahaabapps.shield.enforcement

import com.shahaabapps.core.model.RequestKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every reason Shield blocks with gets the right block screen and ask. */
class BlockVariantTest {

    @Test
    fun `only the daily limit is time's up`() {
        assertEquals(BlockVariant.TIMESUP, variantFor(DAILY_LIMIT_REASON))
        assertEquals(RequestKind.MORE_TIME, askRequestFor(variantFor(DAILY_LIMIT_REASON), "p", "Game").kind)
    }

    @Test
    fun `both set-hours blocks are a plain block that asks to allow the app`() {
        for (reason in listOf("Blocked at this time", "Outside allowed hours")) {
            val variant = variantFor(reason)
            assertEquals(reason, BlockVariant.BLOCKED, variant)
            assertEquals(reason, "Game is closed", blockTitle(variant, "Game"))
            assertEquals(reason, RequestKind.UNLOCK_APP, askRequestFor(variant, "p", "Game", reason).kind)
            assertEquals(reason, RequestKind.LIFT_HOURS, secondAskFor(variant, "p", reason)?.kind)
        }
    }

    @Test
    fun `focus times keep their own screens`() {
        assertEquals(BlockVariant.BEDTIME, variantFor("Bedtime — time to wind down 😴"))
        assertEquals(BlockVariant.BEDTIME, variantFor("Quiet time you set, like bedtime 😴"))
        assertEquals(BlockVariant.SCHOOL, variantFor("School time — stay focused 📚"))
    }

    @Test
    fun `other reasons are a plain block`() {
        for (reason in listOf(
            "This app is blocked",
            "This new app is waiting for your parent to allow it.",
            INSTALL_GUARD_REASON,
            "It's off-limits right now.",
            "Pop-up and split-screen view are turned off by your parent.",
        )) {
            assertEquals(reason, BlockVariant.BLOCKED, variantFor(reason))
        }
    }

    @Test
    fun `a parent's Close apps gets its own screen, with a way to ask`() {
        val reason = closedNowReason(0L)
        assertTrue(reason.startsWith(CLOSED_NOW_REASON))
        assertEquals(BlockVariant.CLOSED_NOW, variantFor(reason))
        assertEquals("Apps are closed for now", blockTitle(BlockVariant.CLOSED_NOW, "YouTube"))
        val until = reason.removePrefix(CLOSED_NOW_REASON)
        assertEquals(
            "Your parent closed your apps until $until. You can ask them for YouTube below.",
            blockMessage(BlockVariant.CLOSED_NOW, "YouTube", reason),
        )
        assertEquals("Ask to use this app", askLabelFor(BlockVariant.CLOSED_NOW))
    }

    @Test
    fun `still open shows the apps used most today first, four at most`() {
        fun app(name: String, line: String = "Open") = OpenApp("pkg.$name", name, line)
        val open = listOf(
            app("Zed") to 0, app("Clock") to 0, app("Roblox", StillOpen.line(31)) to 29,
            app("Chrome") to 12, app("Maps") to 3, app("Notes") to 0,
        )
        assertEquals(listOf("Roblox", "Chrome", "Maps", "Clock"), StillOpen.pick(open).map { it.label })
        assertEquals("31m left", StillOpen.pick(open).first().line)
    }

    @Test
    fun `an app with no limit, or kept open by a parent after its time ran out, just says Open`() {
        assertEquals("Open", StillOpen.line(null))
        assertEquals("Open", StillOpen.line(0))
        assertEquals("Open", StillOpen.line(-5))
        assertEquals("12m left", StillOpen.line(12))
    }
}
