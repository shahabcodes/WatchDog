package com.shahaabapps.watchdog.feature.settings

import com.shahaabapps.core.ui.components.Changelog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ChangelogNamesTest {

    @Test fun theParentAppTakesItsNewName() {
        assertEquals(
            "Places, rules and screen time load reliably when Okiddo starts",
            withCurrentAppNames("Places, rules and screen time load reliably when Watch Dog starts"),
        )
        assertEquals("Okiddo: a new Home", withCurrentAppNames("Watch Dog: a new Home"))
    }

    @Test fun theChildAppTakesItsNewName() {
        assertEquals(
            "Your child can add restrictions in Okiddo Kids; only a parent can remove them",
            withCurrentAppNames("Your child can add restrictions in Shield; only a parent can remove them"),
        )
        assertEquals("Okiddo Kids follows dark mode", withCurrentAppNames("Shield follows dark mode"))
        assertEquals("the code from Okiddo Kids.", withCurrentAppNames("the code from Shield."))
    }

    @Test fun bothNamesInOneLine() {
        assertEquals("Okiddo and Okiddo Kids pair faster", withCurrentAppNames("Watch Dog and Shield pair faster"))
    }

    @Test fun owningFormHasOneS() {
        assertEquals("Okiddo Kids' Home is new", withCurrentAppNames("Shield's Home is new"))
        assertEquals("Okiddo's Home is new", withCurrentAppNames("Watch Dog's Home is new"))
    }

    @Test fun otherWordsAreLeftAlone() {
        listOf(
            "Children are shielded from new apps",
            "A shield icon marks protected apps",
            "Shielded and Shields are other words",
            "The watch dog barks",
            "Watch Dogs is a game",
            "WatchDog",
        ).forEach { assertEquals(it, withCurrentAppNames(it)) }
    }

    @Test fun newNamesAreNotChangedAgain() {
        val line = "Okiddo Kids has a Menu; Okiddo has one too"
        assertEquals(line, withCurrentAppNames(line))
        val once = withCurrentAppNames("Watch Dog and Shield, Shield's Menu")
        assertEquals("Okiddo and Okiddo Kids, Okiddo Kids' Menu", once)
        assertEquals(once, withCurrentAppNames(once))
    }

    @Test fun noLineOfTheHistoryShowsAnOldName() {
        Changelog.entries.flatMap { it.highlights }.map(::withCurrentAppNames).forEach { shown ->
            assertFalse(shown, shown.contains("Watch Dog"))
            assertFalse(shown, Regex("""\bShield\b""").containsMatchIn(shown))
            assertFalse(shown, shown.contains("Kids Kids"))
        }
    }
}
