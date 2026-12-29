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
    fun closedAppsShowOnTheCardUntilTheyOpenAgain() {
        val now = ZonedDateTime.of(2026, 3, 2, 20, 15, 0, 0, ZoneId.of("UTC"))
        val until = now.plusMinutes(45).toInstant().toEpochMilli()
        val closed = focusNow(FocusSettings(closedUntilMillis = until), "UTC", now)
        assertEquals(FocusNow(FocusKind.CLOSED, 21 * 60), closed)
        assertNull(focusNow(FocusSettings(closedUntilMillis = until), "UTC", now.plusHours(1)))
    }
}
