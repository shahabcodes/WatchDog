package com.shahaabapps.watchdog.feature.geofence

import com.shahaabapps.core.model.TrailPoint
import com.shahaabapps.core.model.TravelStop
import com.shahaabapps.watchdog.feature.travel.TravelStopItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class PlaybackTest {

    private val min = 60_000L

    private fun p(lat: Double, lng: Double, t: Long) = TrailPoint(lat, lng, t)

    private fun stop(id: String, arrive: Long, leave: Long, place: String? = null, current: Boolean = false) =
        TravelStopItem(
            stop = TravelStop(id = id, latitude = 1.0, longitude = 2.0, arrivalMillis = arrive, departureMillis = leave),
            placeName = place,
            current = current,
        )

    @Test
    fun `a trail breaks into segments only at long gaps`() {
        val trail = listOf(p(0.0, 0.0, 0), p(0.0, 0.1, 5 * min), p(0.0, 0.2, 10 * min + 1), p(0.0, 0.3, 12 * min))
        val segments = splitTrailSegments(trail)
        assertEquals(listOf(trail.take(2), trail.drop(2)), segments)
        assertEquals(emptyList<List<TrailPoint>>(), splitTrailSegments(emptyList()))
        assertEquals(listOf(trail.take(1)), splitTrailSegments(trail.take(1)))
    }

    @Test
    fun `the dot is interpolated along the trail and held at its ends`() {
        val trail = listOf(p(0.0, 0.0, 1_000), p(10.0, 20.0, 2_000))
        assertNull(positionAt(emptyList(), 5))
        assertEquals(0.0 to 0.0, positionAt(trail, 0))
        assertEquals(10.0 to 20.0, positionAt(trail, 9_999))
        assertEquals(5.0 to 10.0, positionAt(trail, 1_500))
        assertEquals(2.5 to 5.0, positionAt(trail, 1_250))
    }

    @Test
    fun `distance and centre come from the trail's points`() {
        assertEquals(0.0, trailDistanceKm(emptyList()), 0.0)
        // One degree of latitude is about 111 km.
        val km = trailDistanceKm(listOf(p(0.0, 0.0, 0), p(0.5, 0.0, 1), p(1.0, 0.0, 2)))
        assertEquals(111.2, km, 0.5)
        assertNull(trailCenter(emptyList()))
        assertEquals(1.0 to 3.0, trailCenter(listOf(p(0.0, 2.0, 0), p(2.0, 4.0, 1))))
    }

    @Test
    fun `stops are numbered by arrival, leaving out where they are now`() {
        val stops = listOf(
            stop("now", 900, 900, current = true),
            stop("b", 500, 600),
            stop("a", 100, 200),
        )
        assertEquals(mapOf("a" to 1, "b" to 2), numberStops(stops))
    }

    @Test
    fun `playback time follows the progress through the day`() {
        assertEquals(1_000L, playbackTime(1_000, 0f, 600))
        assertEquals(1_300L, playbackTime(1_000, 0.5f, 600))
        assertEquals(1_600L, playbackTime(1_000, 1f, 600))
    }

    @Test
    fun `playback takes about a hundredth of the day, within a watchable range`() {
        // A short errand is stretched to 12 s; a long day capped at 4 min.
        assertEquals(12_000, playbackDurationMs(rangeMs = 10 * min, remaining = 1f, speed = 1f))
        assertEquals(240_000, playbackDurationMs(rangeMs = 24 * 60 * min, remaining = 1f, speed = 1f))
        // A one-hour window plays in 36 s; faster speeds and less left take less.
        assertEquals(36_000, playbackDurationMs(rangeMs = 60 * min, remaining = 1f, speed = 1f))
        assertEquals(9_000, playbackDurationMs(rangeMs = 60 * min, remaining = 0.5f, speed = 2f))
        assertEquals(1, playbackDurationMs(rangeMs = 60 * min, remaining = 0f, speed = 4f))
    }

    @Test
    fun `the strip on a child's page runs from 6 AM to 11 PM of that day`() {
        val zone = ZoneId.of("Asia/Karachi")
        val day = LocalDate.of(2026, 3, 14)
        val strip = dayStrip(day, zone)
        assertEquals(day.atTime(6, 0).atZone(zone).toInstant().toEpochMilli(), strip.startMs)
        assertEquals(day.atTime(23, 0).atZone(zone).toInstant().toEpochMilli(), strip.endMs)
        assertEquals(17 * 60 * min, strip.rangeMs)
    }

    @Test
    fun `only recorded stays that touch the strip count as today's places`() {
        val strip = DaySpan(startMs = 1_000, rangeMs = 1_000)
        val stops = listOf(
            stop("now", 1_900, 1_900, current = true),
            stop("late", 1_500, 1_700),
            stop("before", 100, 900),
            stop("across", 800, 1_200),
            stop("after", 2_000, 2_400),
        )
        assertEquals(listOf("across", "late"), staysWithin(stops, strip).map { it.stop.id })
        // A day with only "where they are now" has no places yet: the strip is left out.
        assertEquals(emptyList<TravelStopItem>(), staysWithin(stops.take(1), strip))
    }

    @Test
    fun `this moment sits along the strip and stops at its ends`() {
        val strip = DaySpan(startMs = 1_000, rangeMs = 1_000)
        assertEquals(0f, momentIn(strip, 500), 0f)
        assertEquals(0.25f, momentIn(strip, 1_250), 0f)
        assertEquals(1f, momentIn(strip, 5_000), 0f)
        assertEquals(0f, momentIn(DaySpan(1_000, 0), 1_500), 0f)
    }

    @Test
    fun `a stay carries its saved place's picture onto the strip`() {
        val home = TravelStopItem(
            stop = TravelStop(id = "h", latitude = 1.0, longitude = 2.0, arrivalMillis = 0, departureMillis = 500),
            placeName = "Home",
            placeIcon = "home",
        )
        assertEquals(
            listOf(StopSpan(0f, 0.5f, saved = true, icon = "home", tone = PlaceTone.BLUE)),
            stopSpans(listOf(home), 0, 1_000),
        )
        // A stay at no saved place has no colour of its own.
        val street = home.copy(placeName = null, placeIcon = null, address = "Main St")
        assertEquals(listOf(StopSpan(0f, 0.5f, saved = false)), stopSpans(listOf(street), 0, 1_000))
    }

    @Test
    fun `each saved place keeps one colour on the strip`() {
        assertEquals(PlaceTone.BLUE, placeTone("Our house", "home"))
        assertEquals(PlaceTone.BLUE, placeTone(" Home ", "place"))
        assertEquals(PlaceTone.AMBER, placeTone("Oak Primary", "school"))
        assertEquals(PlaceTone.GREEN, placeTone("Football", "park"))
        // A place saved before places had pictures goes by its name.
        assertEquals(PlaceTone.AMBER, placeTone("School", ""))
        assertEquals(PlaceTone.GREEN, placeTone(" Park", null))
        assertEquals(PlaceTone.AMBER, placeTone("school", "place"))
        // Any other place: one of the remaining colours, the same whenever it is drawn and however it is typed.
        val other = placeTone("Grandma's", "friends")
        assertEquals(other, placeTone(" grandma's ", "place"))
        assertFalse(other in setOf(PlaceTone.BLUE, PlaceTone.AMBER, PlaceTone.GREEN))
    }

    @Test
    fun `the Map opens on the day once, and only for the child it was asked for`() {
        assertFalse(MapDayAsk.take("leo"))
        MapDayAsk.ask("leo")
        assertFalse(MapDayAsk.take("emma"))
        // Asked for Leo, taken by Emma's Map: nothing stays asked.
        assertFalse(MapDayAsk.take("leo"))
        MapDayAsk.ask("leo")
        assertTrue(MapDayAsk.take("leo"))
        assertFalse(MapDayAsk.take("leo"))
    }

    @Test
    fun `a stop's number takes the replay to when they got there`() {
        assertEquals(0.25f, stopProgress(arrivalMillis = 1_250, startMs = 1_000, rangeMs = 1_000))
        // A stop before the day's first point, or after its last, is held at the ends.
        assertEquals(0f, stopProgress(arrivalMillis = 500, startMs = 1_000, rangeMs = 1_000))
        assertEquals(1f, stopProgress(arrivalMillis = 9_000, startMs = 1_000, rangeMs = 1_000))
        // A day with no length has nowhere to go.
        assertEquals(0f, stopProgress(arrivalMillis = 1_000, startMs = 1_000, rangeMs = 0))
    }

    @Test
    fun `dragging the face moves the replay by the share of the strip it was dragged`() {
        // A quarter of the strip to the right of where it was taken hold of.
        assertEquals(0.75f, draggedProgress(from = 0.5f, dragPx = 100f, widthPx = 400f), 0f)
        assertEquals(0.25f, draggedProgress(from = 0.5f, dragPx = -100f, widthPx = 400f), 0f)
        // Not dragged yet: it stays where it was, so the face never jumps to the finger.
        assertEquals(0.5f, draggedProgress(from = 0.5f, dragPx = 0f, widthPx = 400f), 0f)
        // Past either end of the day it stops there.
        assertEquals(1f, draggedProgress(from = 0.9f, dragPx = 300f, widthPx = 400f), 0f)
        assertEquals(0f, draggedProgress(from = 0.1f, dragPx = -300f, widthPx = 400f), 0f)
        // A strip that has not been measured yet moves nothing.
        assertEquals(0.5f, draggedProgress(from = 0.5f, dragPx = 40f, widthPx = 0f), 0f)
    }

    @Test
    fun `a dragged face gives the time and the place on the path for that moment`() {
        val start = 8 * 60 * min
        val trail = listOf(p(0.0, 0.0, start), p(10.0, 20.0, start + 60 * min), p(10.0, 40.0, start + 120 * min))
        val range = trail.last().timestampMillis - start
        // Dragged from the start of the day to a quarter of the way along a 400 px strip.
        val at = draggedProgress(from = 0f, dragPx = 100f, widthPx = 400f)
        val time = playbackTime(start, at, range)
        assertEquals(start + 30 * min, time)
        assertEquals(5.0 to 10.0, positionAt(trail, time))
        // The moment and the share of the day say the same thing, both ways round.
        assertEquals(at, stopProgress(time, start, range), 0f)
        // Let go at the end of the day: the pin is where the path ends.
        val end = playbackTime(start, draggedProgress(at, 900f, 400f), range)
        assertEquals(10.0 to 40.0, positionAt(trail, end))
    }

    @Test
    fun `a pin dragged on the map goes to the nearest point of the day's path`() {
        // An hour east along the top, then an hour south down the right side, on the screen.
        val day = DaySpan(startMs = 1_000L, rangeMs = 120 * min)
        val route = listOf(RoutePoint(0f, 0f, 1_000L), RoutePoint(100f, 0f, 1_000L + 60 * min), RoutePoint(100f, 100f, 1_000L + 120 * min))
        // A finger below the first stretch: the point straight above it, a quarter of the day in.
        assertEquals(0.25f, routeProgress(route, 50f, 30f, from = 0f, day = day, slackPx = 0f)!!, 0.001f)
        // A finger right of the second stretch: the point beside it.
        assertEquals(0.75f, routeProgress(route, 160f, 50f, from = 0f, day = day, slackPx = 0f)!!, 0.001f)
        // On the corner itself: the middle of the day.
        assertEquals(0.5f, routeProgress(route, 100f, 0f, from = 0f, day = day, slackPx = 0f)!!, 0.001f)
        // Past either end of the path it stops at the day's ends.
        assertEquals(0f, routeProgress(route, -80f, -10f, from = 0.5f, day = day, slackPx = 0f)!!, 0f)
        assertEquals(1f, routeProgress(route, 100f, 400f, from = 0.5f, day = day, slackPx = 0f)!!, 0f)
        // The moment and the place on the path agree with what the strip's face gives for that share of the day.
        val trail = listOf(p(0.0, 0.0, 1_000L), p(0.0, 10.0, 1_000L + 60 * min), p(-10.0, 10.0, 1_000L + 120 * min))
        val at = routeProgress(route, 50f, 30f, from = 0f, day = day, slackPx = 0f)!!
        assertEquals(0.0 to 5.0, positionAt(trail, playbackTime(day.startMs, at, day.rangeMs)))
    }

    @Test
    fun `a pin dragged where the path passes twice stays in the part of the day it was in`() {
        // There and back along one road: out in the first hour, back in the second.
        val day = DaySpan(startMs = 0L, rangeMs = 120 * min)
        val route = listOf(RoutePoint(0f, 0f, 0L), RoutePoint(100f, 0f, 60 * min), RoutePoint(0f, 2f, 120 * min))
        // The finger is a little nearer the way back, but the replay stood on the way out: it stays there.
        assertEquals(0.25f, routeProgress(route, 50f, 0.6f, from = 0.2f, day = day, slackPx = 8f)!!, 0.01f)
        // Standing on the way back, the same finger gives the way back.
        assertEquals(0.75f, routeProgress(route, 50f, 0.6f, from = 0.8f, day = day, slackPx = 8f)!!, 0.01f)
        // With no slack the nearest wins, wherever the replay stood.
        assertEquals(0.75f, routeProgress(route, 50f, 0.6f, from = 0.2f, day = day, slackPx = 0f)!!, 0.01f)
        // A long stay at one spot: coming to it from before, the replay stands at its start, not its end.
        val stay = listOf(
            RoutePoint(0f, 0f, 0L),
            RoutePoint(50f, 0f, 30 * min),
            RoutePoint(50f, 0f, 90 * min),
            RoutePoint(100f, 0f, 120 * min),
        )
        assertEquals(0.25f, routeProgress(stay, 50f, 0f, from = 0.1f, day = day, slackPx = 8f)!!, 0.03f)
        assertEquals(0.75f, routeProgress(stay, 50f, 0f, from = 0.9f, day = day, slackPx = 8f)!!, 0.03f)
    }

    @Test
    fun `a pin with no path or no day to follow is not moved`() {
        val day = DaySpan(startMs = 0L, rangeMs = 60 * min)
        assertNull(routeProgress(emptyList(), 10f, 10f, from = 0.5f, day = day, slackPx = 8f))
        assertNull(routeProgress(listOf(RoutePoint(0f, 0f, 0L)), 10f, 10f, from = 0.5f, day = DaySpan(0L, 0L), slackPx = 8f))
        // A single point of path: the pin is there, at that point's moment.
        assertEquals(0.5f, routeProgress(listOf(RoutePoint(0f, 0f, 30 * min)), 90f, 90f, from = 0f, day = day, slackPx = 8f)!!, 0.001f)
    }

    @Test
    fun `which day offers today and the three days before, newest first`() {
        val today = LocalDate.of(2026, 3, 2)
        assertEquals(
            listOf(today, LocalDate.of(2026, 3, 1), LocalDate.of(2026, 2, 28), LocalDate.of(2026, 2, 27)),
            quickDays(today),
        )
    }

    @Test
    fun `play at the day's end starts the day again`() {
        val day = 10 * 60 * min
        assertTrue(atDayEnd(1f, day))
        assertTrue(atDayEnd(0.997f, day))
        assertFalse(atDayEnd(0.9f, day))
        // A short errand can still be paused and played on near its end.
        assertFalse(atDayEnd(0.9f, 10 * min))
    }

    @Test
    fun `the strip covers the whole day and its face stops at the first and last position`() {
        val zone = ZoneId.of("UTC")
        val date = LocalDate.of(2026, 3, 10)
        val usual = dayStrip(date, zone)
        val out = DaySpan(usual.startMs + 60 * min, 60 * min)
        val strip = stripSpan(date, out, zone)
        assertEquals(usual, strip)
        assertEquals(1f / 17f, onStrip(0f, out, strip), 0.001f)
        assertEquals(2f / 17f, onStrip(1f, out, strip), 0.001f)
        assertEquals(0f, fromStrip(0f, out, strip), 0.001f)
        assertEquals(1f, fromStrip(1f, out, strip), 0.001f)
        assertEquals(0.5f, fromStrip(1.5f / 17f, out, strip), 0.001f)
        // Out before 6 AM: the strip starts there instead.
        val early = DaySpan(usual.startMs - 60 * min, 120 * min)
        assertEquals(early.startMs, stripSpan(date, early, zone).startMs)
        assertEquals(usual.endMs, stripSpan(date, early, zone).endMs)
    }

    @Test
    fun `only a break in the positions on the way itself counts as silent`() {
        val trail = listOf(0L, 4L, 20L, 22L).map { TrailPoint(0.0, 0.0, it * min) }
        assertEquals(16L, silentMinutes(trail, 0, 30 * min))
        assertEquals(5L, silentMinutes(trail, 15 * min, 30 * min))
        assertEquals(0L, silentMinutes(trail, 0, 4 * min))
    }
}
