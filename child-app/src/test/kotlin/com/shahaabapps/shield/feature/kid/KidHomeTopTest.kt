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
    fun homeIsNotAtBedtimeWhileAParentHasOpenedTheApps() {
        val focus = com.shahaabapps.core.model.FocusSettings(
            bedtime = com.shahaabapps.core.model.FocusWindow(enabled = true, startMinute = 21 * 60, endMinute = 7 * 60),
        )
        // Wednesday 7 January 2026, 11 PM.
        val night = java.time.LocalDateTime.of(2026, 1, 7, 23, 0)
        val now = 1_000_000L
        assertEquals(RestKind.BEDTIME, restNow(focus, night, now)?.kind)
        // One more hour given: the apps are open, so Home is the day's.
        assertNull(restNow(focus, night, now, liftedUntilMillis = now + 60_000L))
        // It ran out: bedtime again.
        assertEquals(RestKind.BEDTIME, restNow(focus, night, now, liftedUntilMillis = now)?.kind)
    }

    @Test
    fun closeAppsStaysOnHomeWhateverWasGivenAtBedtime() {
        val now = 1_000_000L
        val focus = com.shahaabapps.core.model.FocusSettings(closedUntilMillis = now + 60_000L)
        val night = java.time.LocalDateTime.of(2026, 1, 7, 23, 0)
        assertEquals(RestKind.CLOSED, restNow(focus, night, now, liftedUntilMillis = now + 3_600_000L)?.kind)
    }

    @Test
    fun atARestTimeAnAppSaysWhichOneClosesIt() {
        val open = app("A", 5)
        assertEquals("Bedtime", homeAppLine(open.copy(closedByRest = RestKind.BEDTIME), 0L))
        assertEquals("School", homeAppLine(open.copy(closedByRest = RestKind.SCHOOL), 0L))
        assertEquals("Quiet time", homeAppLine(open.copy(closedByRest = RestKind.QUIET), 0L))
        assertEquals("Closed", homeAppLine(open.copy(closedByRest = RestKind.CLOSED), 0L))
        assertEquals(true, homeAppClosed(open.copy(closedByRest = RestKind.BEDTIME), 0L))
        assertEquals(false, homeAppClosed(open, 0L))
        // Its time being up is not what closes it then.
        assertEquals(false, homeAppTimeUp(app("A", 30, limit = 30).copy(closedByRest = RestKind.BEDTIME), 0L))
    }

    @Test
    fun aRestTimeLeavesOpenWhatThePhoneLeavesOpen() {
        val focus = com.shahaabapps.core.model.FocusSettings(
            bedtime = com.shahaabapps.core.model.FocusWindow(
                enabled = true, startMinute = 21 * 60, endMinute = 7 * 60, allowedPackages = setOf("pkg.books"),
            ),
        )
        val kept = setOf("pkg.dialer")
        assertEquals(true, restCloses(RestKind.BEDTIME, focus, "pkg.game", kept, letThrough = false))
        assertEquals(false, restCloses(RestKind.BEDTIME, focus, "pkg.books", kept, letThrough = false))
        assertEquals(false, restCloses(RestKind.BEDTIME, focus, "pkg.dialer", kept, letThrough = false))
        assertEquals(false, restCloses(RestKind.BEDTIME, focus, "pkg.game", kept, letThrough = true))
        // "Close apps" closes the ones Bedtime keeps open too.
        assertEquals(true, restCloses(RestKind.CLOSED, focus, "pkg.books", kept, letThrough = false))
        assertEquals(false, restCloses(RestKind.CLOSED, focus, "pkg.dialer", kept, letThrough = false))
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
        assertEquals("All used", homeAppLine(app("A", 30, limit = 30), 0L))
        assertEquals("Time is up", homeAppLine(app("A", 30, limit = 30), 0L, inAskSheet = true))
        assertEquals("Closed", homeAppLine(app("A", 0, blocked = true), 0L))
        assertEquals("Open", homeAppLine(app("A", 5), 0L))
        // Let through by a parent: what is left of that, also on a closed app, unless the limit leaves more.
        val until = 30 * 60_000L
        assertEquals("${formatDur(30)} left", homeAppLine(app("A", 0, blocked = true, allowedUntil = until), 0L))
        assertEquals("${formatDur(20)} left", homeAppLine(app("A", 60, limit = 60, allowedUntil = until), 10 * 60_000L))
        assertEquals("${formatDur(50)} left", homeAppLine(app("A", 10, limit = 60, allowedUntil = until), 0L))
    }

    @Test
    fun timeAParentGaveCountsInTheBigNumberUntilItRunsOut() {
        val state = KidUiState(apps = listOf(app("A", 60, limit = 60, allowedUntil = 30 * 60_000L)), loading = false)
        assertEquals(formatDur(30), playTime(state, null, nowMillis = 0L).big)
        assertEquals("All used for today", playTime(state, null, nowMillis = 30 * 60_000L).sub)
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
