package com.shahaabapps.watchdog.ui.shell

import com.shahaabapps.core.ui.components.GrownUpCharacter
import com.shahaabapps.watchdog.feature.dashboard.FamilyParent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class ManageChildrenTextTest {
    private val now = 1_700_000_000_000L
    private val min = 60_000L

    @Test fun onlineWithinFiveMinutes() {
        assertTrue(deviceOnline(now - 4 * min, now))
        assertTrue(deviceOnline(now, now))
        assertFalse(deviceOnline(now - 5 * min, now))
        assertFalse(deviceOnline(now - 60 * min, now))
    }

    private val me = FamilyParent("me", "me@example.com", me = true, phones = listOf("leo", "emma"))
    private val other = FamilyParent("a", "a@example.com", me = false, phones = listOf("leo"))
    private val names = mapOf("leo" to "Leo", "emma" to "Emma")

    @Test fun aChildsParentsAreNamedOnlyOnceRead() {
        assertEquals("You and a@example.com", childParentsLine(listOf(me, other), "leo", "Leo"))
        assertEquals("Only you", childParentsLine(listOf(me, other), "emma", "Emma"))
        assertEquals("Who else looks after Leo", childParentsLine(listOf(me.copy(phones = emptyList())), "leo", "Leo"))
    }

    @Test fun theFootNamesWhoLooksAfterWhomOnlyWhenItIsTrueForAll() {
        val both = other.copy(phones = listOf("emma", "leo"))
        assertEquals(
            "You and a@example.com look after Leo and Emma. Tap a child to open their page.",
            familyFootLine(listOf(me, both), listOf("leo", "emma"), names::get),
        )
        assertEquals("Tap a child to open their page.", familyFootLine(listOf(me, other), listOf("leo", "emma"), names::get))
        assertEquals("Tap a child to open their page.", familyFootLine(emptyList(), listOf("leo"), names::get))
    }

    @Test fun aParentBeingRemovedSaysSo() {
        val lines = parentLines(listOf(me, other), names::get, open = {}, leaving = listOf("a@example.com"))
        assertEquals(listOf("", "Leaving"), lines.map { it.line })
        assertEquals("Parent of Leo", parentLines(listOf(other), names::get, open = {}).single().line)
    }

    @Test fun neverSeenIsOffline() {
        assertFalse(deviceOnline(0, now))
    }

    @Test fun restoreTitles() {
        assertEquals("Phone restored", restoreDoneTitle(0))
        assertEquals("Restore waiting", restoreDoneTitle(30))
    }

    @Test fun restoreMessageNamesTheWait() {
        assertTrue(restoreDoneMessage(30).startsWith("Another parent also supervises this child, so the restore waits about 30 minutes "))
        assertTrue(restoreDoneMessage(0).startsWith("The reinstalled phone is becoming this child again"))
    }

    private fun day(year: Int, month: Int, dayOfMonth: Int): Long =
        LocalDate.of(year, month, dayOfMonth).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    @Test fun ageIsWholeYearsAndTurnsOnTheBirthday() {
        val born = day(2014, 3, 9)
        assertEquals(11, ageInYears(born, day(2026, 3, 8), ZoneOffset.UTC))
        assertEquals(12, ageInYears(born, day(2026, 3, 9), ZoneOffset.UTC))
        assertEquals(12, ageInYears(born, day(2026, 12, 29), ZoneOffset.UTC))
        assertEquals(0, ageInYears(born, born, ZoneOffset.UTC))
    }

    @Test fun noAgeWithoutARealDateOfBirth() {
        assertNull(ageInYears(null, now, ZoneOffset.UTC))
        // Born tomorrow, or two hundred years ago: a mistyped date, not an age.
        assertNull(ageInYears(day(2030, 1, 1), day(2026, 12, 29), ZoneOffset.UTC))
        assertNull(ageInYears(day(1800, 1, 1), day(2026, 12, 29), ZoneOffset.UTC))
    }

    @Test fun childTitleIsTheNameAloneWithoutAnAge() {
        assertEquals("Leo", childHeadTitle("Leo", null))
        assertEquals("Leo, 12", childHeadTitle("Leo", 12))
    }

    @Test fun aParentKeepsTheirCharacter() {
        val alone = parentCharacters(listOf("uid-nadia"))
        val together = parentCharacters(listOf("uid-nadia", "uid-adam", "uid-grandpa"))
        // You are first in the list: who else is read later never changes how you are drawn.
        assertEquals(alone.first(), together.first())
        assertEquals(together, parentCharacters(listOf("uid-nadia", "uid-adam", "uid-grandpa")))
    }

    @Test fun upToThreeParentsAreToldApart() {
        assertEquals(GrownUpCharacter.entries.toSet(), parentCharacters(listOf("a", "b", "c")).toSet())
        assertEquals(2, parentCharacters(listOf("same", "same")).toSet().size)
        // More parents than characters: everyone is still drawn.
        assertEquals(5, parentCharacters(listOf("a", "b", "c", "d", "e")).size)
        assertTrue(parentCharacters(emptyList()).isEmpty())
    }
}
