package com.shahaabapps.watchdog.feature.kids

import com.shahaabapps.watchdog.ui.shell.deviceStateLine
import com.shahaabapps.watchdog.ui.shell.familyCardLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Rows of tiles are always full, and long names get wider tiles. */
class RowsTest {
    private fun sizes(n: Int, perRow: Int) = fullRows((1..n).toList(), perRow).map { it.size }

    @Test
    fun everyRowIsFullForOneToSevenTiles() {
        assertEquals(listOf(1), sizes(1, 4))
        assertEquals(listOf(2), sizes(2, 4))
        assertEquals(listOf(3), sizes(3, 4))
        assertEquals(listOf(4), sizes(4, 4))
        assertEquals(listOf(3, 2), sizes(5, 4))
        assertEquals(listOf(3, 3), sizes(6, 4))
        assertEquals(listOf(4, 3), sizes(7, 4))
        // Three to a row, as the app tiles and Family cards are.
        assertEquals(listOf(2, 2), sizes(4, 3))
        assertEquals(listOf(3, 2), sizes(5, 3))
        assertEquals(listOf(3, 2, 2), sizes(7, 3))
        assertTrue(fullRows(emptyList<Int>(), 3).isEmpty())
    }

    @Test
    fun rowsKeepTheOrderAndLoseNothing() {
        for (n in 1..7) assertEquals((1..n).toList(), fullRows((1..n).toList(), 4).flatten())
    }

    @Test
    fun aLongNameWidensTheTiles() {
        assertEquals(4, tilesPerRow(listOf("Leo", "Emma", "Omar", "Sara", "Zaid")))
        assertEquals(3, tilesPerRow(listOf("Leo", "Abdulrahman", "Omar", "Sara", "Zaid", "Mona")))
        assertTrue(isLongName("Abdulrahman"))
        // Six children with a long name: two full rows of three.
        assertEquals(listOf(3, 3), sizes(6, tilesPerRow(listOf("Abdulrahman"))))
    }

    @Test
    fun aChildIsOneCardHoweverManyDevices() {
        assertEquals("2 devices", familyCardLine(devices = 2, device = "Pixel 7a", restoreWaiting = false))
        assertEquals("3 devices", familyCardLine(devices = 3, device = "Pixel 7a", restoreWaiting = false))
        assertEquals("Pixel 7a", familyCardLine(devices = 1, device = "Pixel 7a", restoreWaiting = false))
        assertEquals("Restore waiting", familyCardLine(devices = 2, device = "Pixel 7a", restoreWaiting = true))
        assertEquals("Online, 82% battery", deviceStateLine(online = true, batteryPercent = 82))
        assertEquals("Online", deviceStateLine(online = true, batteryPercent = 0))
        assertEquals("Offline", deviceStateLine(online = false, batteryPercent = 82))
    }

    @Test
    fun theSwitchSaysTheTimeLeftOnEachDevice() {
        assertEquals("1h 45m left", deviceLine(hasLimits = true, left = 105))
        assertEquals("No time left", deviceLine(hasLimits = true, left = 0))
        assertEquals("No limits", deviceLine(hasLimits = false, left = 0))
        assertEquals("", deviceLine(hasLimits = null, left = null))
    }

    @Test
    fun theRulesToKeepAreNamedByDeviceUnlessTwoShareAName() {
        assertEquals(listOf("Pixel 7a", "Tab A9"), keepNames(listOf("Leo" to "Pixel 7a", "Emma" to "Tab A9")))
        assertEquals(listOf("Leo", "Emma"), keepNames(listOf("Leo" to "Pixel 7a", "Emma" to "Pixel 7a")))
    }

    @Test
    fun theJoinPageAsksByName() {
        assertEquals("Do both belong to Leo?", joinTitle(2, "Leo"))
        assertEquals("Do they all belong to Leo?", joinTitle(3, "Leo"))
        assertEquals("Join devices", joinTitle(1, "Leo"))
        assertEquals("Checking what changes…", joinNote(null))
    }
}
