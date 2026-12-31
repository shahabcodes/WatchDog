package com.shahaabapps.shield.enforcement

import com.shahaabapps.core.model.AppRule
import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.core.model.FocusWindow
import com.shahaabapps.core.model.RequestKind
import com.shahaabapps.core.model.TimeWindow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every reason Shield blocks with gets the right block screen and ask. */
class BlockVariantTest {

    @Test
    fun `only the daily limit is time's up`() {
        assertEquals(BlockVariant.TIMESUP, variantFor(DAILY_LIMIT_REASON))
        assertEquals(RequestKind.MORE_TIME, askRequestFor(variantFor(DAILY_LIMIT_REASON), "p", "Game")?.kind)
    }

    @Test
    fun `both set-hours blocks are a plain block that asks to allow the app`() {
        for (reason in listOf("Blocked at this time", "Outside allowed hours")) {
            val variant = variantFor(reason)
            assertEquals(reason, BlockVariant.BLOCKED, variant)
            assertEquals(reason, "Game is closed right now", blockTitle(variant, "Game", reason))
            assertEquals(reason, RequestKind.UNLOCK_APP, askRequestFor(variant, "p", "Game", reason)?.kind)
            assertEquals(reason, RequestKind.LIFT_HOURS, secondAskFor(variant, "p", reason)?.kind)
        }
    }

    @Test
    fun `focus times keep their own screens`() {
        assertEquals(BlockVariant.BEDTIME, variantFor("Bedtime — time to wind down 😴"))
        assertEquals(BlockVariant.QUIET, variantFor("Quiet time you set, like bedtime 😴"))
        assertEquals(BlockVariant.SCHOOL, variantFor("School time — stay focused 📚"))
    }

    @Test
    fun `a quiet time has its own page and nothing to ask for`() {
        val reason = quietReason(QUIET_ENDS)
        assertTrue(reason.startsWith(QUIET_REASON))
        for (r in listOf(reason, QUIET_REASON)) {
            assertEquals(r, BlockVariant.QUIET, variantFor(r))
            assertNull(r, askRequestFor(BlockVariant.QUIET, "p", "Game", r))
            assertNull(r, secondAskFor(BlockVariant.QUIET, "p", r))
            assertEquals(r, "Quiet time", blockTitle(BlockVariant.QUIET, "Game", r))
        }
        assertNull(askLabelFor(BlockVariant.QUIET))
        assertEquals("You set this one yourself. It ends at 6:40 PM.", blockMessage(BlockVariant.QUIET, "Game", reason))
        assertEquals("You set this one yourself.", blockMessage(BlockVariant.QUIET, "Game", QUIET_REASON))
    }

    @Test
    fun `bedtime still asks to stay up, and only bedtime does`() {
        assertEquals(RequestKind.EXTEND_BEDTIME, askRequestFor(BlockVariant.BEDTIME, "p", "Game")?.kind)
        assertEquals("Ask to stay up 15 minutes", askLabelFor(BlockVariant.BEDTIME))
        val others = BlockVariant.entries - BlockVariant.BEDTIME
        assertTrue(others.none { askRequestFor(it, "p", "Game")?.kind == RequestKind.EXTEND_BEDTIME })
    }

    @Test
    fun `a closed app's title says why it is closed`() {
        val closed = BlockVariant.BLOCKED
        assertEquals("Game is closed", blockTitle(closed, "Game", "This app is blocked"))
        assertEquals("Game is closed", blockTitle(closed, "Game"))
        assertEquals("Game is new here", blockTitle(closed, "Game", "This new app is waiting for your parent to allow it."))
        assertEquals("Game closed itself", blockTitle(closed, "Game", pictureReason(MINUTE_MS)))
        assertEquals("Game stays closed", blockTitle(closed, "Game", INSTALL_GUARD_REASON))
        assertEquals("Game is closed right now", blockTitle(closed, "Game", "Outside allowed hours"))
    }

    @Test
    fun `the page says the app's hours and its limit, and nothing else about the reason changes`() {
        val hours = TimeWindow(startMinuteOfDay = 16 * HOUR, endMinuteOfDay = 20 * HOUR)
        val open = reasonWithFacts("Outside allowed hours", AppRule(schedule = listOf(hours)), isoDayOfWeek = 1).orEmpty()
        assertTrue(open.startsWith("Outside allowed hours"))
        assertEquals(BlockVariant.BLOCKED, variantFor(open))
        assertTrue(isHoursBlock(open))
        assertEquals("Open 4 PM to 8 PM.", blockMessage(BlockVariant.BLOCKED, "Game", open))
        assertEquals("Ask to open it now", askLabelFor(BlockVariant.BLOCKED, open))
        assertEquals("Ask to open it", askLabelFor(BlockVariant.BLOCKED, "Blocked by your parent"))
        assertEquals(RequestKind.UNLOCK_APP, askRequestFor(variantFor(open), "p", "Game", open)?.kind)
        assertEquals(RequestKind.LIFT_HOURS, secondAskFor(variantFor(open), "p", open)?.kind)

        val used = reasonWithFacts(DAILY_LIMIT_REASON, AppRule(dailyLimitMinutes = HOUR), isoDayOfWeek = 1).orEmpty()
        assertEquals(BlockVariant.TIMESUP, variantFor(used))
        assertEquals("You used your 1 h. It starts again tomorrow.", blockMessage(BlockVariant.TIMESUP, "Game", used))
        assertEquals(RequestKind.MORE_TIME, askRequestFor(variantFor(used), "p", "Game", used)?.kind)
        assertNull(secondAskFor(variantFor(used), "p", used))
    }

    @Test
    fun `hours that are not the whole truth are not said`() {
        val hours = TimeWindow(startMinuteOfDay = 16 * HOUR, endMinuteOfDay = 20 * HOUR, daysOfWeek = setOf(1))
        val reason = "Outside allowed hours"
        // Another day, two stretches, or closed hours beside them: the general sentence stays.
        val rules = listOf(
            AppRule(schedule = listOf(hours)) to 2,
            AppRule(schedule = listOf(hours, hours.copy(startMinuteOfDay = 8 * HOUR, endMinuteOfDay = 9 * HOUR))) to 1,
            AppRule(lockedAllowedHours = listOf(hours), lockedHours = listOf(hours)) to 1,
            AppRule(schedule = listOf(hours.copy(startMinuteOfDay = 22 * HOUR, endMinuteOfDay = 6 * HOUR))) to 1,
        )
        for ((rule, day) in rules) assertEquals(reason, reasonWithFacts(reason, rule, day))
        assertEquals("Blocked at this time", reasonWithFacts("Blocked at this time", AppRule(schedule = listOf(hours)), 1))
        assertEquals(DAILY_LIMIT_REASON, reasonWithFacts(DAILY_LIMIT_REASON, AppRule(), 1))
        assertNull(reasonWithFacts(null, AppRule(), 1))
        assertEquals("Your parent lets you use Game only at set hours.", blockMessage(BlockVariant.BLOCKED, "Game", reason))
        assertEquals(
            "You used your time for today. It starts again tomorrow.",
            blockMessage(BlockVariant.TIMESUP, "Game", DAILY_LIMIT_REASON),
        )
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
            "They open again at $until.",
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

    private companion object {
        const val HOUR = 60
        const val MINUTE_MS = 60_000L

        /** 6:40 PM, as minutes of the day. */
        const val QUIET_ENDS = 18 * HOUR + 40
    }

    @Test
    fun `bedtime and school say when apps really open again`() {
        val night = FocusWindow(enabled = true, startMinute = 21 * 60, endMinute = 7 * 60)
        val school = FocusWindow(enabled = true, startMinute = 7 * 60, endMinute = 14 * 60 + 45, days = setOf(1, 2, 3, 4, 5))
        val bedtime = "Bedtime — time to wind down 😴"
        val friday = 5
        // Friday night: Saturday has no school, so bedtime's own end is the truth.
        val alone = untilOpen(bedtime, FocusSettings(bedtime = night, school = school), 22 * 60, friday)
        assertEquals("Apps open again at 7 AM. Calls still work.", blockMessage(BlockVariant.BEDTIME, "Game", alone))
        // Thursday night: school starts the minute bedtime ends.
        val joined = untilOpen(bedtime, FocusSettings(bedtime = night, school = school), 22 * 60, friday - 1)
        assertEquals("Apps open again at 2:45 PM. Calls still work.", blockMessage(BlockVariant.BEDTIME, "Game", joined))
        // Closed all day, every day: no time is named. The page is the same one either way.
        val always = FocusSettings(bedtime = FocusWindow(enabled = true, startMinute = 0, endMinute = 24 * 60))
        assertEquals(bedtime, untilOpen(bedtime, always, 0, friday))
        assertEquals(BlockVariant.BEDTIME, variantFor(alone))
        assertEquals(BlockVariant.SCHOOL, variantFor(untilOpen("School time — stay focused 📚", FocusSettings(school = school), 600, 1)))
    }
}
