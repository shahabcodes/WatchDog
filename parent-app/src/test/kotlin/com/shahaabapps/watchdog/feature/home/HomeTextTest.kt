package com.shahaabapps.watchdog.feature.home

import com.shahaabapps.core.model.RequestKind
import com.shahaabapps.core.model.TimeRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeTextTest {
    private val leoHome = Whereabouts("Leo", known = true, place = "Home", home = true)
    private val emmaGrandma = Whereabouts("Emma", known = true, place = "Grandma's")
    private val omarOut = Whereabouts("Omar", known = true)

    @Test fun oneChild() {
        assertEquals("Leo is home", headline(listOf(leoHome)))
        assertEquals("Emma is at Grandma's", headline(listOf(emmaGrandma)))
        assertEquals("Omar is out", headline(listOf(omarOut.copy(near = "Main Street"))))
        assertEquals("Omar is out", headline(listOf(omarOut)))
    }

    @Test fun beforeAnyPositionItSaysFindingNotOut() {
        assertEquals("Finding Leo…", headline(listOf(Whereabouts("Leo", known = false))))
        assertEquals("Finding everyone…", headline(List(3) { Whereabouts("Kid $it", known = false) }))
        assertEquals("Finding…", placeLine(Whereabouts("Leo", known = false)))
    }

    @Test fun twoChildrenByName() {
        assertEquals("Leo is home, Emma is at Grandma's", headline(listOf(leoHome, emmaGrandma)))
        assertEquals("Both are home", headline(listOf(leoHome, leoHome.copy(name = "Emma"))))
        assertEquals("Both are at School", headline(List(2) { Whereabouts("Kid $it", known = true, place = "School") }))
    }

    @Test fun twoChildrenOut() {
        assertEquals("Both are out", headline(listOf(omarOut.copy(name = "Leo"), omarOut.copy(name = "Emma", near = "Main Street"))))
    }

    @Test fun twoChildrenOneStillLoadingNamesOnlyTheKnownOne() {
        assertEquals("Leo is home", headline(listOf(leoHome, Whereabouts("Emma", known = false))))
    }

    @Test fun largerFamiliesByCount() {
        assertEquals("1 at home, 2 out", headline(listOf(leoHome, emmaGrandma, omarOut)))
        assertEquals("Everyone is home", headline(List(4) { leoHome }))
        assertEquals("Everyone is out", headline(List(3) { omarOut }))
    }

    @Test fun placeLines() {
        assertEquals("At home", placeLine(leoHome))
        assertEquals("At Grandma's", placeLine(emmaGrandma))
        assertEquals("Near Main Street", placeLine(omarOut.copy(near = "Main Street")))
        assertEquals("Out", placeLine(omarOut))
    }

    @Test fun homeByIconOrName() {
        assertTrue(isHomePlace("Our flat", "home"))
        assertTrue(isHomePlace(" home ", "place"))
        assertEquals(false, isHomePlace("Homework club", "school"))
    }

    @Test fun greetingByHourAndFirstName() {
        assertEquals("Good morning, Nadia", greeting(8, "Nadia Khan"))
        assertEquals("Good afternoon", greeting(13, null))
        assertEquals("Good evening", greeting(22, "  "))
        assertEquals("Good evening, Nadia", greeting(2, "Nadia"))
    }

    @Test fun asks() {
        val more = TimeRequest(kind = RequestKind.MORE_TIME, minutes = 15, appLabel = "YouTube")
        assertEquals("15 more minutes?", askTitle(more))
        assertEquals("Leo, for YouTube", askDetail(more, "Leo"))
        val open = TimeRequest(kind = RequestKind.UNLOCK_APP, appLabel = "Roblox")
        assertEquals("Open Roblox?", askTitle(open))
        assertEquals("Leo", askDetail(open, "Leo"))
    }

    @Test fun everyRowOfCardsIsFull() {
        assertEquals(CardLayout.WIDE, cardLayout(1))
        assertEquals(CardLayout.TALL, cardLayout(2))
        assertEquals(CardLayout.SLIM, cardLayout(3))
        assertEquals(CardLayout.SMALL, cardLayout(4))
        assertEquals(listOf(listOf(1, 2), listOf(3, 4), listOf(5)), smallCardRows(listOf(1, 2, 3, 4, 5)))
    }
}
