package com.shahaabapps.shield.enforcement

import com.shahaabapps.core.model.AppRule
import com.shahaabapps.core.model.BlockAttemptReason
import com.shahaabapps.core.model.RequestKind
import com.shahaabapps.core.model.RequestStatus
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.core.model.TimeWindow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class RuleEvaluatorTest {

    private val pkg = "com.example.game"

    /** Monday 7 December 2026 (plus [dayOffset] days) at [hour]:[minute]. */
    private fun at(hour: Int, minute: Int = 0, dayOffset: Int = 0): Calendar =
        Calendar.getInstance().apply {
            clear()
            set(2026, Calendar.DECEMBER, 7 + dayOffset, hour, minute)
        }

    @Test
    fun `the test calendar starts on a Monday`() {
        assertEquals(Calendar.MONDAY, at(12).get(Calendar.DAY_OF_WEEK))
    }

    @Test
    fun `no rule allows the app`() {
        val d = RuleEvaluator.evaluate(null, 999, at(12))
        assertFalse(d.block)
        assertNull(d.reason)
    }

    @Test
    fun `a hard block blocks`() {
        val d = RuleEvaluator.evaluate(AppRule(packageName = pkg, blocked = true), 0, at(12))
        assertTrue(d.block)
        assertEquals(BlockAttemptReason.BLOCKED, d.kind)
    }

    @Test
    fun `a daily limit blocks once reached`() {
        val rule = AppRule(packageName = pkg, dailyLimitMinutes = 60)
        assertFalse(RuleEvaluator.evaluate(rule, 59, at(12)).block)
        val reached = RuleEvaluator.evaluate(rule, 60, at(12))
        assertTrue(reached.block)
        assertEquals("Daily time limit reached", reached.reason)
        assertEquals(BlockAttemptReason.LIMIT, reached.kind)
    }

    @Test
    fun `a zero limit blocks straight away`() {
        assertTrue(RuleEvaluator.evaluate(AppRule(packageName = pkg, dailyLimitMinutes = 0), 0, at(12)).block)
    }

    @Test
    fun `allowed hours block outside them`() {
        val rule = AppRule(packageName = pkg, schedule = listOf(TimeWindow(16 * 60, 18 * 60)))
        assertFalse(RuleEvaluator.evaluate(rule, 0, at(17)).block)
        val outside = RuleEvaluator.evaluate(rule, 0, at(18))
        assertTrue(outside.block)
        assertEquals("Outside allowed hours", outside.reason)
        assertEquals(BlockAttemptReason.HOURS, outside.kind)
    }

    @Test
    fun `blocked hours block inside them`() {
        val rule = AppRule(packageName = pkg, schedule = listOf(TimeWindow(16 * 60, 18 * 60)), scheduleBlocks = true)
        val inside = RuleEvaluator.evaluate(rule, 0, at(16, 30))
        assertTrue(inside.block)
        assertEquals("Blocked at this time", inside.reason)
        assertFalse(RuleEvaluator.evaluate(rule, 0, at(19)).block)
    }

    @Test
    fun `allowed hours only apply on their days`() {
        // Weekends only: a Monday afternoon is outside them.
        val rule = AppRule(packageName = pkg, schedule = listOf(TimeWindow(0, 1440, setOf(6, 7))))
        assertTrue(RuleEvaluator.evaluate(rule, 0, at(15)).block)
        assertFalse(RuleEvaluator.evaluate(rule, 0, at(15, dayOffset = 5)).block) // Saturday
    }

    @Test
    fun `an overnight blocked window covers both sides of midnight`() {
        val night = AppRule(packageName = pkg, schedule = listOf(TimeWindow(22 * 60, 7 * 60)), scheduleBlocks = true)
        assertTrue(RuleEvaluator.evaluate(night, 0, at(23)).block)
        assertTrue(RuleEvaluator.evaluate(night, 0, at(6, 59, dayOffset = 1)).block)
        assertFalse(RuleEvaluator.evaluate(night, 0, at(7, dayOffset = 1)).block)
        assertFalse(RuleEvaluator.evaluate(night, 0, at(21, 59)).block)
    }

    @Test
    fun `an overnight window's early hours belong to the day it started`() {
        // School nights Sunday to Thursday: Friday night is free, Saturday morning too.
        val schoolNights = TimeWindow(21 * 60, 6 * 60, setOf(7, 1, 2, 3, 4))
        val rule = AppRule(packageName = pkg, schedule = listOf(schoolNights), scheduleBlocks = true)
        assertTrue(RuleEvaluator.evaluate(rule, 0, at(5)).block) // Monday 05:00, from Sunday night
        assertTrue(RuleEvaluator.evaluate(rule, 0, at(5, dayOffset = 4)).block) // Friday 05:00, from Thursday night
        assertFalse(RuleEvaluator.evaluate(rule, 0, at(22, dayOffset = 4)).block) // Friday 22:00
        assertFalse(RuleEvaluator.evaluate(rule, 0, at(5, dayOffset = 5)).block) // Saturday 05:00
    }

    @Test
    fun `a hard block is reported before hours or limits`() {
        val rule = AppRule(
            packageName = pkg,
            blocked = true,
            dailyLimitMinutes = 10,
            schedule = listOf(TimeWindow(0, 60)),
        )
        assertEquals(BlockAttemptReason.BLOCKED, RuleEvaluator.evaluate(rule, 100, at(12)).kind)
    }

    @Test
    fun `an approved unlock lets a blocked app through until it ends`() {
        val rule = AppRule(packageName = pkg, blocked = true, updatedAtMillis = 1_000)
        val approvedAt = 5_000L
        val grants = GrantWindows.from(
            listOf(
                TimeRequest(
                    kind = RequestKind.UNLOCK_APP,
                    appPackage = pkg,
                    status = RequestStatus.APPROVED,
                    createdAtMillis = 4_000,
                    respondedAtMillis = approvedAt,
                    minutes = 30,
                ),
            ),
        )
        // The rule alone blocks; the grant lifts it for its window.
        assertTrue(RuleEvaluator.evaluate(rule, 0, at(12)).block)
        assertTrue(grants.appAllowed(pkg, approvedAt + 29 * 60_000L, rule.updatedAtMillis))
        assertFalse(grants.appAllowed(pkg, approvedAt + 30 * 60_000L, rule.updatedAtMillis))
    }

    @Test
    fun `re-blocking after an approval voids it`() {
        val grants = GrantWindows.from(
            listOf(
                TimeRequest(kind = RequestKind.UNLOCK_APP, appPackage = pkg, status = RequestStatus.APPROVED, respondedAtMillis = 5_000),
            ),
        )
        assertTrue(grants.appAllowed(pkg, 6_000, ruleUpdatedAt = 5_000))
        assertFalse(grants.appAllowed(pkg, 6_000, ruleUpdatedAt = 5_001))
    }

    @Test
    fun `only approved asks grant time`() {
        val requests = listOf(RequestStatus.PENDING, RequestStatus.DENIED).map {
            TimeRequest(kind = RequestKind.UNLOCK_APP, appPackage = pkg, status = it, respondedAtMillis = 5_000)
        }
        assertFalse(GrantWindows.from(requests).appAllowed(pkg, 6_000, 0))
    }

    @Test
    fun `a bedtime extension lifts focus windows, not app rules`() {
        val grants = GrantWindows.from(
            listOf(TimeRequest(kind = RequestKind.EXTEND_BEDTIME, status = RequestStatus.APPROVED, respondedAtMillis = 5_000)),
        )
        // Default 15 minutes.
        assertTrue(grants.focusSuppressed(5_000 + 15 * 60_000L - 1))
        assertFalse(grants.focusSuppressed(5_000 + 15 * 60_000L))
        assertFalse(grants.appAllowed(pkg, 6_000, 0))
    }

    @Test
    fun `the parent's chosen end wins over the default window`() {
        val grants = GrantWindows.from(
            listOf(
                TimeRequest(
                    kind = RequestKind.UNLOCK_APP,
                    appPackage = pkg,
                    status = RequestStatus.APPROVED,
                    respondedAtMillis = 5_000,
                    grantUntilMillis = 10_000,
                ),
            ),
        )
        assertTrue(grants.appAllowed(pkg, 9_999, 0))
        assertFalse(grants.appAllowed(pkg, 10_000, 0))
    }
}
