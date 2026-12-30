package com.shahaabapps.watchdog.feature.alerts

import com.shahaabapps.core.model.Geofence
import com.shahaabapps.core.model.GeofenceEvent
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.watchdog.feature.geofence.MapDayAsk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** An arrival or a leaving row opens the Map's replay of that day at that minute. */
class PlaceMomentTest {

    private fun event(at: Long) = GeofenceEvent(id = "e", geofenceId = "g1", timestampMillis = at)

    @Test
    fun aPlaceRowKnowsThePhoneItCameFromAndItsTime() {
        val places = listOf(Geofence(id = "g1", name = "Home"))
        val item = alertItems(listOf("phone-2" to event(1_700_000_000_000L)), places) { "Tablet" }.single()
        assertEquals("phone-2", item.phoneId)
        assertEquals("phone-2" to 1_700_000_000_000L, placeMomentOf(FeedRow.Place(item)))
    }

    @Test
    fun aRowWithoutAPhoneOrATimeLeadsNowhere() {
        assertNull(placeMomentOf(FeedRow.Place(AlertItem(event(5L), "Home", known = true))))
        assertNull(placeMomentOf(FeedRow.Place(AlertItem(event(0L), "Home", known = true, phoneId = "p1"))))
        assertNull(placeMomentOf(FeedRow.Answered(TimeRequest())))
    }

    @Test
    fun theMapIsAskedForTheDayAndTheMomentOnce() {
        MapDayAsk.ask("p1", 42L)
        assertTrue(MapDayAsk.take("p1"))
        assertEquals(42L, MapDayAsk.takeMoment())
        assertNull("taken once", MapDayAsk.takeMoment())
        assertFalse(MapDayAsk.take("p1"))
    }

    @Test
    fun askingForTodayAloneLeavesNoMomentBehind() {
        MapDayAsk.ask("p1", 42L)
        MapDayAsk.ask("p2")
        assertTrue(MapDayAsk.take("p2"))
        assertNull(MapDayAsk.takeMoment())
    }
}
