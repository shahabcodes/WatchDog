package com.shahaabapps.watchdog.feature.geofence

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaceDraftTest {

    @Test
    fun `taps only place something after a type is picked`() {
        val draft = PlaceDraft()
        draft.tap(1.0, 2.0)
        assertNull(draft.pending)
        assertFalse(draft.showCircleSheet)

        draft.showCategorySheet = true
        draft.pickCategory("school")
        assertTrue(draft.placing)
        assertFalse(draft.showCategorySheet)
        assertEquals("school", draft.selectedIcon)

        draft.pendingRadius = 400f
        draft.tap(1.0, 2.0)
        assertEquals(1.0 to 2.0, draft.pending)
        assertEquals(DEFAULT_RADIUS_M, draft.pendingRadius)
        assertTrue(draft.showCircleSheet)

        draft.circleSaved()
        assertNull(draft.pending)
        assertFalse(draft.showCircleSheet)
        assertFalse(draft.placing)
    }

    @Test
    fun `an area collects corners, and undo puts a removed one back`() {
        val draft = PlaceDraft()
        draft.pending = 5.0 to 5.0
        draft.pickArea()
        assertEquals(DrawMode.AREA, draft.mode)
        assertNull(draft.pending)
        draft.tap(1.0, 1.0)
        draft.tap(2.0, 2.0)
        draft.tap(3.0, 3.0)
        assertEquals(listOf(1.0 to 1.0, 2.0 to 2.0, 3.0 to 3.0), draft.area)
        assertFalse(draft.showCircleSheet)

        val removed = draft.removePoint(1)
        assertEquals(2.0 to 2.0, removed)
        assertEquals(listOf(1.0 to 1.0, 3.0 to 3.0), draft.area)
        assertNull(draft.removePoint(5))
        draft.restorePoint(1, removed!!)
        assertEquals(listOf(1.0 to 1.0, 2.0 to 2.0, 3.0 to 3.0), draft.area)
        // Put back at the end when the list has since shrunk.
        draft.area = emptyList()
        draft.restorePoint(2, 9.0 to 9.0)
        assertEquals(listOf(9.0 to 9.0), draft.area)

        draft.showAreaSheet = true
        draft.areaSaved()
        assertFalse(draft.showAreaSheet)
        assertEquals(emptyList<Pair<Double, Double>>(), draft.area)
        assertFalse(draft.placing)
        assertEquals(DrawMode.PIN, draft.mode)
    }

    @Test
    fun `picking a type clears an area being drawn`() {
        val draft = PlaceDraft()
        draft.pickArea()
        draft.tap(1.0, 1.0)
        draft.pickCategory("park")
        assertEquals(DrawMode.PIN, draft.mode)
        assertEquals(emptyList<Pair<Double, Double>>(), draft.area)
    }

    @Test
    fun `cancel goes back to just looking at the map`() {
        val draft = PlaceDraft()
        draft.pickArea()
        draft.tap(1.0, 1.0)
        draft.cancel()
        assertFalse(draft.placing)
        assertNull(draft.pending)
        assertEquals(emptyList<Pair<Double, Double>>(), draft.area)
        assertEquals(DrawMode.PIN, draft.mode)
    }

    @Test
    fun `a Today stop opens its New place sheet, named by its address, with no drop banner`() {
        val draft = PlaceDraft()
        draft.pickArea()
        draft.selectedIcon = "gym"
        draft.saveStopAsPlace(3.0, 4.0, "400B Ortega Avenue")
        assertEquals(3.0 to 4.0, draft.pending)
        assertEquals("place", draft.selectedIcon)
        assertEquals("400B Ortega Avenue", draft.pendingName)
        assertEquals(DrawMode.PIN, draft.mode)
        assertFalse(draft.placing)
        assertTrue(draft.fromToday)
        assertTrue(draft.showCircleSheet)

        draft.dismissCircleSheet()
        assertFalse(draft.showCircleSheet)
        assertNull(draft.pending)
        assertNull(draft.pendingName)
        // Nothing left behind: no "Tap the map" banner after Back.
        assertFalse(draft.placing)
        assertFalse(draft.fromToday)
    }
}
