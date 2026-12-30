package com.shahaabapps.shield.feature.ask

import com.shahaabapps.core.model.RequestKind
import com.shahaabapps.core.model.RequestStatus
import com.shahaabapps.core.model.TimeRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AskNewsTest {
    private val minute = 60_000L
    private val hour = 60 * minute
    private val now = 100 * hour

    private fun yes(
        id: String = "a",
        kind: RequestKind = RequestKind.MORE_TIME,
        minutes: Int = 15,
        asked: Long = now - 5 * minute,
        answered: Long = now - minute,
        until: Long = 0L,
        label: String = "YouTube",
    ) = TimeRequest(
        id = id,
        kind = kind,
        appPackage = if (label.isBlank()) "" else "tube",
        appLabel = label,
        minutes = minutes,
        status = RequestStatus.APPROVED,
        createdAtMillis = asked,
        respondedAtMillis = answered,
        grantUntilMillis = until,
    )

    @Test
    fun `the newest yes after the watermark is the one told`() {
        val old = yes(id = "old", answered = now - 30 * minute)
        val new = yes(id = "new", answered = now - minute)
        val no = yes(id = "no", answered = now).copy(status = RequestStatus.DENIED)
        assertEquals("new", newestYes(listOf(old, no, new), seenUntil = now - hour)?.id)
        assertNull(newestYes(listOf(old, no, new), seenUntil = now - minute))
    }

    @Test
    fun `a yes whose time ran out, or an old one, is not news`() {
        assertTrue(yesIsNews(yes(), now, hour))
        assertFalse(yesIsNews(yes(answered = now - 20 * minute), now, hour))
        assertFalse(yesIsNews(yes(answered = now - 2 * hour, until = now + hour), now, hour))
        // A yes that changes a rule for good has no time to run out.
        assertTrue(yesIsNews(yes(kind = RequestKind.LIFT_HOURS, answered = now - 50 * minute), now, hour))
    }

    @Test
    fun `a yes is told with what it gives`() {
        assertEquals("You got 15 min of YouTube", yesTitle(yes()))
        assertEquals("They said yes", yesLine(yes()))
        assertEquals("You got 30 min of YouTube", yesTitle(yes(answered = now, until = now + 30 * minute)))
        assertEquals("You got 15 min", yesTitle(yes(label = "")))
        assertEquals("You can stay up 15 min longer", yesTitle(yes(kind = RequestKind.EXTEND_BEDTIME, label = "")))
    }

    @Test
    fun `time given unasked says who gave it`() {
        val gift = yes(asked = now, answered = now)
        assertTrue(givenUnasked(gift))
        assertFalse(givenUnasked(yes()))
        assertEquals("You got 15 min of YouTube", yesTitle(gift))
        assertEquals("A parent gave you more time", yesLine(gift))
    }

    @Test
    fun `a yes that changes a rule says what was asked`() {
        val lifted = yes(kind = RequestKind.LIFT_HOURS)
        assertEquals("They said yes", yesTitle(lifted))
        assertEquals("Your parent said yes when you asked to use YouTube at any time.", yesLine(lifted))
    }

    @Test
    fun `minutes taken back are told once, by app`() {
        val before = grantEnds(listOf(yes(answered = now - minute, until = now + 30 * minute)))
        val after = grantEnds(listOf(yes(answered = now - minute, until = now + 15 * minute)))
        val cuts = timeCuts(before, after, now)
        assertEquals(listOf(TimeCut("tube", "YouTube", 15)), cuts)
        assertEquals("15 min less of YouTube", lessTitle(cuts.single()))
        // The next read is the same as the last: nothing more to tell.
        assertEquals(emptyList<TimeCut>(), timeCuts(after, after, now))
    }

    @Test
    fun `time cut to nothing counts what was left`() {
        val before = grantEnds(listOf(yes(until = now + 10 * minute)))
        val after = grantEnds(listOf(yes(until = now - 1)))
        assertEquals(listOf(TimeCut("tube", "YouTube", 10)), timeCuts(before, after, now))
    }

    @Test
    fun `more time, time that ran out and asks no longer listed are not a cut`() {
        val before = grantEnds(listOf(yes(until = now + 10 * minute)))
        assertEquals(emptyList<TimeCut>(), timeCuts(before, grantEnds(listOf(yes(until = now + 40 * minute))), now))
        assertEquals(emptyList<TimeCut>(), timeCuts(before, emptyMap(), now))
        val over = grantEnds(listOf(yes(until = now - 10 * minute)))
        assertEquals(emptyList<TimeCut>(), timeCuts(over, grantEnds(listOf(yes(until = now - 20 * minute))), now))
        // One ask was cut, but a newer one gives the app longer than before.
        val both = grantEnds(listOf(yes(until = now + 5 * minute), yes(id = "b", until = now + 40 * minute)))
        assertEquals(emptyList<TimeCut>(), timeCuts(before, both, now))
    }

    @Test
    fun `only approved asks that give one app time have an end`() {
        val asks = listOf(
            yes(id = "app", answered = now, until = 0L),
            yes(id = "all", label = ""),
            yes(id = "rule", kind = RequestKind.SUPERVISED_ACCESS),
            yes(id = "waiting").copy(status = RequestStatus.PENDING),
        )
        assertEquals(mapOf("app" to GrantEnd("tube", "YouTube", now + 15 * minute)), grantEnds(asks))
    }
}
