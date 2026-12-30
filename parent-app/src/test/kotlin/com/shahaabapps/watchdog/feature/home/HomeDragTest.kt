package com.shahaabapps.watchdog.feature.home

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.theme.ChildColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** A quick action carried over Home lands on the child's card it is let go over, and on no one over open ground. */
class HomeDragTest {
    private val leo = Rect(0f, 100f, 200f, 300f)
    private val emma = Rect(220f, 100f, 420f, 300f)
    private val cards = mapOf("leo" to leo, "emma" to emma)
    private val give = QuickAction(HomeSheet.GIVE, "Give time", OkIcons.Clock, ChildColor.BLUE)

    @Test
    fun insideACardIsThatCard() {
        assertEquals("leo", dropTarget(Offset(50f, 200f), cards, reach = 20f))
        assertEquals("emma", dropTarget(Offset(400f, 290f), cards, reach = 20f))
    }

    @Test
    fun justOutsideACardStillLandsOnIt() {
        assertEquals("leo", dropTarget(Offset(100f, 315f), cards, reach = 20f))
        // Between two cards the nearer one wins.
        assertEquals("leo", dropTarget(Offset(205f, 200f), cards, reach = 20f))
        assertEquals("emma", dropTarget(Offset(215f, 200f), cards, reach = 20f))
    }

    @Test
    fun openGroundIsNoOne() {
        assertNull(dropTarget(Offset(100f, 400f), cards, reach = 20f))
        assertNull(dropTarget(Offset(100f, 200f), emptyMap(), reach = 20f))
    }

    @Test
    fun aCardScrolledOutOfSightIsNotATarget() {
        val hidden = mapOf("leo" to Rect(0f, 0f, 200f, 0f))
        assertNull(dropTarget(Offset(100f, 5f), hidden, reach = 20f))
    }

    @Test
    fun theDistanceIsToTheNearestEdge() {
        assertEquals(0f, distanceTo(leo, Offset(10f, 110f)), 0f)
        assertEquals(15f, distanceTo(leo, Offset(100f, 315f)), 0f)
        // Off a corner: 3 across and 4 down is 5 away.
        assertEquals(5f, distanceTo(leo, Offset(203f, 304f)), 0.001f)
    }

    @Test
    fun heldStillAndLetGoItLandsOnNoOne() {
        val drag = ActionDrag()
        drag.place("leo", leo)
        // Picked up right over a card, and not carried anywhere.
        drag.lift(give, Offset(100f, 290f))
        drag.carry(Offset(1f, 1f), reach = 20f, from = 16f)
        assertNull(drag.over)
        assertNull(drag.drop())
        assertNull(drag.held)
    }

    @Test
    fun carriedToACardItLandsOnThatChild() {
        val drag = ActionDrag()
        drag.place("leo", leo)
        drag.place("emma", emma)
        drag.lift(give, Offset(300f, 500f))
        drag.carry(Offset(0f, -150f), reach = 20f, from = 16f)
        assertNull(drag.over)
        drag.carry(Offset(0f, -100f), reach = 20f, from = 16f)
        assertEquals("emma", drag.over)
        assertEquals(give, drag.held)
        assertEquals("emma", drag.drop())
        // Let go: nothing is held and no card is aimed at.
        assertNull(drag.held)
        assertNull(drag.over)
    }

    @Test
    fun aCardThatGoesAwayIsNoLongerATarget() {
        val drag = ActionDrag()
        drag.place("leo", leo)
        drag.lift(give, Offset(100f, 500f))
        drag.carry(Offset(0f, -300f), reach = 20f, from = 16f)
        assertEquals("leo", drag.over)
        drag.forget("leo")
        assertNull(drag.over)
        assertNull(drag.drop())
    }

    @Test
    fun cancellingDropsNothing() {
        val drag = ActionDrag()
        drag.place("leo", leo)
        drag.lift(give, Offset(100f, 500f))
        drag.carry(Offset(0f, -300f), reach = 20f, from = 16f)
        drag.cancel()
        assertNull(drag.held)
        assertNull(drag.drop())
    }

    private val home = Offset(60f, 700f)

    @Test
    fun letGoOverOpenGroundItGlidesBackToItsTile() {
        val drag = ActionDrag()
        drag.place("leo", leo)
        drag.lift(give, home)
        drag.carry(Offset(40f, -200f), reach = 20f, from = 16f)
        assertNull(drag.over)
        var heard: String? = "nothing yet"
        drag.release(home) { heard = it }
        val way = drag.landing!!
        assertNull(way.key)
        assertEquals(Offset(100f, 500f), way.from)
        assertEquals(home, way.to)
        // Still held on the way, half way there, then home.
        assertEquals(give, drag.held)
        drag.glide(way, 0.5f)
        assertEquals(Offset(80f, 600f), drag.at)
        drag.glide(way, 1f)
        assertEquals(home, drag.at)
        assertEquals("nothing yet", heard)
        drag.landed(way)
        assertNull(heard)
        assertNull(drag.held)
        assertNull(drag.landing)
    }

    @Test
    fun letGoOnAChildItGoesIntoTheirCardAndOnlyThenIsTold() {
        val drag = ActionDrag()
        drag.place("leo", leo)
        drag.place("emma", emma)
        drag.lift(give, Offset(300f, 500f))
        drag.carry(Offset(0f, -210f), reach = 20f, from = 16f)
        assertEquals("emma", drag.over)
        var heard: String? = null
        drag.release(home) { heard = it }
        val way = drag.landing!!
        assertEquals("emma", way.key)
        // Into the middle of the card, which stays aimed at until it is there.
        assertEquals(emma.center, way.to)
        assertEquals("emma", drag.over)
        assertNull(heard)
        drag.glide(way, 1f)
        assertEquals(emma.center, drag.at)
        drag.landed(way)
        assertEquals("emma", heard)
        assertNull(drag.held)
        assertNull(drag.over)
        assertNull(drag.landing)
    }

    @Test
    fun aLandingIsToldOnce() {
        val drag = ActionDrag()
        drag.place("leo", leo)
        drag.lift(give, Offset(100f, 500f))
        drag.carry(Offset(0f, -300f), reach = 20f, from = 16f)
        var told = 0
        drag.release(home) { told++ }
        val way = drag.landing!!
        drag.landed(way)
        drag.landed(way)
        assertEquals(1, told)
    }

    @Test
    fun pickingUpAgainEndsTheLandingUnderWay() {
        val drag = ActionDrag()
        drag.place("leo", leo)
        drag.lift(give, Offset(100f, 500f))
        drag.carry(Offset(0f, -300f), reach = 20f, from = 16f)
        var told = 0
        drag.release(home) { told++ }
        val old = drag.landing!!
        drag.lift(give, home)
        assertNull(drag.landing)
        // The old landing neither moves what is held now nor opens anything.
        drag.glide(old, 1f)
        assertEquals(home, drag.at)
        drag.landed(old)
        assertEquals(0, told)
        assertEquals(give, drag.held)
    }

    @Test
    fun lettingGoOfNothingLandsNothing() {
        val drag = ActionDrag()
        drag.release(home) { }
        assertNull(drag.landing)
    }
}
