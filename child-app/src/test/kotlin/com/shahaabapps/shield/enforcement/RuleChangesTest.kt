package com.shahaabapps.shield.enforcement

import com.shahaabapps.core.model.AppRule
import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.core.model.FocusWindow
import com.shahaabapps.core.model.TimeWindow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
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

    @Test
    fun `close apps is told when a parent closes them or moves the end`() {
        val now = 1_000L
        assertEquals(RuleChanges.Closing.CLOSED, RuleChanges.closing(beforeUntil = 0, afterUntil = 5_000, nowMillis = now))
        assertEquals(RuleChanges.Closing.CLOSED, RuleChanges.closing(beforeUntil = 5_000, afterUntil = 9_000, nowMillis = now))
        assertEquals(RuleChanges.Closing.CLOSED, RuleChanges.closing(beforeUntil = 500, afterUntil = 9_000, nowMillis = now))
    }

    @Test
    fun `opening again is told only when a parent ended it early`() {
        val now = 1_000L
        assertEquals(RuleChanges.Closing.OPENED, RuleChanges.closing(beforeUntil = 5_000, afterUntil = 0, nowMillis = now))
        assertEquals(RuleChanges.Closing.OPENED, RuleChanges.closing(beforeUntil = 5_000, afterUntil = 900, nowMillis = now))
        // It ran out by itself, and the same read again: nothing new.
        assertNull(RuleChanges.closing(beforeUntil = 500, afterUntil = 0, nowMillis = now))
        assertNull(RuleChanges.closing(beforeUntil = 5_000, afterUntil = 5_000, nowMillis = now))
        assertNull(RuleChanges.closing(beforeUntil = 0, afterUntil = 0, nowMillis = now))
        // A closing that is already over when it is first read.
        assertNull(RuleChanges.closing(beforeUntil = 0, afterUntil = 900, nowMillis = now))
    }

    @Test
    fun `close apps is told in the child's words`() {
        assertEquals("Apps are closed for now", RuleChanges.closingTitle(RuleChanges.Closing.CLOSED))
        assertEquals(
            "They open again at 6:00 PM. Calls still work.",
            RuleChanges.closingLine(RuleChanges.Closing.CLOSED, "6:00 PM"),
        )
        assertEquals("Screen time is back", RuleChanges.closingTitle(RuleChanges.Closing.OPENED))
        assertEquals(
            "Your parent opened the apps again. Your other rules still count.",
            RuleChanges.closingLine(RuleChanges.Closing.OPENED, ""),
        )
    }
}
