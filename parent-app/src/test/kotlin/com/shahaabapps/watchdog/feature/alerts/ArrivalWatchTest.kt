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
}
