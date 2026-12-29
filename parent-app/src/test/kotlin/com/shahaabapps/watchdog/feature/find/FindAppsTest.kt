package com.shahaabapps.watchdog.feature.find

import com.shahaabapps.core.model.InstalledApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FindAppsTest {
    private val youtube = InstalledApp("com.google.android.youtube", "YouTube")
    private val kids = InstalledApp("com.google.android.apps.youtube.kids", "YouTube Kids")
    private val maps = InstalledApp("com.google.android.apps.maps", "Maps")
    private val quran = InstalledApp(
        "com.quran.labs.androidquran",
        "\u0627\u0644\u0642\u0631\u0622\u0646 \u0627\u0644\u0643\u0631\u064A\u0645",
    )

    private val leo = PhoneApps("leo-phone", "leo", "Leo", listOf(maps, youtube, quran))
    private val miaPhone = PhoneApps("mia-phone", "mia", "Mia", listOf(kids, maps))
    private val miaTablet = PhoneApps("mia-tablet", "mia", "Mia", listOf(youtube, maps))
    private val family = listOf(leo, miaPhone, miaTablet)

    @Test
    fun partOfANameFindsTheAppForEachChildThatHasIt() {
        val found = huntApps("you", family)
        assertEquals(listOf("YouTube", "YouTube", "YouTube Kids"), found.map { it.label })
        assertEquals(listOf("leo-phone", "mia-tablet", "mia-phone"), found.map { it.phoneId })
        assertEquals(listOf("Leo", "Mia", "Mia"), found.map { it.kidName })
    }

    @Test
    fun anyCaseAndTheMiddleOfANameMatch() {
        assertEquals(listOf("YouTube", "YouTube", "YouTube Kids"), huntApps(" TUBE ", family).map { it.label })
    }

    @Test
    fun aChildWithTwoPhonesIsListedOnce() {
        val found = huntApps("maps", family)
        assertEquals(listOf("leo-phone", "mia-phone"), found.map { it.phoneId })
    }

    @Test
    fun namesThatStartWithItComeFirst() {
        val apps = listOf(InstalledApp("a", "My Kids Club"), InstalledApp("b", "Skids"), InstalledApp("c", "Kids"))
        val phone = PhoneApps("p", "k", "Leo", apps)
        assertEquals(listOf("Kids", "My Kids Club", "Skids"), huntApps("kids", listOf(phone)).map { it.label })
    }

    @Test
    fun arabicIsMatchedAsTyped() {
        assertEquals(listOf(quran.packageName), huntApps("\u0627\u0644\u0642\u0631\u0622\u0646", family).map { it.packageName })
        // A different spelling of the same letter is another name here: it is not rewritten.
        assertTrue(huntApps("\u0627\u0644\u0642\u0631\u0627\u0646", family).isEmpty())
    }

    @Test
    fun nothingOrOneLetterFindsNoApps() {
        assertTrue(huntApps("  ", family).isEmpty())
        assertTrue(huntApps("y", family).isEmpty())
        assertTrue(huntApps("zebra", family).isEmpty())
    }

    @Test
    fun noMoreThanEightRows() {
        val many = PhoneApps("p", "k", "Leo", (1..20).map { InstalledApp("game.$it", "Game $it") })
        assertEquals(MAX_FOUND_APPS, huntApps("game", listOf(many)).size)
        assertEquals(8, MAX_FOUND_APPS)
    }
}
