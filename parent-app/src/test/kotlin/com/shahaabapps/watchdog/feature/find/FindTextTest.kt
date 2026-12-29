package com.shahaabapps.watchdog.feature.find

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FindTextTest {
    private val items = findItems("Leo")

    @Test
    fun nothingTypedFindsNothing() {
        assertTrue(hunt("  ", items).isEmpty())
    }

    @Test
    fun aWordInTheTitleComesFirst() {
        assertEquals("Bedtime", hunt("bed", items).first().title)
        assertEquals("Change password", hunt("password", items).first().title)
    }

    @Test
    fun hiddenWordsFindTheirPage() {
        assertEquals("Bedtime", hunt("sleep", items).first().title)
        assertEquals("Two-step sign-in", hunt("2fa", items).first().title)
    }

    @Test
    fun oneWrongLetterStillFinds() {
        assertEquals("Bedtime", hunt("bedtme", items).first().title)
        assertTrue(near("password", "pasword"))
        assertFalse(near("password", "bedtime"))
    }

    @Test
    fun everyWordMustMatch() {
        assertTrue(hunt("bedtime zebra", items).isEmpty())
    }

    @Test
    fun tellMeWhenIsFiledUnderRulesAndOpensItsPage() {
        val item = items.first { it.title == "Tell me when" }
        assertEquals("Rules", item.detail)
        assertEquals(FindTarget.RulesPage("alerts"), item.target)
        assertEquals("Tell me when", hunt("alerts", items).first().title)
    }

    @Test
    fun arabicIsReadWithoutMarksOrSpellingVariants() {
        assertEquals(plainWords("\u0645\u062f\u0631\u0633\u0647"), plainWords("\u0645\u064E\u062f\u0631\u0633\u0629"))
    }

    @Test
    fun aWordForSomethingDoneAtOnceFindsItsSheet() {
        assertEquals(FindTarget.Do(FindAction.RING), hunt("ring", items).first().target)
        assertEquals("Ring the phone", hunt("ring", items).first().title)
        assertEquals(FindTarget.Do(FindAction.GIVE), hunt("give time", items).first().target)
        assertEquals(FindTarget.Do(FindAction.CLOSE), hunt("close apps", items).first().target)
        assertEquals(FindTarget.Do(FindAction.SCREEN), hunt("see screen", items).first().target)
        assertEquals(FindTarget.Replay, hunt("replay", items).first().target)
    }

    @Test
    fun whatIsDoneAtOnceSaysWhoItIsFor() {
        val give = items.first { it.target == FindTarget.Do(FindAction.GIVE) }
        assertEquals("Give 15 more minutes", give.title)
        assertEquals("To Leo, now", give.detail)
        assertEquals("On Leo's phone", items.first { it.target == FindTarget.Do(FindAction.CLOSE) }.detail)
        assertEquals("Leo's screen", items.first { it.target == FindTarget.Do(FindAction.SCREEN) }.detail)
    }

    @Test
    fun theTilesAreThePrototypesInItsOrder() {
        val tiles = findNow("Leo")
        assertEquals(
            listOf(
                "Give 15 more minutes", "Close all apps now", "Ring the phone", "See the screen now",
                "Where is Leo?", "Replay the day", "Quick setup",
            ),
            tiles.map { it.title },
        )
        assertEquals(
            listOf(FindAction.GIVE, FindAction.CLOSE, FindAction.RING, FindAction.SCREEN),
            tiles.mapNotNull { (it.target as? FindTarget.Do)?.action },
        )
        assertEquals(FindTarget.Replay, tiles.first { it.title == "Replay the day" }.target)
        // Quick setup opens Quick setup itself, from the tile and by its name.
        assertEquals(FindTarget.QuickSetup, tiles.last().target)
        assertEquals(FindTarget.QuickSetup, hunt("quick setup", items).first().target)
    }

    @Test
    fun closedAppsAreOfferedToBeOpenedAgain() {
        val tile = findNow("Leo", closed = true)[1]
        assertEquals("Open the apps again", tile.title)
        assertEquals(FindTarget.Do(FindAction.CLOSE), tile.target)
        assertEquals("Open the apps again", hunt("open apps", findItems("Leo", closed = true)).first().title)
    }
}
