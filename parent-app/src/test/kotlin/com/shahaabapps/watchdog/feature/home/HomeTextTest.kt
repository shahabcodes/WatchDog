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
        assertEquals("Both are out", headline(listOf(omarOut.copy(name = "Leo"), omarOut.copy(name = "Emma", near = "Main Street"))))
    }

    @Test fun aChildStillLoadingIsLeftOut() {
        assertEquals("Leo is home", headline(listOf(leoHome, Whereabouts("Emma", known = false))))
    }

    @Test fun largerFamilies() {
        assertEquals("1 at home, 2 out", headline(listOf(leoHome, emmaGrandma, omarOut)))
        assertEquals("Everyone is home", headline(List(4) { leoHome }))
        assertEquals("Everyone is out", headline(List(3) { omarOut }))
        assertEquals("Nobody is home yet", headline(listOf(emmaGrandma, omarOut, omarOut)))
        assertEquals("Emma is at Grandma's, the others are home", headline(listOf(leoHome, emmaGrandma, leoHome)))
    }

    @Test fun bedtime() {
        assertEquals("Leo is in bed", headline(listOf(leoHome.copy(inBed = true))))
        assertEquals("Everyone is in bed", headline(List(2) { leoHome.copy(inBed = true) }))
        assertEquals("Both are home", headline(listOf(leoHome.copy(inBed = true), leoHome)))
    }

    @Test fun cardSaysWhatIsOnOrTheTimeLeft() {
        assertEquals(CardLines("Bedtime", "until 7 AM"), cardLines(leoHome, FocusNow(FocusKind.BEDTIME, 7 * 60), 30, true))
        assertEquals(CardLines("School time", "until 2:45 PM"), cardLines(leoHome, FocusNow(FocusKind.SCHOOL, 14 * 60 + 45), 30, true))
        assertEquals(CardLines("At home", "1h 45m left"), cardLines(leoHome, null, 105, true))
        assertEquals(CardLines("At Grandma's", "No time left"), cardLines(emmaGrandma, null, 0, true))
        assertEquals(CardLines("Out", "No limits"), cardLines(omarOut, null, 0, false))
    }

    @Test fun cardSaysNothingAboutLimitsBeforeTheyLoad() {
        assertEquals(CardLines("At home", ""), cardLines(leoHome, null, null, null))
    }

    @Test fun clockTimes() {
        assertEquals("12 AM", clock(0))
        assertEquals("12:30 PM", clock(12 * 60 + 30))
        assertEquals("9:05 PM", clock(21 * 60 + 5))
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
        assertEquals("asked for 15 more minutes of YouTube", askSentence(more))
    }

    @Test fun everyRowOfCardsIsFull() {
        assertEquals(CardLayout.WIDE, cardLayout(1))
        assertEquals(CardLayout.TALL, cardLayout(2))
        assertEquals(CardLayout.SLIM, cardLayout(3))
        assertEquals(CardLayout.SMALL, cardLayout(4))
        assertEquals(listOf(listOf(1, 2), listOf(3, 4), listOf(5)), smallCardRows(listOf(1, 2, 3, 4, 5)))
    }

    @Test
    fun aBlockedAttemptBecomesATodayLineWithTheChildsNameAndWhy() {
        val attempt = com.shahaabapps.watchdog.messaging.BellLog.Attempt("phone-1", "com.chrome", "Chrome", "Daily limit reached", 500L, 3)
        val event = attemptEvent("Leo", "leo", attempt)
        assertEquals("Leo tried Chrome, 3 times", event.title)
        assertEquals("Daily limit reached", event.detail)
        assertEquals("phone-1", event.phoneId)
        assertEquals(500L, event.atMillis)
        assertEquals("Chrome", event.triedApp)
    }

    @Test
    fun aSingleAttemptOnAnUnnamedAppStillReads() {
        val attempt = com.shahaabapps.watchdog.messaging.BellLog.Attempt("phone-1", "x", "", "Blocked", 1L, 1)
        val event = attemptEvent("Leo", "leo", attempt)
        assertEquals("Leo: Tried to open a closed app", event.title)
        assertEquals("Blocked", event.detail)
    }
}
