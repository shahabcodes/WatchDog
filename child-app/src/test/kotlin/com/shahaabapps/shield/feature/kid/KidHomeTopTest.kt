package com.shahaabapps.shield.feature.kid

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KidHomeTopTest {

    private fun app(label: String, minutes: Int, limit: Int? = null, blocked: Boolean = false, allowedUntil: Long = 0L) =
        KidApp(label, null, minutes, limit, blocked, allowedUntil, "pkg.$label")

    @Test
    fun greetsByTheTimeOfDayAndByName() {
        assertEquals("Good morning, Leo", kidGreeting(8, "Leo"))
        assertEquals("Good afternoon, Leo", kidGreeting(13, " Leo "))
        assertEquals("Good evening, Leo", kidGreeting(21, "Leo"))
        assertEquals("Good evening", kidGreeting(2, ""))
    }

    @Test
    fun beforeTodayLoadsItShowsADashNotATime() {
        val time = playTime(KidUiState(loading = true), null)
        assertEquals(NOT_LOADED, time.big)
    }

    @Test
    fun addsUpWhatIsLeftAcrossAppsWithALimit() {
        val state = KidUiState(
            totalMinutes = 70,
            apps = listOf(app("A", 30, limit = 60), app("B", 40, limit = 45), app("C", 100)),
            loading = false,
        )
        val time = playTime(state, null)
        assertEquals("You can play for", time.headline)
        assertEquals(formatDur(35), time.big)
    }

    @Test
    fun anAppOverItsLimitCountsAsNothingLeftNotLessThanNothing() {
        val state = KidUiState(apps = listOf(app("A", 90, limit = 60), app("B", 10, limit = 30)), loading = false)
        assertEquals(formatDur(20), playTime(state, null).big)
    }

    @Test
    fun aBlockedAppAddsNoTime() {
        val state = KidUiState(apps = listOf(app("A", 0, limit = 60, blocked = true), app("B", 10, limit = 30)), loading = false)
        assertEquals(formatDur(20), playTime(state, null).big)
    }

    @Test
    fun withNoLimitsItShowsTodaysScreenTime() {
        val state = KidUiState(totalMinutes = 50, apps = listOf(app("A", 50)), loading = false)
        val time = playTime(state, null)
        assertEquals("Screen time today", time.headline)
        assertEquals(formatDur(50), time.big)
    }

    @Test
    fun duringARestTimeItNamesItAndSaysUntilWhen() {
        val state = KidUiState(apps = listOf(app("A", 10, limit = 60)), loading = false)
        val time = playTime(state, KidRest(RestKind.BEDTIME, untilMinute = 7 * 60))
        assertEquals("Bedtime", time.headline)
        assertEquals("until 7 AM", time.big)
    }

    @Test
    fun underTheTimeLeftItSaysWhenBedtimeStarts() {
        val state = KidUiState(apps = listOf(app("A", 10, limit = 60)), loading = false)
        assertEquals("Bedtime is at 9 PM", playTime(state, null, bedtimeAt = 21 * 60).sub)
        assertEquals("left today", playTime(state, null).sub)
        val used = KidUiState(apps = listOf(app("A", 60, limit = 60)), loading = false)
        assertEquals("All used for today", playTime(used, null, bedtimeAt = 21 * 60).sub)
    }

    @Test
    fun homeShowsLimitedAppsFirstThenTheMostUsed() {
        val apps = listOf(app("A", 100), app("B", 5, limit = 30), app("C", 50), app("D", 1), app("E", 70))
        assertEquals(listOf("B", "A", "E", "C", "D"), homeApps(apps).map { it.label })
    }

    @Test
    fun anAppsLineSaysWhatIsLeftOrThatItIsBlocked() {
        assertEquals("${formatDur(20)} left", homeAppLine(app("A", 10, limit = 30), 0L))
        assertEquals("Time is up", homeAppLine(app("A", 30, limit = 30), 0L))
        assertEquals("Closed", homeAppLine(app("A", 0, blocked = true), 0L))
        assertEquals("Open", homeAppLine(app("A", 5), 0L))
        assertEquals("Open for now", homeAppLine(app("A", 0, blocked = true, allowedUntil = 10L), 5L))
    }

    @Test
    fun aChildKeepsTheSameColourAndCharacter() {
        assertEquals(kidColorOf("child-1"), kidColorOf("child-1"))
        assertEquals(kidCharacterOf("child-1"), kidCharacterOf("child-1"))
    }

    @Test
    fun aStoredPickIsReadBackAndAnUnknownOneIsIgnored() {
        assertEquals(com.shahaabapps.core.ui.components.ChildCharacter.EMMA, KidPicture.characterNamed("EMMA"))
        assertNull(KidPicture.characterNamed("NOBODY"))
        assertNull(KidPicture.characterNamed(null))
    }

    @Test
    fun aStoredColourIsReadBackAndAnUnknownOneIsIgnored() {
        assertEquals(com.shahaabapps.core.ui.theme.ChildColor.GREEN, KidPicture.colourNamed("GREEN"))
        assertNull(KidPicture.colourNamed("NO_SUCH_COLOUR"))
        assertNull(KidPicture.colourNamed(null))
    }

    @Test
    fun everyColourHasItsOwnSwatch() {
        val colours = com.shahaabapps.core.ui.theme.ChildColor.entries
        assertEquals(colours.size, colours.map { swatchStrong(it) }.toSet().size)
    }
}
