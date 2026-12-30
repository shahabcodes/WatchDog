package com.shahaabapps.watchdog.feature.usage

import com.shahaabapps.watchdog.feature.focus.demoFrame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.BitSet

/** "Show me how" on an app's hours: the bars show what the finger's slide would do, and nothing is kept. */
class HoursDemoTest {

    private val size = 330f to 400f

    /** The finger in the middle of its slide, holding the bars. */
    private val holding = demoFrame(0.5f)

    @Test
    fun theBarsShowTheSlideWhileTheFingerHolds() {
        val closed = BitSet(1440)
        val shown = demoSlide(holding, size, closed)
        assertNotNull(shown)
        assertTrue("a slide over closed hours opens them", shown!!.opens)
        assertTrue(shown.bits.cardinality() > 0)
        assertEquals("the hours being edited are not touched", 0, closed.cardinality())
    }

    @Test
    fun nothingIsShownBeforeTheFingerPressesOrAfterItLetsGo() {
        assertNull(demoSlide(demoFrame(0f), size, BitSet(1440)))
        assertNull(demoSlide(demoFrame(0.95f), size, BitSet(1440)))
    }

    @Test
    fun barsThatHaveNoSizeYetShowNothing() {
        assertNull(demoSlide(holding, 0f to 0f, BitSet(1440)))
    }
}
