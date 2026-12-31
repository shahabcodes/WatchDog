package com.shahaabapps.watchdog.feature.alerts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArrivalWatchTest {

    private val none = emptyList<Pair<String, String>>()

    @Test
    fun whatWaitsWhenTheAppOpensIsNotNew() {
        val watch = ArrivalWatch()
        assertEquals(none, watch.arrived(mapOf("phone" to listOf("a", "b"))))
        // Reading the same list again tells nothing either.
        assertEquals(none, watch.arrived(mapOf("phone" to listOf("a", "b"))))
    }

    @Test
    fun whatComesInLaterIsNewOnce() {
        val watch = ArrivalWatch()
        watch.arrived(mapOf("phone" to listOf("a")))
        assertEquals(listOf("phone" to "b"), watch.arrived(mapOf("phone" to listOf("b", "a"))))
        assertEquals(none, watch.arrived(mapOf("phone" to listOf("b", "a"))))
    }

    @Test
    fun theFirstAskOfAnEmptyListIsNew() {
        val watch = ArrivalWatch()
        watch.arrived(mapOf("phone" to emptyList()))
        assertEquals(listOf("phone" to "a"), watch.arrived(mapOf("phone" to listOf("a"))))
    }

    @Test
    fun aSourceReadLaterStartsWithNothingNew() {
        val watch = ArrivalWatch()
        watch.arrived(mapOf("phone" to listOf("a")))
        // The tablet's asks are read after the phone's: what it holds was waiting already.
        assertEquals(none, watch.arrived(mapOf("phone" to listOf("a"), "tablet" to listOf("x"))))
        assertEquals(
            listOf("tablet" to "y"),
            watch.arrived(mapOf("phone" to listOf("a"), "tablet" to listOf("y", "x"))),
        )
    }

    @Test
    fun anAnswerTakenBackIsNotNew() {
        val watch = ArrivalWatch()
        watch.arrived(mapOf("phone" to emptyList()))
        watch.arrived(mapOf("phone" to listOf("a")))
        // Answered, so it left the list; Undo brings it back.
        watch.arrived(mapOf("phone" to emptyList()))
        assertEquals(none, watch.arrived(mapOf("phone" to listOf("a"))))
    }

    @Test
    fun theSameIdOnTwoSourcesIsTwoThings() {
        val watch = ArrivalWatch()
        watch.arrived(mapOf("phone" to emptyList(), "tablet" to emptyList()))
        assertEquals(listOf("phone" to "a"), watch.arrived(mapOf("phone" to listOf("a"), "tablet" to emptyList())))
        assertEquals(listOf("tablet" to "a"), watch.arrived(mapOf("phone" to listOf("a"), "tablet" to listOf("a"))))
    }

    @Test
    fun severalArriveInTheOrderGiven() {
        val watch = ArrivalWatch()
        watch.arrived(mapOf("phone" to emptyList()))
        assertEquals(listOf("phone" to "b", "phone" to "a"), watch.arrived(mapOf("phone" to listOf("b", "a"))))
    }

    @Test
    fun noBannerOnTheInbox() {
        assertFalse(bannerShows(askId = "a", onInbox = true, askOnScreen = null))
        assertFalse(bannerShows(askId = null, onInbox = true, askOnScreen = null))
    }

    @Test
    fun noBannerForTheAskWhosePageIsOpen() {
        assertFalse(bannerShows(askId = "a", onInbox = false, askOnScreen = "a"))
        // Another ask, and an alert, still show over it.
        assertTrue(bannerShows(askId = "b", onInbox = false, askOnScreen = "a"))
        assertTrue(bannerShows(askId = null, onInbox = false, askOnScreen = "a"))
    }

    @Test
    fun aBannerOnEveryOtherPage() {
        assertTrue(bannerShows(askId = "a", onInbox = false, askOnScreen = null))
        assertTrue(bannerShows(askId = null, onInbox = false, askOnScreen = null))
    }

    @Test
    fun noBannerOverThePageItWouldOpen() {
        // An arrival at a place opens the Map on that device; a protection notice the device's own page.
        assertTrue(onItsPage(ArrivalOpens.MAP, phoneId = "phone", childPage = null, mapOf = "phone"))
        assertFalse(onItsPage(ArrivalOpens.MAP, phoneId = "phone", childPage = "phone", mapOf = "tablet"))
        assertFalse(onItsPage(ArrivalOpens.MAP, phoneId = "phone", childPage = null, mapOf = null))
        assertTrue(onItsPage(ArrivalOpens.CHILD, phoneId = "phone", childPage = "phone", mapOf = null))
        assertFalse(onItsPage(ArrivalOpens.CHILD, phoneId = "phone", childPage = "tablet", mapOf = "phone"))
        // An ask and what the Inbox lists go by their own rules.
        assertFalse(onItsPage(ArrivalOpens.ASK, phoneId = "phone", childPage = "phone", mapOf = "phone"))
        assertFalse(onItsPage(ArrivalOpens.INBOX, phoneId = "phone", childPage = "phone", mapOf = "phone"))
        assertFalse(onItsPage(ArrivalOpens.APP, phoneId = "phone", childPage = "phone", mapOf = "phone"))
        assertFalse(bannerShows(askId = null, onInbox = false, askOnScreen = null, itsPageOpen = true, urgent = false))
        assertTrue(bannerShows(askId = null, onInbox = false, askOnScreen = null, itsPageOpen = false, urgent = false))
    }

    @Test
    fun theOtherKindsKeepTheRulesOfAnAlert() {
        // A message, a place, a notice: not on the Inbox, which lists them.
        assertFalse(bannerShows(askId = null, onInbox = true, askOnScreen = null, itsPageOpen = false, urgent = false))
        // Over an ask's page they show; that ask itself does not.
        assertTrue(bannerShows(askId = null, onInbox = false, askOnScreen = "a", itsPageOpen = false, urgent = false))
        assertFalse(bannerShows(askId = "a", onInbox = false, askOnScreen = "a", itsPageOpen = false, urgent = false))
    }

    @Test
    fun aChildAskingForHelpShowsOverAnyPage() {
        assertTrue(bannerShows(askId = null, onInbox = true, askOnScreen = null, itsPageOpen = false, urgent = true))
        assertTrue(bannerShows(askId = null, onInbox = false, askOnScreen = null, itsPageOpen = true, urgent = true))
    }

    @Test
    fun aMessageOrAPlaceReadFirstIsNotNewAndTheNextOneIs() {
        val watch = ArrivalWatch()
        assertEquals(none, watch.arrived(mapOf("messages:phone" to listOf("m1"), "places:phone" to listOf("e1"))))
        assertEquals(
            listOf("messages:phone" to "m2", "places:phone" to "e2"),
            watch.arrived(mapOf("messages:phone" to listOf("m2", "m1"), "places:phone" to listOf("e2", "e1"))),
        )
    }

    @Test
    fun whatIsOldInAListReadAgainDidNotJustArrive() {
        val since = 1_000_000_000L
        assertTrue(happenedLately(atMillis = since + 1, sinceMillis = since))
        assertTrue(happenedLately(atMillis = since, sinceMillis = since))
        // The child's clock may be a few minutes behind.
        assertTrue(happenedLately(atMillis = since - ARRIVAL_SLACK_MS, sinceMillis = since))
        assertFalse(happenedLately(atMillis = since - ARRIVAL_SLACK_MS - 1, sinceMillis = since))
        // No time at all is not lately.
        assertFalse(happenedLately(atMillis = 0L, sinceMillis = since))
    }

    @Test
    fun aProtectionOffWhenTheAppOpensIsNotNew() {
        val watch = ArrivalWatch()
        val returns = Returns()
        assertEquals(none, watch.arrived(mapOf("phone" to returns.ids("phone", listOf("USB")))))
        assertEquals(none, watch.arrived(mapOf("phone" to returns.ids("phone", listOf("USB")))))
    }

    @Test
    fun aProtectionSwitchedOffLaterIsNewOnce() {
        val watch = ArrivalWatch()
        val returns = Returns()
        watch.arrived(mapOf("phone" to returns.ids("phone", emptyList())))
        assertEquals(listOf("phone" to "USB#0"), watch.arrived(mapOf("phone" to returns.ids("phone", listOf("USB")))))
        assertEquals(none, watch.arrived(mapOf("phone" to returns.ids("phone", listOf("USB")))))
    }

    @Test
    fun aProtectionSwitchedOffAgainIsNewAgain() {
        val watch = ArrivalWatch()
        val returns = Returns()
        watch.arrived(mapOf("phone" to returns.ids("phone", listOf("USB"))))
        // Fixed, then switched off once more: that is told, though it was off when the app opened.
        watch.arrived(mapOf("phone" to returns.ids("phone", emptyList())))
        assertEquals(listOf("phone" to "USB#1"), watch.arrived(mapOf("phone" to returns.ids("phone", listOf("USB")))))
        watch.arrived(mapOf("phone" to returns.ids("phone", emptyList())))
        assertEquals(listOf("phone" to "USB#2"), watch.arrived(mapOf("phone" to returns.ids("phone", listOf("USB")))))
    }

    @Test
    fun oneProtectionComingBackDoesNotRenameAnother() {
        val returns = Returns()
        assertEquals(listOf("USB#0", "CLOCK#0"), returns.ids("phone", listOf("USB", "CLOCK")))
        assertEquals(listOf("CLOCK#0"), returns.ids("phone", listOf("CLOCK")))
        assertEquals(listOf("USB#1", "CLOCK#0"), returns.ids("phone", listOf("USB", "CLOCK")))
        // Another device counts by itself.
        assertEquals(listOf("USB#0"), returns.ids("tablet", listOf("USB")))
    }
}
