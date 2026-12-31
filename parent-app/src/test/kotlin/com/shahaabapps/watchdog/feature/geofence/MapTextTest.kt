package com.shahaabapps.watchdog.feature.geofence

import com.shahaabapps.core.model.ChildLocation
import com.shahaabapps.core.model.Geofence
import com.shahaabapps.core.model.GeofenceTrigger
import com.shahaabapps.core.model.TravelStop
import com.shahaabapps.watchdog.feature.home.Whereabouts
import com.shahaabapps.watchdog.feature.travel.TravelStopItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class MapTextTest {

    private val min = 60_000L

    private fun item(arrive: Long, leave: Long, place: String? = null, address: String? = null, current: Boolean = false) =
        TravelStopItem(
            stop = TravelStop(id = "$arrive", arrivalMillis = arrive, departureMillis = leave),
            placeName = place,
            address = address,
            current = current,
        )

    @Test
    fun `ages read as minutes, hours then days`() {
        assertEquals("just now", agoLabel(59_000))
        assertEquals("5 min ago", agoLabel(5 * min))
        assertEquals("2 h ago", agoLabel(130 * min))
        assertEquals("3 d ago", agoLabel(3 * 1440 * min))
    }

    @Test
    fun `an old fix is flagged as maybe out of date`() {
        assertEquals("Updated 9 min ago", freshnessLabel(9 * min))
        assertEquals("Updated 10 min ago", freshnessLabel(OUTDATED_FIX_MS))
        assertEquals("Updated 11 min ago · may be out of date", freshnessLabel(11 * min))
    }

    @Test
    fun `arrive and leave alerts pick the trigger`() {
        assertEquals(GeofenceTrigger.ENTER_EXIT, triggerFor(enter = true, exit = true))
        assertEquals(GeofenceTrigger.ENTER, triggerFor(enter = true, exit = false))
        assertEquals(GeofenceTrigger.EXIT, triggerFor(enter = false, exit = true))
        // Both off still saves a trigger (the place is just inactive).
        assertEquals(GeofenceTrigger.ENTER, triggerFor(enter = false, exit = false))
    }

    @Test
    fun `place types name the new place`() {
        assertEquals("School", categoryName("school"))
        assertEquals("", categoryName("place"))
    }

    @Test
    fun `sizes read plainly`() {
        assertEquals("150 metres", radiusDescription(150.2f))
    }

    @Test
    fun `events use the saved name, else the event's own, else a place`() {
        assertEquals("Arrived at Home", placeEventTitle(true, "Home", "Old name"))
        assertEquals("Left Old name", placeEventTitle(false, null, "Old name"))
        assertEquals("Left a place", placeEventTitle(false, null, ""))
    }

    @Test
    fun `the day sheet sums up the trips`() {
        assertEquals("No trips yet today", daySummary(0, 0.01, "Today"))
        assertEquals("No trips this day", daySummary(0, 0.0, "Mon, Mar 2"))
        assertEquals("0 places · 0.3 km", daySummary(0, 0.3, "Today"))
        assertEquals("1 place · 4.2 km", daySummary(1, 4.21, "Today"))
        assertEquals("Stayed at 1 place", daySummary(1, 0.02, "Today"))
        assertEquals("3 places · 12.0 km", daySummary(3, 12.0, "Today"))
    }

    @Test
    fun `timeline rows name each stop and how long it was`() {
        val time = { ms: Long -> "t${ms / min}" }
        assertEquals("Here now", stopDetail(item(0, 0, current = true), time))
        assertEquals("t10 to t100, 1h 30m", stopDetail(item(10 * min, 100 * min), time))
        assertEquals("Current location", stopTitle(item(0, 0, current = true)))
        assertEquals("Stop", stopTitle(item(0, 0)))
        assertEquals("Main St", stopTitle(item(0, 0, address = "Main St")))
        assertEquals("Home", stopTitle(item(0, 0, place = "Home", address = "Main St")))
    }

    @Test
    fun `legs give the time and distance between stops`() {
        val older = TravelStop(latitude = 0.0, longitude = 0.0, arrivalMillis = 0, departureMillis = 10 * min)
        val near = TravelStop(latitude = 0.001, longitude = 0.0, arrivalMillis = 22 * min)
        val far = TravelStop(latitude = 0.1, longitude = 0.0, arrivalMillis = 5 * min)
        assertEquals("111 m in 12m", legLabel(near, older))
        // Overlapping times count as no gap.
        assertTrue(legLabel(far, older).startsWith("11.1 km in 0m"))
    }

    @Test
    fun `durations, clock minutes and dates read plainly`() {
        assertEquals("45m", durationShort(45))
        assertEquals("2h", durationShort(120))
        assertEquals("1h 5m", durationShort(65))
        assertEquals("12:00 AM", minuteLabel(0))
        assertEquals("1:30 PM", minuteLabel(13 * 60 + 30))
        assertEquals("11:59 PM", minuteLabel(24 * 60 - 1))
        val today = LocalDate.of(2026, 3, 10)
        assertEquals("Today", dateLabel(today, today))
        assertTrue(dateLabel(today.minusDays(1), today) != "Today")
        assertEquals("Yesterday", dateLabel(today.minusDays(1), today))
        assertEquals("Sunday", dateLabel(today.minusDays(2), today))
        assertEquals("Fri, Mar 6", dateLabel(today.minusDays(4), today))
        assertEquals("today", inSentence("Today"))
        assertEquals("Sunday", inSentence("Sunday"))
    }

    @Test
    fun `a stay still going on runs to now, and a silent way says so`() {
        val home = item(10 * min, 40 * min).copy(stillThere = true)
        assertEquals("t10 to now, 1h 30m", stopDetail(home, { "t${it / min}" }, nowMs = 100 * min))
        val older = TravelStop(latitude = 0.0, longitude = 0.0, arrivalMillis = 0, departureMillis = 10 * min)
        val newer = TravelStop(latitude = 0.001, longitude = 0.0, arrivalMillis = 22 * min)
        assertEquals("111 m in 12m", legWords(newer, older, silent = 0))
        assertEquals("111 m in 12m. No position for 6m", legWords(newer, older, silent = 6))
    }

    @Test
    fun `the child is at the nearest saved place that holds them`() {
        val here = ChildLocation(latitude = 1.0, longitude = 1.0)
        val home = Geofence(name = "Home", latitude = 1.0, longitude = 1.0, icon = "home")
        val school = Geofence(name = "School", latitude = 1.0005, longitude = 1.0, icon = "school")
        val off = Geofence(name = "Park", latitude = 1.0, longitude = 1.0, active = false)
        assertEquals(Whereabouts("Leo", known = false), whereaboutsOf("Leo", null, listOf(home), null, null))
        assertEquals(
            Whereabouts("Leo", known = true, place = "Home", home = true, near = "Main St"),
            whereaboutsOf("Leo", here, listOf(school, home, off), null, "Main St"),
        )
        // A place that is switched off doesn't count; nor does one too far away.
        val far = Geofence(name = "Gym", latitude = 2.0, longitude = 2.0)
        assertEquals(Whereabouts("Leo", known = true, near = "Main St"), whereaboutsOf("Leo", here, listOf(off, far), null, "Main St"))
        // Until the places have loaded, the place remembered from last time stands in.
        assertEquals(Whereabouts("Leo", known = true, place = "School"), whereaboutsOf("Leo", here, null, "School", null))
        assertFalse(whereaboutsOf("Leo", here, emptyList(), "School", null).home)
    }

    @Test
    fun `the live headline says where the child is in words`() {
        assertEquals("Leo is home", liveHeadline(Whereabouts("Leo", known = true, place = "Home", home = true, near = "Main St")))
        assertEquals("Leo is at School", liveHeadline(Whereabouts("Leo", known = true, place = "School")))
        assertEquals("Near Main St", liveHeadline(Whereabouts("Leo", known = true, near = "Main St")))
        assertEquals("Leo is out", liveHeadline(Whereabouts("Leo", known = true)))
        assertEquals("Finding Leo…", liveHeadline(Whereabouts("Leo", known = false)))
    }

    @Test
    fun `the replay headline names the stop of the moment, or the way between two`() {
        val stops = listOf(
            item(0, 30 * min, place = "Home"),
            item(60 * min, 70 * min, address = "Main St"),
            item(90 * min, 95 * min),
            item(120 * min, 120 * min, place = "School", current = true),
        )
        assertEquals("Home", momentHeadline(stops, 10 * min))
        assertEquals("On the way", momentHeadline(stops, 45 * min))
        assertEquals("At Main St", momentHeadline(stops, 65 * min))
        assertEquals("Stop", momentHeadline(stops, 92 * min))
        assertEquals("At School", momentHeadline(stops, 130 * min))
        // Looking back, a way that ended at a saved place names it; one that ended anywhere else does not.
        assertEquals("On the way to School", momentHeadline(stops, 100 * min))
        assertEquals("On the way", momentHeadline(stops, 80 * min))
        val back = listOf(item(0, 30 * min, place = "School"), item(60 * min, 90 * min, place = "Home"))
        assertEquals("On the way home", momentHeadline(back, 45 * min))
        // After the last stop nothing says where the way leads.
        assertEquals("On the way", momentHeadline(back, 100 * min))
    }

    @Test
    fun `arrivals name the child, and coming home reads as home`() {
        assertEquals("Leo got home", arrivalLine("Leo", true, "Home", "Old", home = true))
        assertEquals("Leo arrived at School", arrivalLine("Leo", true, "School", "Old", home = false))
        assertEquals("Leo left Home", arrivalLine("Leo", false, "Home", "Old", home = true))
        assertEquals("Leo left a place", arrivalLine("Leo", false, null, "", home = false))
        // Before the child's name is known, the line stays about the place alone.
        assertEquals("Arrived at School", arrivalLine(null, true, "School", "", home = false))
    }
}
