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

    @Test
    fun whatTheChildGetsIsCountedFromTheRulesThatAreCopied() {
        val theirs = listOf(
            AppRule(packageName = "a", dailyLimitMinutes = 30),
            AppRule(packageName = "b", dailyLimitMinutes = 60),
            AppRule(packageName = "c", blocked = true),
            // Closed, with its hours kept for later: a closed app, not a time limit.
            AppRule(packageName = "d", blocked = true, dailyLimitMinutes = 45),
            // Only watched: copied, and in neither count.
            AppRule(packageName = "e", watchEverySeconds = 60),
        )
        val focus = FocusSettings(bedtime = FocusWindow(enabled = true, startMinute = 21 * 60, endMinute = 7 * 60))
        val lines = copyGets(rulesToCopy(theirs, emptyList(), 0L), focusToCopy(focus))
        assertEquals(listOf(GetsLine.Bedtime(21 * 60, 7 * 60), GetsLine.Limits(2), GetsLine.Closed(2)), lines)
        assertEquals(listOf("Bedtime 9 PM to 7 AM", "2 apps with a time limit", "2 closed apps"), lines.map(::getsWords))
    }

    @Test
    fun aRuleTheChildHasIsNotCountedAsItIsNotCopied() {
        val theirs = listOf(AppRule(packageName = "a", dailyLimitMinutes = 30), AppRule(packageName = "b", blocked = true))
        val mine = listOf(AppRule(packageName = "b", dailyLimitMinutes = 90))
        val lines = copyGets(rulesToCopy(theirs, mine, 0L), focusToCopy(FocusSettings()))
        assertEquals(listOf(GetsLine.NoBedtime, GetsLine.Limits(1), GetsLine.Closed(0)), lines)
        assertEquals(listOf("No bedtime", "1 app with a time limit", "0 closed apps"), lines.map(::getsWords))
    }

    @Test
    fun schoolIsListedOnlyWhenItComesOnAndNewAppsNever() {
        val school = FocusWindow(enabled = true, startMinute = 8 * 60, endMinute = 15 * 60)
        val lines = copyGets(emptyList(), FocusSettings(school = school))
        assertEquals(listOf(GetsLine.NoBedtime, GetsLine.School(8 * 60, 15 * 60), GetsLine.Limits(0), GetsLine.Closed(0)), lines)
        assertEquals("School 8 AM to 3 PM", getsWords(lines[1]))
        assertEquals("1 closed app", getsWords(GetsLine.Closed(1)))
        // The copy does not write the rules for new apps, so no line says it does.
        assertEquals(3, copyGets(emptyList(), FocusSettings()).size)
    }

    @Test
    fun `a known age picks its own group`() {
        assertEquals(AgeGroup.UNDER_8, ageGroupFor(0))
        assertEquals(AgeGroup.UNDER_8, ageGroupFor(7))
        assertEquals(AgeGroup.EIGHT_TO_TEN, ageGroupFor(8))
        assertEquals(AgeGroup.EIGHT_TO_TEN, ageGroupFor(10))
        assertEquals(AgeGroup.ELEVEN_TO_THIRTEEN, ageGroupFor(11))
        assertEquals(AgeGroup.ELEVEN_TO_THIRTEEN, ageGroupFor(13))
        assertEquals(AgeGroup.FOURTEEN_UP, ageGroupFor(14))
        assertEquals(AgeGroup.FOURTEEN_UP, ageGroupFor(17))
    }
}
