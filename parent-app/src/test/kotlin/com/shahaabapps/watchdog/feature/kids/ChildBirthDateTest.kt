package com.shahaabapps.watchdog.feature.kids

import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.firebase.child.ChildRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

class ChildBirthDateTest {

    private fun day(year: Int, month: Int, dayOfMonth: Int): Long =
        LocalDate.of(year, month, dayOfMonth).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    private val now = day(2026, 12, 29)

    /** Records each `setChildDateOfBirth` call as "phone:millis"; phones in [failing] answer with a failure. */
    private class Dates(private val failing: Set<String> = emptySet()) {
        val calls = mutableListOf<String>()
        val repository = Proxy.newProxyInstance(
            ChildRepository::class.java.classLoader,
            arrayOf(ChildRepository::class.java),
        ) { _, method, args ->
            if (method.name != "setChildDateOfBirth") throw UnsupportedOperationException(method.name)
            calls += "${args[0]}:${args[1]}"
            if (args[0] as String in failing) AppResult.Failure(IllegalStateException("refused")) else AppResult.Success(Unit)
        } as ChildRepository
    }

    @Test fun aDateOfBirthIsADayThatGivesAnAge() {
        assertTrue(isBirthDate(day(2014, 3, 9), now, ZoneOffset.UTC))
        assertTrue(isBirthDate(now, now, ZoneOffset.UTC)) // born today
        assertTrue(isBirthDate(day(1960, 1, 1), now, ZoneOffset.UTC)) // before 1970 is a real date
        assertFalse(isBirthDate(day(2026, 12, 30), now, ZoneOffset.UTC)) // tomorrow
        assertFalse(isBirthDate(day(1800, 1, 1), now, ZoneOffset.UTC)) // nobody is that old
    }

    @Test fun aRealDateIsStoredOnEveryDeviceOfTheChild() = runTest {
        val dates = Dates()
        val born = day(2014, 3, 9)
        assertEquals(BirthDateSave.SAVED, saveBirthDate(dates.repository, listOf("p1", "p2", "p1"), born, now, ZoneOffset.UTC))
        assertEquals(listOf("p1:$born", "p2:$born"), dates.calls.sorted())
    }

    @Test fun aDateThatIsNotOneIsRefusedBeforeAnythingIsSent() = runTest {
        val dates = Dates()
        assertEquals(BirthDateSave.NOT_A_DATE, saveBirthDate(dates.repository, listOf("p1"), day(2030, 1, 1), now, ZoneOffset.UTC))
        assertEquals(BirthDateSave.NOT_A_DATE, saveBirthDate(dates.repository, listOf("p1"), day(1800, 1, 1), now, ZoneOffset.UTC))
        assertEquals(BirthDateSave.NOT_A_DATE, saveBirthDate(dates.repository, emptyList(), day(2014, 3, 9), now, ZoneOffset.UTC))
        assertTrue(dates.calls.isEmpty())
    }

    @Test fun clearingTakesTheDateAwayFromEveryDeviceOfTheChild() = runTest {
        val dates = Dates()
        assertEquals(BirthDateSave.SAVED, saveBirthDate(dates.repository, listOf("p1", "p2", "p1"), null, now, ZoneOffset.UTC))
        assertEquals(listOf("p1:null", "p2:null"), dates.calls.sorted())
        // Nobody to clear it for: nothing is sent.
        assertEquals(BirthDateSave.NOT_A_DATE, saveBirthDate(dates.repository, emptyList(), null, now, ZoneOffset.UTC))
        assertEquals(2, dates.calls.size)
    }

    @Test fun aClearThatADeviceRefusesIsReported() = runTest {
        val dates = Dates(failing = setOf("p1"))
        assertEquals(BirthDateSave.FAILED, saveBirthDate(dates.repository, listOf("p1", "p2"), null, now, ZoneOffset.UTC))
    }

    @Test fun aDeviceThatRefusesIsReported() = runTest {
        val dates = Dates(failing = setOf("p2"))
        assertEquals(BirthDateSave.FAILED, saveBirthDate(dates.repository, listOf("p1", "p2"), day(2014, 3, 9), now, ZoneOffset.UTC))
        assertEquals(2, dates.calls.size)
    }

    @Test fun theDateReadsAsTheDayStoredWhereverThePhoneIs() {
        assertEquals("March 9, 2014", birthDateText(day(2014, 3, 9), Locale.US))
    }
}
