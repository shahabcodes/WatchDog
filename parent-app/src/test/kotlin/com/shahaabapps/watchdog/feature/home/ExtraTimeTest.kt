package com.shahaabapps.watchdog.feature.home

import com.shahaabapps.core.model.AppRule
import com.shahaabapps.core.model.RequestKind
import com.shahaabapps.core.model.RequestStatus
import com.shahaabapps.core.model.TimeRequest
import org.junit.Assert.assertEquals
import org.junit.Test

class ExtraTimeTest {
    private val minute = 60_000L
    private val now = 1_000 * minute
    private val rule = AppRule(packageName = "a", dailyLimitMinutes = 60, updatedAtMillis = now - 500 * minute)

    private fun given(minutes: Int, agoMinutes: Int = 0) = TimeRequest(
        id = "g$minutes", kind = RequestKind.MORE_TIME, appPackage = "a", minutes = minutes, status = RequestStatus.APPROVED,
        createdAtMillis = now - agoMinutes * minute, respondedAtMillis = now - agoMinutes * minute,
    )

    @Test
    fun extraTimeShowsOnceTheLimitIsUsedUp_andRunsDown() {
        assertEquals(0, leftToday(rule, 60, emptyList(), now))
        assertEquals(30, leftToday(rule, 60, listOf(given(30)), now))
        assertEquals(20, leftToday(rule, 60, listOf(given(30, agoMinutes = 10)), now))
        assertEquals(0, leftToday(rule, 60, listOf(given(30, agoMinutes = 30)), now))
    }

    @Test
    fun itIsNotAddedOnTopOfWhatIsLeftOfTheLimit() {
        assertEquals(40, leftToday(rule, 20, listOf(given(30)), now))
        assertEquals(30, leftToday(rule, 45, listOf(given(30)), now))
    }

    @Test
    fun aLaterRuleChangeEndsIt() {
        val changed = rule.copy(updatedAtMillis = now - 5 * minute)
        assertEquals(0, leftToday(changed, 60, listOf(given(30, agoMinutes = 10)), now))
    }
}
