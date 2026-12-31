package com.shahaabapps.watchdog.feature.overview

import com.shahaabapps.core.model.AlertSettings
import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.core.model.FocusWindow
import com.shahaabapps.core.model.InstallGuard
import com.shahaabapps.core.model.InstalledApp
import com.shahaabapps.core.model.ProtectionSettings
import com.shahaabapps.watchdog.feature.focus.ChildZones
import com.shahaabapps.watchdog.feature.focus.FocusKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Rules for every child at once: what counts as the same for all, and what one change becomes for each child. */
class RulesAllTest {

    private val ninePm = 21 * 60
    private val eightPm = 20 * 60
    private val sevenAm = 7 * 60

    private fun night(start: Int = ninePm, on: Boolean = true, apps: Set<String> = emptySet()) =
        FocusWindow(enabled = on, startMinute = start, endMinute = sevenAm, allowedPackages = apps)

    @Test
    fun aValueIsSharedOnlyWhenEveryChildHasIt() {
        assertTrue(sameForAll(listOf(1, 1, 1)))
        assertFalse(sameForAll(listOf(1, 2)))
        assertFalse("no child, nothing to call the same", sameForAll(emptyList<Int>()))
        assertEquals("a", sharedOrNull(listOf("a", "a")))
        assertNull(sharedOrNull(listOf("a", "b")))
        assertNull(sharedOrNull(emptyList<String>()))
    }

    @Test
    fun aSwitchForAllIsOnOnlyWhenOnForEach() {
        assertTrue(allOn(listOf(true, true)))
        assertFalse(allOn(listOf(true, false)))
        assertFalse(allOn(listOf(false, false)))
        assertFalse("never on before anything is read", allOn(emptyList()))
    }

    @Test
    fun sameHoursAndDaysAreTheSameWhateverAppsStayOpen() {
        val summary = windowSummary(listOf("Leo" to night(apps = setOf("a")), "Emma" to night(apps = setOf("b"))), bedtime = true)
        assertEquals(WindowSummary.Same(night(apps = setOf("a"))), summary)
    }

    @Test
    fun twoWindowsThatAreOffAreTheSameWhateverTheirHours() {
        val summary = windowSummary(listOf("Leo" to night(on = false), "Emma" to night(eightPm, on = false)), bedtime = true)
        assertTrue(summary is WindowSummary.Same)
        assertEquals(false, windowSwitch(summary, listOf(night(on = false), night(eightPm, on = false))))
    }

    @Test
    fun twoBedtimesAtDifferentTimesAreSaidByName() {
        val summary = windowSummary(listOf("Leo" to night(ninePm), "Emma" to night(eightPm)), bedtime = true)
        assertEquals(WindowSummary.Starts(listOf("Leo" to ninePm, "Emma" to eightPm)), summary)
        // Both are on, so the switch stands on.
        assertEquals(true, windowSwitch(summary, listOf(night(ninePm), night(eightPm))))
    }

    @Test
    fun bedtimesThatDifferOnlyInDaysOrEndAreNotSaidAsTwoEqualTimes() {
        val weekdays = night().copy(days = setOf(1, 2, 3, 4, 5))
        assertEquals(WindowSummary.Mixed, windowSummary(listOf("Leo" to night(), "Emma" to weekdays), bedtime = true))
    }

    @Test
    fun oneOnAndOneOffIsNotTheSameAndTheSwitchIsOff() {
        val windows = listOf(night(), night(on = false))
        val summary = windowSummary(listOf("Leo" to windows[0], "Emma" to windows[1]), bedtime = true)
        assertEquals(WindowSummary.Mixed, summary)
        assertEquals(false, windowSwitch(summary, windows))
    }

    @Test
    fun schoolAndThreeChildrenAreNeverSaidByName() {
        val school = windowSummary(listOf("Leo" to night(ninePm), "Emma" to night(eightPm)), bedtime = false)
        assertEquals(WindowSummary.Mixed, school)
        val three = windowSummary(listOf("Leo" to night(ninePm), "Emma" to night(eightPm), "Sam" to night(ninePm)), bedtime = true)
        assertEquals(WindowSummary.Mixed, three)
    }

    @Test
    fun timesThatCannotBeOpenedAreNeverShownOrSwitched() {
        val summary = windowSummary(listOf("Leo" to night(), "Emma" to null), bedtime = true)
        assertEquals(WindowSummary.Unread(listOf("Emma")), summary)
        assertNull("no switch is drawn", windowSwitch(summary, listOf(night(), null)))
        assertNull("and no day strip", stripOfAll(summary, WindowSummary.Same(night())))
    }

    @Test
    fun theDayIsDrawnOnlyWhenBothWindowsAreTheSameForAll() {
        val bedtime = WindowSummary.Same(night())
        val school = WindowSummary.Same(FocusWindow(enabled = true, startMinute = 8 * 60, endMinute = 15 * 60))
        assertEquals(FocusSettings(bedtime = bedtime.window, school = school.window), stripOfAll(bedtime, school))
        assertNull(stripOfAll(WindowSummary.Mixed, school))
        assertNull(stripOfAll(bedtime, WindowSummary.Starts(listOf("Leo" to 1, "Emma" to 2))))
    }

    @Test
    fun theEditedWindowIsSavedWithEachChildsOwnAppsAndOnlyTheTaps() {
        val shown = night(apps = setOf("phone", "maps"))
        // On the page: bedtime moved to 8 PM, "maps" closed, "music" opened.
        val edited = night(eightPm, apps = setOf("phone", "music"))
        val emma = night(on = false, apps = setOf("maps", "school"))
        val saved = windowFor(emma, shown, edited)
        assertEquals(eightPm, saved.startMinute)
        assertTrue("switched on as the page has it", saved.enabled)
        assertEquals("her own app stays, the taps are applied", setOf("school", "music"), saved.allowedPackages)
    }

    @Test
    fun anAppNotTappedStaysAsEachChildHasIt() {
        val shown = night(apps = setOf("phone"))
        val emma = night(apps = setOf("school"))
        assertEquals(setOf("school"), windowFor(emma, shown, shown.copy(startMinute = eightPm)).allowedPackages)
    }

    @Test
    fun onlyTheNamedWindowOfAChildIsReplaced() {
        val own = FocusSettings(closedUntilMillis = 99L)
        val shown = night()
        val edited = night(eightPm)
        val bedtime = focusFor(own, FocusKind.Bedtime, shown, edited)
        assertEquals(eightPm, bedtime.bedtime.startMinute)
        assertEquals(own.school, bedtime.school)
        assertEquals(99L, bedtime.closedUntilMillis)
        val school = focusFor(own, FocusKind.School, shown, edited)
        assertEquals(own.bedtime, school.bedtime)
        assertEquals(eightPm, school.school.startMinute)
    }

    @Test
    fun anAlertIsShownOnOnlyWhenOnForEachChild() {
        val leo = AlertSettings(travel = false)
        val emma = AlertSettings(fakeGps = false)
        val shown = alertsOfAll(listOf(leo, emma))
        assertFalse(shown.travel)
        assertFalse(shown.fakeGps)
        assertTrue(shown.clockChanged)
    }

    @Test
    fun onlyTheAlertThatWasTurnedChangesForEachChild() {
        val leo = AlertSettings(travel = false)
        val emma = AlertSettings(fakeGps = false)
        val shown = alertsOfAll(listOf(leo, emma))
        val edited = shown.copy(blockedApps = false)
        assertEquals(leo.copy(blockedApps = false), alertsFor(leo, shown, edited))
        assertEquals(emma.copy(blockedApps = false), alertsFor(emma, shown, edited))
        // Turning on one that was off for only one child turns it on for both, and nothing else.
        val on = shown.copy(travel = true)
        assertEquals(AlertSettings(), alertsFor(leo, shown, on))
        assertEquals(emma, alertsFor(emma, shown, on))
    }

    @Test
    fun theDownloadedFilesPolicyForAllKeepsOnlyWhatEachChildHas() {
        val leo = InstallGuard(enabled = true, allowlist = true, packages = listOf("a", "b", "c"))
        val emma = InstallGuard(enabled = true, allowlist = false, packages = listOf("c", "a"))
        assertEquals(InstallGuard(enabled = true, allowlist = false, packages = listOf("a", "c")), guardOfAll(listOf(leo, emma)))
        assertEquals(InstallGuard(), guardOfAll(emptyList()))
    }

    @Test
    fun pickingAnAppChangesOnlyThatAppInAChildsOwnList() {
        val emma = InstallGuard(enabled = true, packages = listOf("c", "a"))
        assertEquals(listOf("c", "a", "b"), guardToggled(emma, "b", on = true).packages)
        assertEquals(listOf("c", "a"), guardToggled(emma, "a", on = true).packages)
        assertEquals(listOf("c"), guardToggled(emma, "a", on = false).packages)
        assertEquals(listOf("c", "a"), guardToggled(emma, "zzz", on = false).packages)
    }

    @Test
    fun appsOfAllPhonesAreListedOnceByName() {
        val leo = listOf(InstalledApp("maps", "Maps"), InstalledApp("calc", "calculator"))
        val emma = listOf(InstalledApp("maps", "Maps"), InstalledApp("art", "Art"))
        assertEquals(listOf("art", "calc", "maps"), unionApps(listOf(leo, emma)).map { it.packageName })
    }

    @Test
    fun aZoneIsShownOnlyWhenEveryChildHasIt() {
        val zones = zonesOfAll(listOf(ChildZones("Asia/Dubai", "Asia/Dubai"), ChildZones("Asia/Dubai", "Europe/Paris")))
        assertEquals("Asia/Dubai", zones.home)
        assertEquals("", zones.phone)
    }

    @Test
    fun aPinIsTypedFirstWhenAnyChildHasNone() {
        val has = ProtectionSettings(pinSet = true)
        assertTrue(pinNeededFirst(listOf(has, ProtectionSettings())))
        assertFalse(pinNeededFirst(listOf(has, has)))
    }

    @Test
    fun anOutcomeIsPartialWhenAChildWasNotSaved() {
        assertTrue(AllOutcome(saved = listOf("Leo"), failed = listOf("Emma")).partial)
        assertFalse(AllOutcome(saved = listOf("Leo", "Emma"), failed = emptyList()).partial)
    }

    @Test
    fun theRowsSayWhatIsSharedAndWhatIsNot() {
        assertEquals("9 PM to 7 AM", windowWords(WindowSummary.Same(night()), 2))
        assertEquals("Off", windowWords(WindowSummary.Same(night(on = false)), 2))
        assertEquals("Leo 9 PM, Emma 8 PM", windowWords(WindowSummary.Starts(listOf("Leo" to ninePm, "Emma" to eightPm)), 2))
        assertEquals("Not the same for both", windowWords(WindowSummary.Mixed, 2))
        assertEquals("Not the same for all", windowWords(WindowSummary.Mixed, 3))
    }

    @Test
    fun namesAreJoinedAsSpoken() {
        assertEquals("Leo", joinNames(listOf("Leo")))
        assertEquals("Leo and Emma", joinNames(listOf("Leo", "Emma")))
        assertEquals("Leo, Emma and Sam", joinNames(listOf("Leo", "Emma", "Sam")))
    }

    @Test
    fun aPartialSaveNamesWhoWasSavedAndWhoWasNot() {
        val words = outcomeWords(AllOutcome(saved = listOf("Leo"), failed = listOf("Emma")))
        assertTrue(words, words.startsWith("Saved for Leo. Not saved for Emma."))
        val none = outcomeWords(AllOutcome(saved = emptyList(), failed = listOf("Leo", "Emma")))
        assertTrue(none, none.startsWith("Not saved for Leo and Emma."))
        assertFalse(none, none.contains("Saved for"))
    }

    @Test
    fun theWhoRowKeepsNamesReadable() {
        // Both + two children side by side; from four tiles the names go under the faces; six tiles are two rows of three.
        assertEquals(3, whoTilesPerRow(3))
        assertFalse(whoNamesUnder(3))
        assertEquals(4, whoTilesPerRow(4))
        assertTrue(whoNamesUnder(4))
        assertEquals(5, whoTilesPerRow(5))
        assertEquals(3, whoTilesPerRow(6))
        assertFalse(whoNamesUnder(6))
        assertEquals(4, whoTilesPerRow(7))
        assertTrue(whoNamesUnder(7))
    }

    @Test
    fun `a switch that reached every child says so for both or for all children`() {
        assertEquals("Bedtime is off for both children", switchedForAll(FocusKind.Bedtime, on = false, children = 2))
        assertEquals("School is on for all children", switchedForAll(FocusKind.School, on = true, children = 3))
    }
}
