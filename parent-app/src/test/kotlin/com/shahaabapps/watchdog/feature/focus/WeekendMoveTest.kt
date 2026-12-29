package com.shahaabapps.watchdog.feature.focus

import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.core.model.FocusWindow
import com.shahaabapps.core.model.IsoDays
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeekendMoveTest {
    private val satSun = setOf(IsoDays.SATURDAY, IsoDays.SUNDAY)
    private val friSat = setOf(IsoDays.FRIDAY, IsoDays.SATURDAY)
    private val monToFri = setOf(1, 2, 3, 4, 5)
    private val sunToThu = setOf(7, 1, 2, 3, 4)

    private fun times(school: FocusWindow, bedtime: FocusWindow = FocusSettings().bedtime) =
        FocusSettings(bedtime = bedtime, school = school, closedUntilMillis = 99L, closedSinceMillis = 9L)

    private fun school(days: Set<Int>, enabled: Boolean = true) =
        FocusWindow(enabled = enabled, startMinute = 7 * 60 + 30, endMinute = 14 * 60, days = days, allowedPackages = setOf("a.b"))

    @Test
    fun `school days are the five that are not the weekend`() {
        assertEquals(monToFri, schoolDaysOf(satSun))
        assertEquals(sunToThu, schoolDaysOf(friSat))
    }

    @Test
    fun `a school time on the old school days moves to the new ones and nothing else changes`() {
        val bedtime = FocusWindow(enabled = true, startMinute = 20 * 60, endMinute = 6 * 60, days = monToFri)
        val leo = SavedTimes("leo-phone", "Leo", times(school(monToFri), bedtime))
        val moves = schoolMoves(listOf(leo), satSun, friSat)
        assertEquals(1, moves.size)
        assertEquals("leo-phone", moves[0].childId)
        assertEquals("Leo", moves[0].name)
        assertEquals(leo.settings.copy(school = school(sunToThu)), moves[0].settings)
        // Bedtime had the same days and still does not move.
        assertEquals(bedtime, moves[0].settings.bedtime)
    }

    @Test
    fun `it works the other way round too`() {
        val mia = SavedTimes("mia-phone", "Mia", times(school(sunToThu)))
        assertEquals(monToFri, schoolMoves(listOf(mia), friSat, satSun).single().settings.school.days)
    }

    @Test
    fun `days chosen by hand are left alone`() {
        val saved = listOf(
            SavedTimes("a", "Four days", times(school(setOf(1, 2, 3, 4)))),
            SavedTimes("b", "Six days", times(school(setOf(1, 2, 3, 4, 5, 6)))),
            SavedTimes("c", "Already new", times(school(sunToThu))),
            SavedTimes("d", "Every day", times(school(IsoDays.ALL))),
        )
        assertTrue(schoolMoves(saved, satSun, friSat).isEmpty())
    }

    @Test
    fun `a school time that is off moves too and stays off`() {
        val bedtime = FocusWindow(enabled = true, startMinute = 20 * 60, endMinute = 6 * 60)
        val off = SavedTimes("b", "Off", times(school(monToFri, enabled = false), bedtime))
        val move = schoolMoves(listOf(off), satSun, friSat).single()
        assertEquals(off.settings.copy(school = school(sunToThu, enabled = false)), move.settings)
        assertFalse(move.settings.school.enabled)
        assertEquals(bedtime, move.settings.bedtime)
    }

    @Test
    fun `an off school time with only a saved bedtime beside it moves`() {
        val bedtime = FocusSettings().bedtime.copy(enabled = true)
        val leo = SavedTimes("a", "Leo", FocusSettings(bedtime = bedtime))
        val move = schoolMoves(listOf(leo), satSun, friSat).single()
        assertEquals(FocusSettings().school.copy(days = sunToThu), move.settings.school)
        assertEquals(bedtime, move.settings.bedtime)
    }

    @Test
    fun `times that read as the plain defaults are never saved`() {
        // Nothing saved yet, and saved times this phone cannot open yet, both read like this.
        val never = SavedTimes("a", "Never set", FocusSettings())
        assertTrue(schoolMoves(listOf(never), satSun, friSat).isEmpty())
        // What the child's phone adds is not saved, so it proves nothing.
        val added = FocusSettings(quietTimes = listOf(school(monToFri)), schoolTimes = listOf(school(monToFri)))
        assertTrue(schoolMoves(listOf(SavedTimes("b", "Added", added)), satSun, friSat).isEmpty())
    }

    @Test
    fun `an off school time on days chosen by hand is left alone`() {
        val saved = listOf(
            SavedTimes("a", "Three days", times(school(setOf(1, 3, 5), enabled = false))),
            SavedTimes("b", "Already new", times(school(sunToThu, enabled = false))),
        )
        assertTrue(schoolMoves(saved, satSun, friSat).isEmpty())
    }

    @Test
    fun `anything saved shows the times were really read`() {
        assertFalse(reallyRead(FocusSettings()))
        assertTrue(reallyRead(FocusSettings(bedtime = FocusSettings().bedtime.copy(enabled = true))))
        assertTrue(reallyRead(FocusSettings(school = FocusSettings().school.copy(allowedPackages = setOf("a.b")))))
        assertTrue(reallyRead(FocusSettings(closedUntilMillis = 5L)))
        assertTrue(reallyRead(FocusSettings(closedSinceMillis = 5L)))
    }

    @Test
    fun `a school time never set starts on the weekend's school days when switched on`() {
        val never = FocusSettings().school
        assertEquals(never.copy(enabled = true, days = sunToThu), followWeekend(never, never.copy(enabled = true), sunToThu))
    }

    @Test
    fun `a school time the parent set keeps its days when switched on`() {
        val mine = school(setOf(1, 3, 5), enabled = false)
        assertEquals(mine.copy(enabled = true), followWeekend(mine, mine.copy(enabled = true), sunToThu))
        // Other hours on the default days were set by the parent too.
        val hours = FocusSettings().school.copy(startMinute = 9 * 60)
        assertEquals(hours.copy(enabled = true), followWeekend(hours, hours.copy(enabled = true), sunToThu))
    }

    @Test
    fun `other edits are not touched`() {
        val never = FocusSettings().school
        // Still off: nothing to start.
        assertEquals(never.copy(startMinute = 60), followWeekend(never, never.copy(startMinute = 60), sunToThu))
        // Already on: days picked now stay.
        val on = never.copy(enabled = true)
        assertEquals(on.copy(days = setOf(1, 2)), followWeekend(on, on.copy(days = setOf(1, 2)), sunToThu))
        assertEquals(on.copy(enabled = false), followWeekend(on, on.copy(enabled = false), sunToThu))
    }

    @Test
    fun `only the children whose school time matches move`() {
        val saved = listOf(
            SavedTimes("a", "Leo", times(school(monToFri))),
            SavedTimes("b", "Mia", times(school(setOf(1, 3, 5)))),
            SavedTimes("c", "Max", times(school(monToFri))),
        )
        assertEquals(listOf("Leo", "Max"), schoolMoves(saved, satSun, friSat).map { it.name })
    }

    @Test
    fun `the same weekend moves nothing`() {
        val leo = SavedTimes("a", "Leo", times(school(monToFri)))
        assertTrue(schoolMoves(listOf(leo), satSun, satSun).isEmpty())
    }

    @Test
    fun `a run of days is named by its first and last day`() {
        assertEquals(IsoDays.SUNDAY to 4, dayRun(sunToThu))
        assertEquals(IsoDays.MONDAY to IsoDays.FRIDAY, dayRun(monToFri))
        assertNull(dayRun(setOf(1, 3, 5)))
        assertNull(dayRun(IsoDays.ALL))
    }
}
