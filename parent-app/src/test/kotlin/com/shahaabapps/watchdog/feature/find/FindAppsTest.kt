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
    private val miaPhone = PhoneApps("mia-phone", "mia", "Mia", listOf(kids, maps), device = "Pixel 7a")
    private val miaTablet = PhoneApps("mia-tablet", "mia", "Mia", listOf(youtube, maps), device = "Galaxy Tab")
    private val family = listOf(leo, miaPhone, miaTablet)

    @Test
    fun partOfANameFindsTheAppOnEachDeviceThatHasIt() {
        val found = huntApps("you", family)
        assertEquals(listOf("YouTube", "YouTube", "YouTube Kids"), found.map { it.label })
        assertEquals(listOf("leo-phone", "mia-tablet", "mia-phone"), found.map { it.phoneId })
        assertEquals(listOf("Leo", "Mia", "Mia"), found.map { it.kidName })
        // A child with one device is not asked which; the others name the device.
        assertEquals(listOf("", "Galaxy Tab", "Pixel 7a"), found.map { it.device })
    }

    @Test
    fun anyCaseAndTheMiddleOfANameMatch() {
        assertEquals(listOf("YouTube", "YouTube", "YouTube Kids"), huntApps(" TUBE ", family).map { it.label })
    }

    @Test
    fun aChildWithTheAppOnTwoDevicesGetsARowForEach() {
        val found = huntApps("maps", family)
        assertEquals(listOf("leo-phone", "mia-phone", "mia-tablet"), found.map { it.phoneId })
        assertEquals(listOf("", "Pixel 7a", "Galaxy Tab"), found.map { it.device })
    }

    @Test
    fun theSameDeviceIsNotListedTwiceForOneApp() {
        val twice = PhoneApps("p", "k", "Leo", listOf(maps, maps))
        assertEquals(listOf("p"), huntApps("maps", listOf(twice)).map { it.phoneId })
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
        // The cap counts rows, also when they are the same app on many devices.
        val devices = (1..10).map { PhoneApps("p$it", "k", "Leo", listOf(maps), device = "Phone $it") }
        assertEquals(MAX_FOUND_APPS, huntApps("maps", devices).size)
    }
}
