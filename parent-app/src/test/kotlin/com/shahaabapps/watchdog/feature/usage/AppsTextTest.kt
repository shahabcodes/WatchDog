package com.shahaabapps.watchdog.feature.usage

import com.shahaabapps.core.model.AppRule
import com.shahaabapps.core.model.InstalledApp
import com.shahaabapps.core.model.PictureCheck
import com.shahaabapps.core.model.TimeWindow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppsTextTest {

    private fun rule(
        limit: Int? = null,
        blocked: Boolean = false,
        watch: Int = 0,
        hours: Boolean = false,
    ) = AppRule(
        packageName = "com.yt",
        appLabel = "YouTube",
        dailyLimitMinutes = limit,
        blocked = blocked,
        watchEverySeconds = watch,
        schedule = if (hours) listOf(TimeWindow(8 * 60, 11 * 60, setOf(1, 2, 3, 4, 5, 6, 7))) else emptyList(),
    )

    private fun row(rule: AppRule? = null, newApp: Boolean = false, newAppsBlocked: Boolean = false) =
        AppRow(
            InstalledApp(packageName = "com.yt", label = "YouTube"),
            minutes = 10,
            rule = rule,
            newApp = newApp,
            newAppsBlocked = newAppsBlocked,
        )

    @Test
    fun `clock times read as 12-hour`() {
        assertEquals("12:00 AM", formatMinutes(0))
        assertEquals("8:05 AM", formatMinutes(8 * 60 + 5))
        assertEquals("12:00 PM", formatMinutes(12 * 60))
        assertEquals("11:59 PM", formatMinutes(23 * 60 + 59))
        assertEquals("8:00 AM – 11:00 AM, 1:00 PM – 2:30 PM", hoursText(listOf(480 to 660, 780 to 870)))
    }

    @Test
    fun `limits and usage read plainly`() {
        assertEquals("No limit", limitLabel(null))
        assertEquals("1h 30m", limitLabel(90))
        assertEquals("4m of 15m", usageLabel(4, 15))
        assertEquals("0m of 15m", usageLabel(-3, 15))
        assertEquals("Not used", usageLabel(0, null))
        assertEquals("2h", usageLabel(120, null))
        assertEquals("Not used today", usedTodayLabel(0))
        assertEquals("Used 45m today", usedTodayLabel(45))
    }

    @Test
    fun `a limit off the chips is custom`() {
        assertFalse(isCustomLimit(null))
        assertFalse(isCustomLimit(30))
        assertTrue(isCustomLimit(45))
    }

    @Test
    fun `the rule page opens on the app's current access`() {
        assertEquals(Access.ALLOWED, initialAccess(null, newApp = false, newAppBlocked = false))
        assertEquals(Access.BLOCKED, initialAccess(rule(blocked = true, watch = 60), newApp = false, newAppBlocked = false))
        assertEquals(Access.WATCHED, initialAccess(rule(watch = 30), newApp = false, newAppBlocked = false))
        assertEquals(Access.WATCHED, initialAccess(null, newApp = true, newAppBlocked = false))
        assertEquals(Access.BLOCKED, initialAccess(null, newApp = true, newAppBlocked = true))
        assertEquals(DEFAULT_WATCH_SECONDS, initialWatchEvery(null))
        assertEquals(DEFAULT_WATCH_SECONDS, initialWatchEvery(rule(watch = 0)))
        assertEquals(15, initialWatchEvery(rule(watch = 15)))
    }

    @Test
    fun `saved times drop empty windows and apply every day`() {
        val schedule = scheduleOf(listOf(480 to 660, 600 to 600, 1320 to 60))
        assertEquals(
            listOf(TimeWindow(480, 660, setOf(1, 2, 3, 4, 5, 6, 7)), TimeWindow(1320, 60, setOf(1, 2, 3, 4, 5, 6, 7))),
            schedule,
        )
    }

    @Test
    fun `list labels count apps and screenshots`() {
        assertEquals("", appCountLabel(loading = true, count = 3))
        assertEquals("1 app", appCountLabel(loading = false, count = 1))
        assertEquals("3 apps", appCountLabel(loading = false, count = 3))
        assertEquals("3 apps · Loading rules…", appCountLabel(loading = false, count = 3, rulesLoading = true))
        assertEquals("1 app · 1 screenshot today", watchedSubtitle(1, 1))
        assertEquals("2 apps · 0 screenshots today", watchedSubtitle(2, 0))
        assertEquals(
            "Closed 8:00 AM – 11:00 AM. Removing them lets the app work at any time; its daily limit stays.",
            hoursAskBody("8:00 AM – 11:00 AM", blocks = true),
        )
    }

    @Test
    fun `hours added on the phone are spelled out`() {
        val evening = TimeWindow(startMinuteOfDay = 960, endMinuteOfDay = 1080)
        val morning = TimeWindow(startMinuteOfDay = 480, endMinuteOfDay = 660)
        assertEquals("", phoneHoursText(null))
        assertEquals("", phoneHoursText(AppRule(packageName = "a", schedule = listOf(evening))))
        assertEquals("closed 4:00 PM – 6:00 PM", phoneHoursText(AppRule(packageName = "a", lockedHours = listOf(evening))))
        assertEquals(
            "closed 4:00 PM – 6:00 PM; open only 8:00 AM – 11:00 AM",
            phoneHoursText(AppRule(packageName = "a", lockedHours = listOf(evening), lockedAllowedHours = listOf(morning))),
        )
        assertTrue(AppRule(packageName = "a", lockedAllowedHours = listOf(morning)).hasPhoneHours)
        assertFalse(AppRule(packageName = "a", schedule = listOf(morning)).hasPhoneHours)
        // The child's ask names the phone's hours too, alone or with the parent's.
        assertEquals(
            "Added on the phone: closed 4:00 PM – 6:00 PM. Removing them lets the app work at any time; its daily limit stays.",
            hoursAskBody("", blocks = false, phone = "closed 4:00 PM – 6:00 PM"),
        )
        assertEquals(
            "Open only 8:00 AM – 11:00 AM. Added on the phone: closed 4:00 PM – 6:00 PM. " +
                "Removing them lets the app work at any time; its daily limit stays.",
            hoursAskBody("8:00 AM – 11:00 AM", blocks = false, phone = "closed 4:00 PM – 6:00 PM"),
        )
    }

    @Test
    fun `an empty list says why`() {
        assertNull(emptyAppsMessage(AppFilter.ALL, " "))
        assertEquals("No apps called “tik”", emptyAppsMessage(AppFilter.BLOCKED, " tik ")?.first)
        assertEquals("No apps with screenshots yet", emptyAppsMessage(AppFilter.SUPERVISED, "")?.first)
        assertEquals("No closed apps", emptyAppsMessage(AppFilter.BLOCKED, "")?.first)
        assertEquals("No apps have limits yet", emptyAppsMessage(AppFilter.RESTRICTED, "")?.first)
    }

    @Test
    fun `a row says what its rule is doing and today's use`() {
        val clock = { _: Long -> "3:00 PM" }
        assertEquals("10m today", appRowLine(row(), 0L, clock = clock))
        assertEquals("Closed", appRowLine(row(rule(blocked = true)), 0L, clock = clock))
        assertEquals("Allowed until 3:00 PM", appRowLine(row(rule(blocked = true)), 5L, clock = clock))
        assertEquals("New, closed until you look", appRowLine(row(newApp = true, newAppsBlocked = true), 0L, clock = clock))
        assertEquals("New, with screenshots until you look, 10m today", appRowLine(row(newApp = true), 0L, clock = clock))
        assertEquals("10m today, 20m left", appRowLine(row(rule(limit = 30)), 0L, clock = clock))
        assertEquals("10m today, time is up", appRowLine(row(rule(limit = 10)), 0L, clock = clock))
        assertEquals("10m today, set hours", appRowLine(row(rule(hours = true)), 0L, clock = clock))
        // Let through by an answered ask: no "time is up" beside "Allowed until".
        assertEquals("Allowed until 3:00 PM, 10m today", appRowLine(row(rule(limit = 10)), 5L, clock = clock))
        // An allowance on an app with no limits changes nothing.
        assertEquals("10m today", appRowLine(row(), 5L, clock = clock))
        // Today's use has not arrived: no made-up "Not used today".
        assertEquals("", appRowLine(row().copy(usageKnown = false), 0L, clock = clock))
        assertEquals("Not used today", appRowLine(row().copy(minutes = 0), 0L, clock = clock))
    }

    @Test
    fun `the day's bar has a slice for each app used and folds a long tail into one`() {
        assertEquals(emptyList<Int>(), usageSlices(listOf(0, 0)))
        assertEquals(listOf(30, 10, 5), usageSlices(listOf(5, 0, 30, 10)))
        assertEquals(listOf(9, 8, 7, 6, 5, 4, 6), usageSlices(listOf(1, 2, 3, 4, 5, 6, 7, 8, 9)))
    }

    @Test
    fun `a change saves the whole rule`() {
        val draft = RuleDraft(
            access = Access.WATCHED, watchEvery = 30, limit = 60, windows = listOf(1260 to 420, 600 to 600), scheduleBlocks = true,
            noFloating = true, checkPictures = true, pictureLevel = PictureCheck.SUGGESTIVE, pictureHold = 5, closeWhenHidden = true,
        )
        assertEquals(
            AppRule(
                packageName = "com.yt", appLabel = "YouTube", dailyLimitMinutes = 60,
                schedule = listOf(TimeWindow(1260, 420, setOf(1, 2, 3, 4, 5, 6, 7))), scheduleBlocks = true, watchEverySeconds = 30,
                noFloating = true, checkPictures = true, pictureLevel = PictureCheck.SUGGESTIVE, pictureHoldMinutes = 5,
                closeWhenHidden = true,
            ),
            draft.toRule("com.yt", "YouTube"),
        )
        // Blocked keeps the limit and times for later; the rate only counts while Supervised.
        val blocked = draft.copy(access = Access.BLOCKED).toRule("com.yt", "YouTube")
        assertTrue(blocked.blocked)
        assertEquals(0, blocked.watchEverySeconds)
        assertEquals(60, blocked.dailyLimitMinutes)
        assertEquals(1, blocked.schedule.size)
        // The picture settings only count with "Check pictures".
        val unchecked = draft.copy(checkPictures = false).toRule("com.yt", "YouTube")
        assertEquals(PictureCheck.EXPLICIT to PictureCheck.DEFAULT_HOLD, unchecked.pictureLevel to unchecked.pictureHoldMinutes)
    }

    @Test
    fun `a saved rule opens as the same draft`() {
        val draft = RuleDraft(
            access = Access.WATCHED, watchEvery = 30, limit = 60, windows = listOf(1260 to 420), scheduleBlocks = true,
            noFloating = true, checkPictures = true, pictureLevel = PictureCheck.SUGGESTIVE, pictureHold = 5, closeWhenHidden = true,
        )
        assertEquals(draft, RuleDraft.of(draft.toRule("com.yt", "YouTube"), newApp = false, newAppBlocked = false))
    }

    @Test
    fun `every part of a rule has its longer explanation`() {
        RuleHelp.entries.forEach { help ->
            assertTrue(help.name, ruleHelpText(help).all { it.isNotBlank() } && ruleHelpText(help).isNotEmpty())
            assertTrue(help.name, ruleHelpLine(help, "YouTube").length < 60)
        }
        assertTrue(ruleHelpText(RuleHelp.ACCESS, 30).any { it.contains("about twice a minute") })
        assertTrue(ruleHelpText(RuleHelp.PRIVATE).any { it.contains("Use it for browsers only") })
        assertTrue(ruleHelpText(RuleHelp.PICTURES).any { it.contains("no picture leaves the phone") })
        assertTrue(ruleHelpText(RuleHelp.TIMES).any { it.contains("cross midnight") })
    }

    @Test
    fun `supervised reads as Protection does at the default rate`() {
        assertTrue(supervisedDescription().contains("a screenshot about once a minute while it's open"))
        assertEquals("about every 5 minutes", watchRate(300))
        assertEquals("about twice a minute", watchRate(30))
        assertEquals("about 4 times a minute", watchRate(15))
    }

    @Test
    fun `an app closed with screenshots opens with them again`() {
        val watched = RuleDraft.of(rule(watch = 30), newApp = false, newAppBlocked = false)
        val closed = watched.opened(false)
        assertEquals(Access.BLOCKED, closed.access)
        // The closed rule keeps the rate, so the page reads it back after the app was left and opened again.
        val saved = closed.toRule("com.yt", "YouTube")
        assertTrue(saved.blocked)
        assertFalse(saved.watched)
        assertEquals(30, saved.watchEverySeconds)
        val reopened = RuleDraft.of(saved, newApp = false, newAppBlocked = false).opened(true)
        assertEquals(Access.WATCHED, reopened.access)
        assertEquals(30, reopened.toRule("com.yt", "YouTube").watchEverySeconds)
    }

    @Test
    fun `an app closed without screenshots opens without them`() {
        val closed = RuleDraft.of(rule(limit = 30), newApp = false, newAppBlocked = false).opened(false)
        assertEquals(0, closed.toRule("com.yt", "YouTube").watchEverySeconds)
        val reopened = RuleDraft.of(closed.toRule("com.yt", "YouTube"), newApp = false, newAppBlocked = false).opened(true)
        assertEquals(Access.ALLOWED, reopened.access)
        assertEquals(30, reopened.limit)
    }
}
