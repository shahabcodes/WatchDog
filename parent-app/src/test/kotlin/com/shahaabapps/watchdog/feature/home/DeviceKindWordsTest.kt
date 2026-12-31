package com.shahaabapps.watchdog.feature.home

import com.shahaabapps.core.model.DeviceKind
import com.shahaabapps.core.model.DevicePermissions
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.icons.Tablet
import com.shahaabapps.watchdog.feature.find.findActions
import com.shahaabapps.watchdog.feature.kids.deviceIcon
import com.shahaabapps.watchdog.feature.kids.deviceInWords
import com.shahaabapps.watchdog.feature.kids.deviceWord
import com.shahaabapps.watchdog.feature.overview.ProtectionGap
import com.shahaabapps.watchdog.feature.overview.phoneOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A tablet is called a tablet once the device has said it is one; a device that has not said keeps "phone". */
class DeviceKindWordsTest {
    private val phone = HomePhone("p1", "Phone", DeviceKind.PHONE)
    private val tablet = HomePhone("p2", "Tablet", DeviceKind.TABLET)
    private fun kid(vararg phones: HomePhone, permissions: Map<String, DevicePermissions> = emptyMap()) =
        HomeKid("leo", "Leo", phones.first().id, phones.toList(), permissions)
    private fun device(id: String, left: Int) = DeviceLive(id, "", leftMinutes = left, hasLimits = true, uninstallWanted = true)

    @Test
    fun `a device is said by its kind, and by phone when it has not said`() {
        assertEquals("tablet", deviceWord(DeviceKind.TABLET))
        assertEquals("phone", deviceWord(DeviceKind.PHONE))
        assertEquals("phone", deviceWord(null))
        assertEquals(OkIcons.Tablet, deviceIcon(DeviceKind.TABLET))
        assertEquals(OkIcons.Phone, deviceIcon(DeviceKind.PHONE))
        assertEquals(OkIcons.Phone, deviceIcon(null))
    }

    @Test
    fun `a device named by its kind is small inside a sentence, a model name stays as it is`() {
        assertEquals("tablet", tablet.inWords)
        assertEquals("phone", phone.inWords)
        assertEquals("Pixel 7a", HomePhone("p1", "Pixel 7a", DeviceKind.PHONE).inWords)
        assertEquals("Galaxy Tab A9", deviceInWords("Galaxy Tab A9", null))
    }

    @Test
    fun `the sheets name the tablet`() {
        val two = kid(phone, tablet)
        assertEquals("Ring Leo's tablet", ringLabel("Leo", tablet.inWords, merged = true))
        assertEquals("Give Leo 15 min on the tablet", giveLabel("Leo", 15, tablet.inWords))
        assertEquals("See Leo's tablet", seeLabel(two, tablet))
        assertEquals("See Leo's phone", seeLabel(two, phone))
        assertTrue(seeNote(two, tablet).startsWith("You see what is on the tablet right now."))
        // One device: the screen is the child's; the note says tablet only when the device said so.
        assertEquals("See Leo's screen", seeLabel(kid(tablet), tablet))
        assertTrue(seeNote(kid(tablet), tablet).startsWith("You see what is on the tablet right now."))
        assertTrue(seeNote(kid(phone), phone).startsWith("You see what is on the phone right now."))
        assertTrue(seeNote(kid(HomePhone("p1", "")), HomePhone("p1", "")).startsWith("You see what is on the phone right now."))
    }

    @Test
    fun `a card marks each time with its device`() {
        val perms = mapOf(
            "p1" to DevicePermissions(deviceKind = DeviceKind.PHONE),
            "p2" to DevicePermissions(deviceKind = DeviceKind.TABLET),
        )
        val two = kid(phone, tablet, permissions = perms)
        val live = homeLive("p1", listOf(device("p1", 105), device("p2", 20)), emptyList(), emptyList())
        val card = childCardText(two, live)
        assertEquals(listOf(DeviceKind.PHONE, DeviceKind.TABLET), card.deviceKinds)
        // The one number is the tablet's: it has the least left.
        assertEquals("20m left", card.third)
        assertEquals(1, card.least)
        // One device: no mark. A device that has not said what it is: a mark, drawn as a phone.
        val one = childCardText(kid(phone, permissions = perms), homeLive("p1", listOf(device("p1", 105)), emptyList(), emptyList()))
        assertTrue(one.deviceKinds.isEmpty())
        assertEquals(-1, one.least)
        assertEquals(listOf(null, null), childCardText(kid(HomePhone("p1", ""), HomePhone("p2", "")), live).deviceKinds)
        // Known by its model alone: the mark is right all the same.
        assertEquals(listOf(DeviceKind.PHONE, DeviceKind.TABLET), childCardText(kid(phone, tablet), live).deviceKinds)
    }

    @Test
    fun `a gap on a child's only tablet is on their tablet`() {
        val off = DevicePermissions(accessibility = false, usageAccess = true, adminActive = true, deviceKind = DeviceKind.TABLET)
        val live = homeLive("p2", listOf(device("p2", 10)), emptyList(), emptyList())
        val gap = gapsOf(kid(tablet, permissions = mapOf("p2" to off)), live).first()
        assertEquals(ProtectionGap.ACCESSIBILITY, gap.gap)
        assertEquals("Leo's tablet", gapWhose(gap))
        val onPhone = homeLive("p1", listOf(device("p1", 10)), emptyList(), emptyList())
        val phoneGap = gapsOf(kid(phone, permissions = mapOf("p1" to off.copy(deviceKind = null))), onPhone)
        assertNull(phoneGap.first().phoneLabel)
        assertEquals("Leo's phone", gapWhose(phoneGap.first()))
    }

    @Test
    fun `find and the device page say tablet`() {
        assertTrue(findActions("Leo", tablet = true).any { it.title == "Ring the tablet" })
        assertTrue(findActions("Leo").any { it.title == "Ring the phone" })
        assertEquals("Leo's tablet", phoneOf("Leo", tablet = true))
        assertEquals("Leo's phone", phoneOf("Leo"))
        assertEquals("your child's tablet", phoneOf(" ", tablet = true))
    }
}
