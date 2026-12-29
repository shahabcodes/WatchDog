package com.shahaabapps.shield.feature.kid

import com.shahaabapps.core.model.FocusWindow
import com.shahaabapps.shield.enforcement.UsageTracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset
import java.time.ZonedDateTime

class KidEveningsTest {

    private val minute = 60_000L
    private val hour = 60 * minute

    // 9 PM to 7 AM, every day.
    private val bed = FocusWindow(enabled = true, startMinute = 21 * 60, endMinute = 7 * 60)

    // Wednesday 7 January 2026.
    private fun at(day: Int, hourOfDay: Int): ZonedDateTime = ZonedDateTime.of(2026, 1, day, hourOfDay, 0, 0, 0, ZoneOffset.UTC)
    private fun millis(day: Int, hourOfDay: Int): Long = at(day, hourOfDay).toInstant().toEpochMilli()

    private fun open(pkg: String, atMillis: Long) = UsageTracker.AppEvent(UsageTracker.EVENT_RESUMED, pkg, "Main", atMillis)
    private fun close(pkg: String, atMillis: Long) = UsageTracker.AppEvent(UsageTracker.EVENT_PAUSED, pkg, "Main", atMillis)

    @Test
    fun theNewestEveningIsTheLastBedtimeThatHasEnded() {
        val evenings = KidEvenings.evenings(bed, at(7, 10))
        assertEquals(KidEvenings.STARS, evenings.size)
        assertEquals(BedEvening(millis(6, 21), millis(7, 7)), evenings.first())
        assertEquals(BedEvening(millis(5, 21), millis(6, 7)), evenings[1])
    }

    @Test
    fun tonightDoesNotCountWhileItIsStillBedtime() {
        assertEquals(millis(6, 21), KidEvenings.evenings(bed, at(7, 23)).first().start)
        assertEquals(millis(6, 21), KidEvenings.evenings(bed, at(8, 3)).first().start)
        assertEquals(millis(7, 21), KidEvenings.evenings(bed, at(8, 7)).first().start)
    }

    @Test
    fun bedtimeThatIsOffOrEmptyHasNoEvenings() {
        assertTrue(KidEvenings.evenings(bed.copy(enabled = false), at(7, 10)).isEmpty())
        assertTrue(KidEvenings.evenings(bed.copy(endMinute = bed.startMinute), at(7, 10)).isEmpty())
    }

    @Test
    fun onlyTheDaysBedtimeIsOnForAreEvenings() {
        // Monday to Friday. Saturday 10 January, 10 AM: Friday's evening stopped at midnight, as Saturday has no Bedtime.
        val weekdays = bed.copy(days = setOf(1, 2, 3, 4, 5))
        val evenings = KidEvenings.evenings(weekdays, at(10, 10))
        assertEquals(BedEvening(millis(9, 21), millis(10, 0)), evenings.first())
        // Thursday's ran through to Friday morning.
        assertEquals(BedEvening(millis(8, 21), millis(9, 7)), evenings[1])
        // Monday 12 January: the newest is still Friday's; the weekend has none.
        assertEquals(millis(9, 21), KidEvenings.evenings(weekdays, at(12, 10)).first().start)
    }

    @Test
    fun aBedtimeInsideOneDayEndsTheSameDay() {
        val early = FocusWindow(enabled = true, startMinute = 20 * 60, endMinute = 23 * 60)
        assertEquals(BedEvening(millis(6, 20), millis(6, 23)), KidEvenings.evenings(early, at(7, 10)).first())
    }

    @Test
    fun anEveningWithNoAppsIsOnTime() {
        val evening = BedEvening(millis(6, 21), millis(7, 7))
        assertTrue(KidEvenings.onTime(evening, emptyList(), emptySet()))
    }

    @Test
    fun anAppUsedAfterBedtimeBeganIsNotOnTime() {
        val evening = BedEvening(millis(6, 21), millis(7, 7))
        val events = listOf(open("game", evening.start + 10 * minute), close("game", evening.start + 20 * minute))
        assertFalse(KidEvenings.onTime(evening, events, emptySet()))
    }

    @Test
    fun anAppLeftOpenIntoBedtimeCountsFromWhenBedtimeBegan() {
        val evening = BedEvening(millis(6, 21), millis(7, 7))
        val past = listOf(open("game", evening.start - hour), close("game", evening.start + 5 * minute))
        assertFalse(KidEvenings.onTime(evening, past, emptySet()))
        // Closed before Bedtime began: on time.
        val before = listOf(open("game", evening.start - hour), close("game", evening.start - minute))
        assertTrue(KidEvenings.onTime(evening, before, emptySet()))
    }

    @Test
    fun aClosedAppFlashingAndTheAppsThatStayOpenDoNotCount() {
        val evening = BedEvening(millis(6, 21), millis(7, 7))
        val flash = listOf(open("game", evening.start + hour), close("game", evening.start + hour + 2_000))
        assertTrue(KidEvenings.onTime(evening, flash, emptySet()))
        val call = listOf(open("phone", evening.start + hour), close("phone", evening.start + 2 * hour))
        assertTrue(KidEvenings.onTime(evening, call, setOf("phone")))
    }

    @Test
    fun useAfterBedtimeEndedDoesNotCountAgainstIt() {
        val evening = BedEvening(millis(6, 21), millis(7, 7))
        val morning = listOf(open("game", evening.end + minute), close("game", evening.end + hour))
        assertTrue(KidEvenings.onTime(evening, morning, emptySet()))
    }

    @Test
    fun theCountStopsAtTheFirstEveningThatWasNotOnTime() {
        val evenings = KidEvenings.evenings(bed, at(7, 10))
        // Two nights ago (evenings[2]) a game ran for ten minutes.
        val late = evenings[2].start + hour
        val events = listOf(open("game", late), close("game", late + 10 * minute))
        assertEquals(2, KidEvenings.inARow(evenings, events, emptySet(), knownFrom = 0L))
        assertEquals(KidEvenings.STARS, KidEvenings.inARow(evenings, emptyList(), emptySet(), knownFrom = 0L))
    }

    @Test
    fun lastNightNotOnTimeIsNone() {
        val evenings = KidEvenings.evenings(bed, at(7, 10))
        val late = evenings.first().start + hour
        val events = listOf(open("game", late), close("game", late + 10 * minute))
        assertEquals(0, KidEvenings.inARow(evenings, events, emptySet(), knownFrom = 0L))
    }

    @Test
    fun eveningsThePhoneHasNoRecordOfAreNotCounted() {
        val evenings = KidEvenings.evenings(bed, at(7, 10))
        // The phone remembers back to the start of the third newest evening only.
        assertEquals(3, KidEvenings.inARow(evenings, emptyList(), emptySet(), knownFrom = evenings[2].start))
        // It remembers nothing from before last night began: nothing to say.
        assertNull(KidEvenings.inARow(evenings, emptyList(), emptySet(), knownFrom = evenings.first().start + 1))
        assertNull(KidEvenings.inARow(emptyList(), emptyList(), emptySet(), knownFrom = 0L))
    }
}
