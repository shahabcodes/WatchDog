package com.shahaabapps.watchdog.feature.quicksetup

import com.shahaabapps.core.model.AppRule
import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.core.model.FocusWindow
import com.shahaabapps.core.model.InstalledApp
import com.shahaabapps.core.model.TimeWindow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Quick setup only fills in rules, and never loosens one that is set. */
class QuickSetupTest {
    private val youtube = InstalledApp("com.google.android.youtube", "YouTube")
    private val roblox = InstalledApp("com.roblox.client", "Roblox")
    private val maps = InstalledApp("com.google.android.apps.maps", "Maps")
    private val installed = listOf(youtube, maps, roblox)

    @Test
    fun answersFollowTheAge() {
        assertEquals(19 * 60 + 30, answersFor(AgeGroup.UNDER_8).bedtimeStart)
        assertEquals(30, answersFor(AgeGroup.UNDER_8).limitMinutes)
        assertEquals(22 * 60, answersFor(AgeGroup.FOURTEEN_UP).bedtimeStart)
        AgeGroup.entries.forEach { age ->
            assertTrue(age.bedtimeStart in bedtimeChoices(age))
            assertTrue(age.limitMinutes in LIMIT_CHOICES)
            assertTrue(answersFor(age).askBeforeNewApps)
        }
    }

    @Test
    fun aTimeADayGoesOnlyToVideoAndGameApps() {
        val plan = quickPlan(answersFor(AgeGroup.EIGHT_TO_TEN), installed, emptyList(), FocusSettings(), nowMillis = 5L)
        assertEquals(listOf("Roblox", "YouTube"), plan.rules.map { it.appLabel })
        assertTrue(plan.rules.all { it.dailyLimitMinutes == 60 && !it.blocked && it.updatedAtMillis == 5L })
        assertTrue(plan.focus!!.bedtime.enabled)
        assertEquals(20 * 60, plan.focus!!.bedtime.startMinute)
        assertTrue(plan.focus!!.school.enabled)
        assertTrue(plan.askBeforeNewApps)
    }

    @Test
    fun anAppWithARuleKeepsIt() {
        val closed = AppRule(packageName = youtube.packageName, appLabel = "YouTube", blocked = true)
        val plan = quickPlan(answersFor(AgeGroup.EIGHT_TO_TEN), installed, listOf(closed), FocusSettings(), 0L)
        assertEquals(listOf("com.roblox.client"), plan.rules.map { it.packageName })
    }

    @Test
    fun noAnswersWriteNothingAndTurnNothingOff() {
        val on = FocusSettings(
            bedtime = FocusWindow(enabled = true, startMinute = 20 * 60, endMinute = 7 * 60),
            school = FocusWindow(enabled = true, startMinute = 8 * 60, endMinute = 15 * 60),
        )
        val none = QuickAnswers(bedtimeStart = null, limitMinutes = null, askBeforeNewApps = false, school = false)
        val plan = quickPlan(none, installed, emptyList(), on, 0L)
        assertTrue(plan.isEmpty)
        // "No bedtime" and "No" leave what is on as it is.
        assertNull(plan.focus)
    }

    @Test
    fun itIsOfferedOnlyWhileNothingIsSet() {
        assertTrue(isFresh(emptyList(), FocusSettings()))
        assertFalse(isFresh(listOf(AppRule(packageName = "a")), FocusSettings()))
        assertFalse(isFresh(emptyList(), FocusSettings(bedtime = FocusWindow(enabled = true))))
        assertFalse(isFresh(emptyList(), FocusSettings(school = FocusWindow(enabled = true))))
    }

    @Test
    fun sameAsABrotherAddsWhatIsMissingAndKeepsTheRest() {
        val theirs = listOf(
            AppRule(packageName = "a", dailyLimitMinutes = 30, lockedHours = listOf(TimeWindow())),
            AppRule(packageName = "b", blocked = true),
        )
        val mine = listOf(AppRule(packageName = "b", dailyLimitMinutes = 90))
        val copied = rulesToCopy(theirs, mine, nowMillis = 9L)
        assertEquals(listOf("a"), copied.map { it.packageName })
        assertTrue(copied[0].lockedHours.isEmpty())
        assertEquals(9L, copied[0].updatedAtMillis)
        val focus = focusToCopy(FocusSettings(closedUntilMillis = 99L, closedSinceMillis = 9L))
        assertEquals(0L, focus.closedUntilMillis)
        assertEquals(0L, focus.closedSinceMillis)
    }

    @Test
    fun theLineSaysWhichAppsGetTheTime() {
        assertTrue(limitLine(emptyList()).startsWith("No video or game app"))
        assertEquals("For Roblox and YouTube.", limitLine(playApps(installed)))
        assertEquals("For A, B and 1 more.", limitLine(listOf(InstalledApp("x", "A"), InstalledApp("y", "B"), InstalledApp("z", "C"))))
    }
}
