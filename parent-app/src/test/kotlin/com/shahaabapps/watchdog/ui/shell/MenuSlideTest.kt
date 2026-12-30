package com.shahaabapps.watchdog.ui.shell

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The Menu pill: press, slide onto an entry and let go; a plain tap still opens and closes it. */
class MenuSlideTest {

    private val bounds = mapOf(
        SLIDE_FIND to Rect(0f, 0f, 200f, 50f),
        0 to Rect(0f, 60f, 100f, 140f),
        1 to Rect(110f, 60f, 210f, 140f),
    )

    @Test
    fun theEntryUnderTheFingerIsFound() {
        assertEquals(SLIDE_FIND, entryAt(bounds, Offset(20f, 20f)))
        assertEquals(0, entryAt(bounds, Offset(50f, 100f)))
        assertEquals(1, entryAt(bounds, Offset(150f, 100f)))
    }

    @Test
    fun betweenEntriesAndOffTheMenuIsNone() {
        assertNull(entryAt(bounds, Offset(105f, 100f)))
        assertNull(entryAt(bounds, Offset(150f, 300f)))
        assertNull("a closed menu has no entries on screen", entryAt(emptyMap(), Offset(50f, 100f)))
    }

    @Test
    fun aPlainTapOpensTheMenuAndLeavesItOpen() {
        assertEquals(SlideEnd.STAY, slideEnd(wasOpen = false, moved = false, onEntry = false))
    }

    @Test
    fun aPlainTapOnTheOpenMenusPillClosesIt() {
        assertEquals(SlideEnd.CLOSE, slideEnd(wasOpen = true, moved = false, onEntry = false))
    }

    @Test
    fun liftingOverAnEntryOpensIt() {
        assertEquals(SlideEnd.OPEN_ENTRY, slideEnd(wasOpen = false, moved = true, onEntry = true))
        assertEquals(SlideEnd.OPEN_ENTRY, slideEnd(wasOpen = true, moved = true, onEntry = true))
    }

    @Test
    fun slidingAwayAndLiftingOverNothingLeavesTheMenuAsItIs() {
        assertEquals(SlideEnd.STAY, slideEnd(wasOpen = false, moved = true, onEntry = false))
        assertEquals(SlideEnd.STAY, slideEnd(wasOpen = true, moved = true, onEntry = false))
    }
}
