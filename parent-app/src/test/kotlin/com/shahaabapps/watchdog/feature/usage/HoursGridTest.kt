package com.shahaabapps.watchdog.feature.usage

import com.shahaabapps.core.model.AppRule
import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.core.model.FocusWindow
import com.shahaabapps.core.model.IsoDays
import com.shahaabapps.core.model.TimeWindow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.BitSet

/** An app's open hours: read from what is stored, changed as a week of minutes, and written back meaning the same. */
class HoursGridTest {
    private val weekdays = IsoDays.WEEKDAYS
    private fun hm(hour: Int, minute: Int = 0) = hour * 60 + minute

    /** What the child's phone decides for a minute of a calendar day, as open hours. */
    private fun openOnPhone(spans: List<HourSpan>, day: Int, minute: Int): Boolean =
        spans.isEmpty() || spans.any { TimeWindow(it.from, it.to, it.days).contains(day, minute) }

    /** Packing a week and reading it again gives the same week, and the phone agrees minute for minute. */
    private fun assertKept(spans: List<HourSpan>, blocks: Boolean) {
        val week = weekOf(spans, blocks)
        val packed = packWeek(week) ?: error("nothing open")
        assertEquals(week, weekOf(packed, false))
        for (day in IsoDays.RANGE) {
            for (minute in 0 until 1440 step 7) {
                val stored = spans.any { TimeWindow(it.from, it.to, it.days).contains(day, minute) } != blocks
                assertEquals("day $day minute $minute", stored, openOnPhone(packed, day, minute))
            }
        }
    }

    @Test
    fun `no set hours is open all day and packs to nothing`() {
        val week = weekOf(emptyList(), blocks = false)
        assertTrue(week.all { it.cardinality() == 1440 })
        assertEquals(emptyList<HourSpan>(), packWeek(week))
    }

    @Test
    fun `open hours come back as they were stored`() {
        val evening = HourSpan(hm(16), hm(20))
        assertEquals(listOf(evening), packWeek(weekOf(listOf(evening), false)))
        // Past midnight on school nights: the early morning belongs to the evening before, as the phone counts it.
        val late = HourSpan(hm(21), hm(1), weekdays)
        assertEquals(listOf(late), packWeek(weekOf(listOf(late), false)))
        // Round 6 AM, where the control's day turns: still one time.
        val dawn = HourSpan(hm(4), hm(8))
        assertEquals(listOf(dawn), packWeek(weekOf(listOf(dawn), false)))
    }

    @Test
    fun `closed hours become the open hours they leave`() {
        val night = HourSpan(hm(21), hm(7))
        assertEquals(listOf(HourSpan(hm(7), hm(21))), packWeek(weekOf(listOf(night), blocks = true)))
        assertEquals(listOf(HourSpan(hm(7), hm(21))), shownSpans(listOf(night), blocks = true))
        // Closed round the clock is not hours at all.
        assertNull(packWeek(weekOf(listOf(HourSpan(0, 1440)), blocks = true)))
    }

    @Test
    fun `what is packed means the same on the phone`() {
        assertKept(listOf(HourSpan(hm(16), hm(20), weekdays), HourSpan(hm(9), hm(22), setOf(6, 7))), blocks = false)
        assertKept(listOf(HourSpan(hm(22, 15), hm(2, 45), setOf(5, 6))), blocks = false)
        assertKept(listOf(HourSpan(hm(0, 30), hm(5), setOf(1, 3))), blocks = false)
        assertKept(listOf(HourSpan(hm(8), hm(15), weekdays), HourSpan(hm(21), hm(7))), blocks = true)
        assertKept(listOf(HourSpan(hm(3), hm(9), setOf(2))), blocks = true)
        // One whole day open and the rest of the week not.
        assertKept(listOf(HourSpan(0, 1440, setOf(6)), HourSpan(hm(17), hm(19), weekdays)), blocks = false)
    }

    @Test
    fun `days with the same hours are one group, read from Sunday`() {
        val groups = groupsOf(weekOf(listOf(HourSpan(hm(16), hm(20), weekdays)), false))
        assertEquals(listOf(listOf(7, 6), listOf(1, 2, 3, 4, 5)), groups.map { it.days })
        assertEquals(listOf(1, 2, 3, 4, 5), groupOf(groups, 3).days)
        assertEquals(3, anchorDay(listOf(1, 2, 3, 4, 5), today = 3))
        assertEquals(7, anchorDay(listOf(7, 6), today = 3))
    }

    @Test
    fun `a day is said in a line`() {
        val week = weekOf(listOf(HourSpan(hm(16), hm(20), weekdays)), false)
        assertEquals("Open 4 PM to 8 PM", hoursSay(week[0]))
        assertEquals("Closed all day", hoursSay(week[5]))
        assertEquals("4 h open, Mon to Fri", hoursSub(week[0], weekdays))
        assertEquals("Open all day", hoursSay(weekOf(emptyList(), false)[0]))
        // Mostly open: the closed time is said.
        assertEquals("Closed 9 PM to 7 AM", hoursSay(weekOf(listOf(HourSpan(hm(21), hm(7))), true)[0]))
        val two = weekOf(listOf(HourSpan(hm(7), hm(8)), HourSpan(hm(16), hm(18))), false)[0]
        assertEquals("Open 7 AM to 8 AM and 4 PM to 6 PM", hoursSay(two))
        assertEquals("3 h open, every day", hoursSub(two, IsoDays.ALL))
    }

    @Test
    fun `days are named the short way`() {
        assertEquals("Every day", daysWords(IsoDays.ALL))
        assertEquals("Mon to Fri", daysWords(weekdays))
        assertEquals("Saturday", daysWords(setOf(6)))
        assertEquals("Sat to Mon", daysWords(setOf(6, 7, 1)))
        assertEquals("Mon, Wed and Sat", daysWords(setOf(1, 3, 6)))
        assertEquals("Sat and Sun", daysWords(setOf(6, 7)))
    }

    @Test
    fun `the row says today's hours, and says so when other days differ`() {
        assertEquals("Open all day", hoursToday(emptyList(), blocks = false, today = 2))
        assertEquals("Open 4 PM to 8 PM", hoursToday(listOf(HourSpan(hm(16), hm(20))), blocks = false, today = 2))
        assertEquals("Open 4 PM to 8 PM today", hoursToday(listOf(HourSpan(hm(16), hm(20), weekdays)), blocks = false, today = 2))
        assertEquals("Closed all day today", hoursToday(listOf(HourSpan(hm(16), hm(20), weekdays)), blocks = false, today = 6))
    }

    @Test
    fun `a tap flips a half hour and a slide opens or closes what it passes`() {
        // Cells count half hours from 6 AM: 4 PM is cell 20.
        val day = weekOf(listOf(HourSpan(hm(16), hm(18))), false)[0]
        val (tapped, opens) = slid(day, 10, 10)
        assertTrue(opens)
        assertEquals(30, tapped.cardinality() - day.cardinality())
        // From the open edge out over closed half hours: they open.
        val (wider, widens) = slid(day, 23, 27)
        assertTrue(widens)
        assertEquals("Open 4 PM to 8 PM", hoursSay(wider))
        assertEquals("Open 4 PM to 8 PM", slideSay(wider, 27, widens))
        // Over open half hours: they close.
        val (shorter, shortens) = slid(day, 22, 23)
        assertFalse(shortens)
        assertEquals("Open 4 PM to 5 PM", hoursSay(shorter))
        // Closing the last open half hours leaves nothing to store as hours.
        val (none, _) = slid(day, 20, 23)
        assertNull(packWeek(List(7) { none }))
    }

    @Test
    fun `half hours are drawn as far as they are open`() {
        val day = weekOf(listOf(HourSpan(hm(16, 15), hm(17))), false)[0]
        assertEquals(0.5f to 1f, cellPart(day, 20))
        assertEquals(0f to 1f, cellPart(day, 21))
        assertNull(cellPart(day, 22))
        assertNull(cellPart(BitSet(1440), 0))
    }

    @Test
    fun `a new time finds room and its ends never cross`() {
        val first = newSpan(emptyList(), weekOf(emptyList(), false)[0])
        assertEquals(HourSpan(hm(15), hm(20)), first)
        // 3 PM is taken: the next is an hour at 7 AM, the first tried hour with nothing open.
        val second = newSpan(listOf(first), weekOf(listOf(first), false)[0])
        assertEquals(HourSpan(hm(7), hm(8)), second)
        assertEquals(HourSpan(hm(15), hm(21)), withEnd(first, start = false, minute = hm(21)))
        // An end put on the other pushes it along half an hour.
        assertEquals(HourSpan(hm(20), hm(20, 30)), withEnd(first, start = true, minute = hm(20)))
        assertEquals(HourSpan(hm(14, 30), hm(15)), withEnd(first, start = false, minute = hm(15)))
    }

    @Test
    fun `a time keeps at least one day`() {
        val one = HourSpan(hm(16), hm(20), setOf(3))
        assertNull(withDay(one, 3))
        assertEquals(setOf(3, 4), withDay(one, 4)?.days)
        assertEquals(setOf(4), withDay(one.copy(days = setOf(3, 4)), 3)?.days)
    }

    @Test
    fun `ready-made times come from the child's own bedtime and school`() {
        assertEquals(listOf("All day"), hoursPresets(null).map { it.name })
        // Bedtime and school switched off: nothing is made up from their default times.
        assertEquals(listOf("All day"), hoursPresets(FocusSettings()).map { it.name })
        val rest = FocusSettings(
            bedtime = FocusWindow(enabled = true, startMinute = hm(21), endMinute = hm(7)),
            school = FocusWindow(enabled = true, startMinute = hm(8), endMinute = hm(15)),
        )
        val presets = hoursPresets(rest)
        assertEquals(listOf("All day", "After school", "Evening", "Not in school", "Not at night"), presets.map { it.name })
        assertEquals("Open 3 PM to 9 PM", hoursSay(presets[1].bits))
        assertEquals("Closed 9 PM to 7 AM", hoursSay(presets[4].bits))
        // A ready-made time goes onto the days shown only.
        val week = withPreset(weekOf(emptyList(), false), listOf(6, 7), presets[1])
        // Weekdays stay open round the clock: from 6 AM on each, and until 6 AM the morning after.
        val open = listOf(HourSpan(hm(6), 1440, weekdays), HourSpan(0, hm(6), setOf(2, 3, 4, 5, 6)))
        assertEquals(listOf(HourSpan(hm(15), hm(21), setOf(6, 7))) + open, packWeek(week)?.sortedBy { it.days.size })
    }

    @Test
    fun `a rule's days are kept when it is opened and saved`() {
        val rule = AppRule(packageName = "com.yt", schedule = listOf(TimeWindow(hm(16), hm(20), weekdays)))
        val draft = RuleDraft.of(rule, newApp = false, newAppBlocked = false)
        assertEquals(listOf(HourSpan(hm(16), hm(20), weekdays)), draft.spans)
        assertFalse(draft.everyDay)
        assertEquals(rule.schedule, draft.toRule("com.yt", "YouTube").schedule)
        // Only the days changed: that is a change to save.
        val all = draft.withHours(listOf(HourSpan(hm(16), hm(20))))
        assertTrue(all.differsFrom(draft))
        assertTrue(all.everyDay)
        assertEquals(listOf(TimeWindow(hm(16), hm(20), IsoDays.ALL)), all.toRule("com.yt", "YouTube").schedule)
        // Hours set here are open hours, whatever the rule held before.
        assertFalse(draft.copy(scheduleBlocks = true).withHours(draft.spans).scheduleBlocks)
    }
}
