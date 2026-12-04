package com.shahaabapps.shield.enforcement

import com.shahaabapps.shield.enforcement.UsageTracker.AppEvent
import com.shahaabapps.shield.enforcement.UsageTracker.Companion.EVENT_PAUSED
import com.shahaabapps.shield.enforcement.UsageTracker.Companion.EVENT_RESUMED
import com.shahaabapps.shield.enforcement.UsageTracker.Companion.EVENT_SCREEN_OFF
import com.shahaabapps.shield.enforcement.UsageTracker.Companion.EVENT_SHUTDOWN
import com.shahaabapps.shield.enforcement.UsageTracker.Companion.EVENT_STARTUP
import com.shahaabapps.shield.enforcement.UsageTracker.Companion.EVENT_STOPPED
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UsageFromEventsTest {

    private val game = "com.example.game"
    private val chat = "com.example.chat"

    private fun resumed(pkg: String, at: Long, cls: String = "Main") = AppEvent(EVENT_RESUMED, pkg, cls, at)
    private fun paused(pkg: String, at: Long, cls: String = "Main") = AppEvent(EVENT_PAUSED, pkg, cls, at)
    private fun stopped(pkg: String, at: Long, cls: String = "Main") = AppEvent(EVENT_STOPPED, pkg, cls, at)
    private fun system(type: Int, at: Long) = AppEvent(type, "android", null, at)

    private fun usage(events: List<AppEvent>, start: Long = 0L, now: Long) =
        UsageTracker.millisByPackage(events, start, now)

    @Test
    fun `an app still open counts up to now`() {
        val total = usage(listOf(resumed(game, 1_000)), now = 61_000)
        assertEquals(60_000L, total[game])
    }

    @Test
    fun `a closed session counts from open to close`() {
        val total = usage(listOf(resumed(game, 1_000), paused(game, 11_000)), now = 100_000)
        assertEquals(10_000L, total[game])
    }

    @Test
    fun `screen off closes every open session`() {
        val events = listOf(resumed(game, 1_000), system(EVENT_SCREEN_OFF, 4_000))
        assertEquals(3_000L, usage(events, now = 50_000)[game])
    }

    @Test
    fun `a shutdown closes every open session`() {
        val events = listOf(resumed(game, 1_000), system(EVENT_SHUTDOWN, 6_000))
        assertEquals(5_000L, usage(events, now = 50_000)[game])
    }

    @Test
    fun `a start-up after the phone died closes sessions when it was last seen on`() {
        val events = listOf(
            resumed(game, 1_000),
            // Any later event shows the phone was still on then.
            AppEvent(5, chat, null, 3_000),
            // Phone died, then booted much later without a shutdown event.
            system(EVENT_STARTUP, 3_600_000),
        )
        assertEquals(2_000L, usage(events, now = 4_000_000)[game])
    }

    @Test
    fun `two activities of the same app are not counted twice`() {
        val events = listOf(
            resumed(game, 1_000, "Main"),
            resumed(game, 2_000, "Detail"),
            paused(game, 2_500, "Main"),
            stopped(game, 4_000, "Detail"),
        )
        assertEquals(3_000L, usage(events, now = 100_000)[game])
    }

    @Test
    fun `an older app left open without a close event does not keep counting`() {
        val events = listOf(
            resumed(game, 1_000),
            // The game's pause was lost; chat came forward and closed again.
            resumed(chat, 2_000),
            paused(chat, 5_000),
        )
        val total = usage(events, now = 1_000_000)
        assertNull(total[game])
        assertEquals(3_000L, total[chat])
    }

    @Test
    fun `time before the start of the day is clipped`() {
        val events = listOf(resumed(game, 1_000), paused(game, 7_000))
        assertEquals(2_000L, usage(events, start = 5_000, now = 10_000)[game])
    }

    @Test
    fun `a session that ended before the day began counts nothing`() {
        val events = listOf(resumed(game, 1_000), paused(game, 3_000))
        assertNull(usage(events, start = 5_000, now = 10_000)[game])
    }

    @Test
    fun `events without a package are skipped`() {
        val events = listOf(resumed(game, 1_000), AppEvent(EVENT_SCREEN_OFF, null, null, 2_000))
        assertEquals(9_000L, usage(events, now = 10_000)[game])
    }
}
