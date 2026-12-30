package com.shahaabapps.watchdog.feature.home

import com.shahaabapps.core.firebase.request.givenByParent
import com.shahaabapps.core.model.AppRule
import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.core.model.RequestKind
import com.shahaabapps.core.model.RequestStatus
import com.shahaabapps.core.model.TimeRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class GiveTimeTest {
    @Test
    fun onlyAppsWithATimeADayAreOffered_theOnesThatRanOutFirst() {
        val rules = listOf(
            AppRule(packageName = "a", appLabel = "Maps"),
            AppRule(packageName = "b", appLabel = "YouTube", dailyLimitMinutes = 60),
            AppRule(packageName = "c", appLabel = "Games", dailyLimitMinutes = 30),
            AppRule(packageName = "d", appLabel = "TikTok", dailyLimitMinutes = 30, blocked = true),
        )
        val apps = timeLeft(rules, mapOf("b" to 20, "c" to 45)).apps
        assertEquals(listOf(TimedApp("c", "Games", 0), TimedApp("b", "YouTube", 40)), apps)
    }

    @Test
    fun theButtonSaysExactlyWhatItWillDo() {
        assertEquals("Give Leo 15 min", giveLabel("Leo", 15))
        assertEquals("Give both 1 hour", giveLabel("both", 60))
        assertEquals("Give Leo 30 min on the Pixel 7a", giveLabel("Leo", 30, "Pixel 7a"))
        assertEquals("Time is up", leftLine(TimedApp("c", "Games", 0)))
        assertEquals("40m left", leftLine(TimedApp("b", "YouTube", 40)))
    }

    @Test
    fun timeGivenIsNotSaidToBeAsked() {
        val given = TimeRequest(
            kind = RequestKind.MORE_TIME, appLabel = "YouTube", minutes = 15,
            status = RequestStatus.APPROVED, createdAtMillis = 5, respondedAtMillis = 5,
        )
        assertTrue(given.givenByParent)
        assertEquals("got 15 more minutes of YouTube", askSentence(given))
        val asked = given.copy(respondedAtMillis = 9)
        assertFalse(asked.givenByParent)
        assertEquals("asked for 15 more minutes of YouTube", askSentence(asked))
    }

    @Test
    fun closeAppsEndsAfterTheChosenTime_orAtSevenTheNextMorning() {
        val evening = ZonedDateTime.of(2026, 3, 2, 20, 15, 0, 0, ZoneId.of("UTC"))
        assertEquals(evening.plusMinutes(30).toInstant().toEpochMilli(), closeUntil(CloseFor.HALF_HOUR, evening))
        assertEquals(evening.plusHours(2).toInstant().toEpochMilli(), closeUntil(CloseFor.TWO_HOURS, evening))
        val nextMorning = ZonedDateTime.of(2026, 3, 3, 7, 0, 0, 0, ZoneId.of("UTC"))
        assertEquals(nextMorning.toInstant().toEpochMilli(), closeUntil(CloseFor.MORNING, evening))
        // Before seven, "until morning" is this morning.
        val early = ZonedDateTime.of(2026, 3, 3, 5, 0, 0, 0, ZoneId.of("UTC"))
        assertEquals(nextMorning.toInstant().toEpochMilli(), closeUntil(CloseFor.MORNING, early))
    }

    @Test
    fun theCloseButtonSaysWho() {
        assertEquals("Close Leo's apps", closeLabel("Leo", one = true))
        assertEquals("Close the apps for both", closeLabel("both", one = false))
        assertEquals("Close the apps for everyone", closeLabel("everyone", one = false))
    }

    @Test
    fun theOpenButtonSaysWho() {
        assertEquals("Open Leo's apps", openLabel("Leo", one = true))
        assertEquals("Open the apps for both", openLabel("both", one = false))
        assertEquals("Open the apps for everyone", openLabel("everyone", one = false))
    }

    @Test
    fun closedAppsShowOnTheCardUntilTheyOpenAgain() {
        val now = ZonedDateTime.of(2026, 3, 2, 20, 15, 0, 0, ZoneId.of("UTC"))
        val until = now.plusMinutes(45).toInstant().toEpochMilli()
        val closed = focusNow(FocusSettings(closedUntilMillis = until), "UTC", now)
        assertEquals(FocusNow(FocusKind.CLOSED, 21 * 60), closed)
        assertNull(focusNow(FocusSettings(closedUntilMillis = until), "UTC", now.plusHours(1)))
    }

    private val bedtime = FocusNow(FocusKind.BEDTIME, 7 * 60)
    private fun asleepOn(vararg phones: DeviceLive, stayUp: Set<String>? = emptySet()) =
        homeLive("p1", phones.toList(), emptyList(), emptyList(), stayUp)

    @Test
    fun oneMoreHourIsOfferedOnlyForDevicesInBedtime() {
        val inBed = DeviceLive("p1", "Phone", focus = bedtime)
        val awake = DeviceLive("p2", "Tablet")
        val atSchool = DeviceLive("p3", "Laptop", focus = FocusNow(FocusKind.SCHOOL, 15 * 60))
        assertEquals(listOf("p1"), asleepPhones(asleepOn(inBed, awake, atSchool)))
        assertEquals(emptyList<String>(), asleepPhones(asleepOn(awake, atSchool)))
        // "Close apps" is not lifted by a bedtime hour, so it is not offered for a closed device.
        val closed = DeviceLive("p1", "Phone", focus = FocusNow(FocusKind.CLOSED, 21 * 60))
        assertEquals(emptyList<String>(), asleepPhones(asleepOn(closed)))
    }

    @Test
    fun oneMoreHourIsNotOfferedBeforeItIsKnown_norTwice() {
        val inBed = DeviceLive("p1", "Phone", focus = bedtime)
        // The child's asks have not been read: nothing is offered yet.
        assertEquals(emptyList<String>(), asleepPhones(asleepOn(inBed, stayUp = null)))
        assertEquals(emptyList<String>(), asleepPhones(null))
        // Already open for a while: the sheet goes back to offering to close them.
        assertEquals(emptyList<String>(), asleepPhones(asleepOn(inBed, stayUp = setOf("p1"))))
        // Opened on the tablet only: the phone can still get its hour.
        assertEquals(listOf("p1"), asleepPhones(asleepOn(inBed, stayUp = setOf("p2"))))
    }

    @Test
    fun duringAGivenHourTheCardSaysWhereTheyAreAndTheTimeLeftNotBedtime() {
        val kid = HomeKid("leo", "Leo", "p1", listOf(HomePhone("p1", "")))
        val inBed = DeviceLive("p1", "", focus = bedtime, leftMinutes = 40, hasLimits = true)
        // No hour given: the card says Bedtime and until when.
        val asleep = childCardText(kid, asleepOn(inBed))
        assertEquals("Bedtime", asleep.second)
        assertEquals(true, asleep.asleep)
        // The hour is running: bedtime is not on, so the card is the day's card again.
        val open = asleepOn(inBed, stayUp = setOf("p1"))
        assertNull(open.focus)
        val card = childCardText(kid, open)
        assertEquals("Finding…", card.second)
        assertEquals("40m left", card.third)
        assertEquals(false, card.asleep)
        // Not known yet whether an hour was given: it still says Bedtime, never "open".
        assertEquals("Bedtime", childCardText(kid, asleepOn(inBed, stayUp = null)).second)
    }

    @Test
    fun aGivenHourLiftsBedtimeOnly_andOnlyOnTheDeviceItWasGivenTo() {
        val closed = FocusNow(FocusKind.CLOSED, 21 * 60)
        val school = FocusNow(FocusKind.SCHOOL, 15 * 60)
        assertNull(shownFocus(bedtime, opened = true))
        assertEquals(bedtime, shownFocus(bedtime, opened = false))
        // "Close apps" and school are not what the hour opens: they keep showing.
        assertEquals(closed, shownFocus(closed, opened = true))
        assertEquals(school, shownFocus(school, opened = true))
        assertNull(shownFocus(null, opened = true))
        // The tablet got the hour, the phone did not: the child's card still says Bedtime.
        val phone = DeviceLive("p1", "Phone", focus = bedtime)
        val tablet = DeviceLive("p2", "Tablet", focus = bedtime)
        assertEquals(bedtime, asleepOn(phone, tablet, stayUp = setOf("p2")).focus)
        assertNull(asleepOn(phone, tablet, stayUp = setOf("p1", "p2")).focus)
        // A device closed by a parent shows through another device's given hour.
        val shut = DeviceLive("p2", "Tablet", focus = closed)
        assertEquals(closed, asleepOn(phone, shut, stayUp = setOf("p1")).focus)
    }

    @Test
    fun aBedtimeHourIsSaidInItsOwnWords() {
        val given = TimeRequest(
            kind = RequestKind.EXTEND_BEDTIME, minutes = 60,
            status = RequestStatus.APPROVED, createdAtMillis = 5, respondedAtMillis = 5,
        )
        assertEquals("got 60 more minutes at bedtime", askSentence(given))
        assertEquals("asked to stay up 60 more minutes", askSentence(given.copy(respondedAtMillis = 9)))
        val kids = listOf("leo" to "Leo", "emma" to "Emma").map { (key, name) ->
            HomeKid(key, name, "p-$key", listOf(HomePhone("p-$key", "")))
        }
        assertEquals("Leo's apps are open for one more hour", bedtimeHourText(true, setOf("leo"), kids))
        assertEquals("Apps are open for one more hour", bedtimeHourText(true, setOf("leo", "emma"), kids))
        assertEquals("That didn't go through. Try again.", bedtimeHourText(false, setOf("leo"), kids))
    }

    @Test
    fun closingAppsSaysWhoAndHowLong() {
        val kids = listOf("leo" to "Leo", "emma" to "Emma").map { (key, name) ->
            HomeKid(key, name, "p-$key", listOf(HomePhone("p-$key", "")))
        }
        assertEquals("Leo's apps are closed for 1 hour", closedText(setOf("leo"), kids, CloseFor.HOUR))
        assertEquals("Leo's apps are closed until morning", closedText(setOf("leo"), kids, CloseFor.MORNING))
        assertEquals("Apps are closed for both for 30 min", closedText(setOf("leo", "emma"), kids, CloseFor.HALF_HOUR))
        assertEquals("Apps are closed for both until morning", closedText(setOf("leo", "emma"), kids, CloseFor.MORNING))
    }

    @Test
    fun giveTimeOpensOnTheChildWhoIsAsking_withWhatTheyAskedFor() {
        val kids = listOf("leo" to "Leo", "emma" to "Emma").map { (key, name) ->
            HomeKid(key, name, "p-$key", listOf(HomePhone("p-$key", "")))
        }
        assertNull(giveStart(kids, emptyMap()))
        val ask = TimeRequest(id = "r1", kind = RequestKind.MORE_TIME, appPackage = "yt", minutes = 30, createdAtMillis = 9)
        val live = mapOf("emma" to HomeLive(asks = listOf(ask)))
        assertEquals(GiveStart("emma", 30, "yt"), giveStart(kids, live))
        // A length the sheet does not offer starts on the shortest one.
        val odd = mapOf("emma" to HomeLive(asks = listOf(ask.copy(minutes = 90))))
        assertEquals(GiveStart("emma", 15, "yt"), giveStart(kids, odd))
    }
}
