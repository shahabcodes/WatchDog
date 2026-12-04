package com.shahaabapps.shield.enforcement

import com.shahaabapps.core.model.RequestKind
import org.junit.Assert.assertEquals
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
            assertEquals(reason, "Game is off for now", blockTitle(variant, "Game"))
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
}
