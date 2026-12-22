package com.shahaabapps.shield.enforcement

import com.shahaabapps.core.model.AppRule
import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.core.model.FocusWindow
import com.shahaabapps.core.model.TimeWindow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class RuleChangesTest {
    private fun told(before: List<AppRule>, after: List<AppRule>) =
        RuleChanges.describe(RuleChanges.marks(before), RuleChanges.marks(after)) { "Tube" }

    private val tube = AppRule(packageName = "tube")

    @Test
    fun `nothing is told when nothing changed`() {
        val rules = listOf(tube.copy(blocked = true))
        assertEquals(emptyList<String>(), told(rules, rules))
    }

    @Test
    fun `a rule that restricts nothing reads as no rule`() {
        assertEquals(emptyList<String>(), told(emptyList(), listOf(tube)))
        assertEquals(emptyList<String>(), told(listOf(tube.copy(updatedAtMillis = 5)), emptyList()))
    }

    @Test
    fun `blocking and unblocking are told`() {
        assertEquals(listOf("Your parent blocked Tube."), told(emptyList(), listOf(tube.copy(blocked = true))))
        assertEquals(listOf("Your parent unblocked Tube."), told(listOf(tube.copy(blocked = true)), emptyList()))
        assertEquals(
            listOf("Your parent unblocked Tube."),
            told(listOf(tube.copy(blocked = true, dailyLimitMinutes = 30)), listOf(tube.copy(dailyLimitMinutes = 30))),
        )
    }

    @Test
    fun `a daily limit is told with its length`() {
        assertEquals(
            listOf("Your parent set a limit of 1 hr 30 min a day on Tube."),
            told(emptyList(), listOf(tube.copy(dailyLimitMinutes = 90))),
        )
        assertEquals(
            listOf("Your parent set a limit of 45 min a day on Tube."),
            told(listOf(tube.copy(dailyLimitMinutes = 90)), listOf(tube.copy(dailyLimitMinutes = 45))),
        )
        val hours = listOf(TimeWindow(60, 120))
        assertEquals(
            listOf("Your parent removed the daily limit on Tube."),
            told(listOf(tube.copy(dailyLimitMinutes = 90, schedule = hours)), listOf(tube.copy(schedule = hours))),
        )
    }

    @Test
    fun `other changes and removals are told`() {
        val hours = listOf(TimeWindow(60, 120))
        assertEquals(listOf("Your parent set a rule on Tube."), told(emptyList(), listOf(tube.copy(schedule = hours))))
        assertEquals(
            listOf("Your parent changed the rule on Tube."),
            told(listOf(tube.copy(schedule = hours)), listOf(tube.copy(schedule = hours, noFloating = true))),
        )
        assertEquals(listOf("Your parent removed the rule on Tube."), told(listOf(tube.copy(schedule = hours)), emptyList()))
    }

    @Test
    fun `the phone's own hours are not the parent's change`() {
        val withPhoneHours = tube.copy(blocked = true, lockedHours = listOf(TimeWindow(0, 60)))
        assertEquals(emptyList<String>(), told(listOf(tube.copy(blocked = true)), listOf(withPhoneHours)))
    }

    @Test
    fun `focus times compare by the parent's windows only`() {
        val base = FocusSettings()
        val phoneSchool = base.copy(schoolTimes = listOf(FocusWindow(enabled = true)))
        val bedtimeFlipped = base.copy(bedtime = base.bedtime.copy(enabled = !base.bedtime.enabled))
        assertEquals(RuleChanges.focusMark(base), RuleChanges.focusMark(phoneSchool))
        assertNotEquals(RuleChanges.focusMark(base), RuleChanges.focusMark(bedtimeFlipped))
    }
}
