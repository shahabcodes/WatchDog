package com.shahaabapps.watchdog.feature.usage

import com.shahaabapps.core.model.AppRule
import com.shahaabapps.core.model.InstalledApp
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
    fun `the rules sheet opens on the app's current access`() {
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
    fun `editing a window moves only its chosen edge`() {
        val windows = listOf(480 to 660, 780 to 870)
        assertEquals(listOf(480 to 660, 800 to 870), withWindowEdge(windows, 1, isStart = true, minutes = 800))
        assertEquals(listOf(480 to 700, 780 to 870), withWindowEdge(windows, 0, isStart = false, minutes = 700))
    }

    @Test
    fun `list labels count apps and screenshots`() {
        assertEquals("", appCountLabel(loading = true, count = 3))
        assertEquals("1 app", appCountLabel(loading = false, count = 1))
        assertEquals("3 apps", appCountLabel(loading = false, count = 3))
        assertEquals("1 app · 1 screenshot today", watchedSubtitle(1, 1))
        assertEquals("2 apps · 0 screenshots today", watchedSubtitle(2, 0))
        assertEquals(
            "Blocked 8:00 AM – 11:00 AM. Removing them lets the app work at any time; its daily limit stays.",
            hoursAskBody("8:00 AM – 11:00 AM", blocks = true),
        )
    }

    @Test
    fun `an empty list says why`() {
        assertNull(emptyAppsMessage(AppFilter.ALL, " "))
        assertEquals("No apps called “tik”", emptyAppsMessage(AppFilter.BLOCKED, " tik ")?.first)
        assertEquals("No supervised apps yet", emptyAppsMessage(AppFilter.SUPERVISED, "")?.first)
        assertEquals("No blocked apps", emptyAppsMessage(AppFilter.BLOCKED, "")?.first)
        assertEquals("No apps have limits yet", emptyAppsMessage(AppFilter.RESTRICTED, "")?.first)
    }

    @Test
    fun `each app shows the status that matters most`() {
        val clock = { _: Long -> "3:00 PM" }
        assertNull(appStatus(row(), 0L, clock))
        assertEquals("Blocked" to StatusTone.BLOCKED, appStatus(row(rule(blocked = true)), 0L, clock))
        assertEquals("Allowed until 3:00 PM" to StatusTone.ALLOWED, appStatus(row(rule(blocked = true)), 5L, clock))
        assertEquals("New · Blocked" to StatusTone.BLOCKED, appStatus(row(newApp = true, newAppsBlocked = true), 0L, clock))
        assertEquals("New · Supervised" to StatusTone.SUPERVISED, appStatus(row(newApp = true), 0L, clock))
        assertEquals("Supervised" to StatusTone.SUPERVISED, appStatus(row(rule(watch = 60)), 0L, clock))
        assertEquals("Has limits" to StatusTone.RESTRICTED, appStatus(row(rule(limit = 30)), 0L, clock))
        assertEquals("Allowed until 3:00 PM" to StatusTone.ALLOWED, appStatus(row(rule(hours = true)), 5L, clock))
        // An allowance on an app with no limits changes nothing.
        assertNull(appStatus(row(), 5L, clock))
    }

    @Test
    fun `supervised reads as Protection does at the default rate`() {
        assertTrue(supervisedDescription().contains("a screenshot about once a minute while it's open"))
        assertEquals("about every 5 minutes", watchRate(300))
        assertEquals("about twice a minute", watchRate(30))
        assertEquals("about 4 times a minute", watchRate(15))
    }
}
