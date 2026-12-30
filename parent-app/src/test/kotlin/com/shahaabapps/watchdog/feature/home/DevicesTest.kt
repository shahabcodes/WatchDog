package com.shahaabapps.watchdog.feature.home

import com.shahaabapps.core.model.DeviceKind
import com.shahaabapps.core.model.DevicePermissions
import com.shahaabapps.watchdog.feature.overview.ProtectionGap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** One child with one, two and three devices: what Home keeps for each and what its sheets send. */
class DevicesTest {
    private fun phones(n: Int) = (1..n).map { HomePhone("p$it", "Device $it") }
    private fun kid(n: Int, key: String = "leo", name: String = "Leo") = HomeKid(key, name, "p1", phones(n))
    private fun app(pkg: String, left: Int) = TimedApp(pkg, pkg.replaceFirstChar { it.uppercase() }, left)
    private fun device(i: Int, left: Int?, apps: List<TimedApp>? = null, focus: FocusNow? = null) = DeviceLive(
        phoneId = "p$i",
        label = "Device $i",
        focus = focus,
        leftMinutes = left,
        hasLimits = left?.let { true },
        timedApps = apps,
        uninstallWanted = true,
    )
    private fun live(vararg devices: DeviceLive) = homeLive("p1", devices.toList(), emptyList(), emptyList())

    @Test
    fun oneDeviceShowsItsOwnTime() {
        val l = live(device(1, 105))
        assertEquals(105, l.leftMinutes)
        assertEquals(1, l.devices.size)
        assertTrue(deviceTimes(l.devices).isEmpty())
        assertEquals("1h 45m left", childCardText(kid(1), l).third)
    }

    @Test
    fun twoDevicesKeepTheirOwnTimesAndAreNeverAdded() {
        val l = live(device(1, 105), device(2, 184))
        assertEquals(listOf("1h 45m", "3h 4m"), deviceTimes(l.devices))
        val card = childCardText(kid(2), l)
        assertEquals(listOf("1h 45m", "3h 4m"), card.deviceTimes)
        // A small card has room for one number: the device with the least left, not the sum.
        assertEquals("1h 45m left", card.third)
    }

    @Test
    fun threeDevicesShowTheLeast() {
        val l = live(device(1, 60), device(2, 20), device(3, 90))
        assertTrue(deviceTimes(l.devices).isEmpty())
        assertEquals("p2", leastLeft(l.devices)?.phoneId)
        assertEquals("20m left", childCardText(kid(3), l).third)
    }

    @Test
    fun aDeviceThatHasNotLoadedIsNotCalledZero() {
        val l = live(device(1, 60), device(2, null))
        assertTrue(deviceTimes(l.devices).isEmpty())
        assertEquals("", childCardText(kid(2), l).third)
    }

    @Test
    fun theShownDeviceGivesThePlaceAndAnyClosedDeviceShows() {
        val closed = FocusNow(FocusKind.CLOSED, 600)
        val l = homeLive("p2", listOf(device(1, 10), device(2, 50), device(3, 5, focus = closed)), emptyList(), emptyList())
        assertEquals(50, l.leftMinutes)
        assertEquals(closed, l.focus)
        assertEquals(closed, closedDevice(l))
        assertNull(closedDevice(live(device(1, 10), device(2, 20))))
    }

    @Test
    fun aGapOnAnyDeviceShowsAndNamesTheDevice() {
        val ok = DevicePermissions(accessibility = true, usageAccess = true, adminActive = true)
        val off = ok.copy(accessibility = false)
        val two = kid(2).copy(permissions = mapOf("p1" to ok, "p2" to off))
        val gap = firstGap(listOf(two), mapOf("leo" to live(device(1, 10), device(2, 10))))
        assertEquals(ProtectionGap.ACCESSIBILITY, gap?.gap)
        assertEquals("p2", gap?.phoneId)
        assertEquals("Leo's Device 2", gapWhose(gap!!))
        // One device: it is simply the child's phone.
        val one = kid(1).copy(permissions = mapOf("p1" to off))
        assertEquals("Leo's phone", gapWhose(firstGap(listOf(one), mapOf("leo" to live(device(1, 10))))!!))
        assertNull(firstGap(listOf(kid(3).copy(permissions = mapOf("p1" to ok, "p2" to ok, "p3" to ok))), emptyMap()))
    }

    @Test
    fun theInboxListsEveryGapOfTheChildTheShownDeviceFirst() {
        val ok = DevicePermissions(accessibility = true, usageAccess = true, adminActive = true)
        val two = kid(2).copy(permissions = mapOf("p1" to ok.copy(adbOff = false), "p2" to ok.copy(accessibility = false, clockOk = false)))
        val gaps = gapsOf(two, live(device(1, 10), device(2, 10)))
        assertEquals(
            listOf("p1" to ProtectionGap.USB_DEBUGGING, "p2" to ProtectionGap.ACCESSIBILITY, "p2" to ProtectionGap.CLOCK),
            gaps.map { it.phoneId to it.gap },
        )
        // A device that has reported nothing has no gap, and nothing is listed before the family's live state has come.
        assertEquals(emptyList<DeviceGap>(), gapsOf(kid(2), null))
    }

    @Test
    fun giveTimeGoesToEveryDeviceOrOnlyTheChosenOne() {
        val yt = app("youtube", 0)
        val later = yt.copy(leftMinutes = 30)
        val l = mapOf("leo" to live(device(1, 0, listOf(yt)), device(2, 30, listOf(later)), device(3, 9, emptyList())))
        val ids = listOf(HomeKidIds("leo", "Leo", "p1", phones(3)))
        // All: each device where the app has a time a day gets its own gift.
        assertEquals(listOf("p1", "p2"), giftsFor(ids, l, emptySet(), setOf("youtube")).map { it.phoneId })
        assertEquals(listOf("p2"), giftsFor(ids, l, setOf("p2"), setOf("youtube")).map { it.phoneId })
        assertTrue(giftsFor(ids, l, setOf("p3"), setOf("youtube")).isEmpty())
    }

    @Test
    fun giveChoicesFollowTheDeviceAndTheChildren() {
        val leo = kid(2)
        val l = mapOf(
            "leo" to live(device(1, 0, listOf(app("youtube", 0), app("roblox", 31))), device(2, 60, listOf(app("youtube", 35)))),
            "emma" to homeLive("e1", listOf(DeviceLive("e1", "", timedApps = listOf(app("youtube", 5)))), emptyList(), emptyList()),
        )
        // All devices: each app once, with the least left of any device.
        val all = giveChoices(listOf(leo), l, ALL_DEVICES)?.map { it.packageName to it.leftMinutes }
        assertEquals(listOf("youtube" to 0, "roblox" to 31), all)
        assertEquals(listOf("youtube" to 35), giveChoices(listOf(leo), l, "p2")?.map { it.packageName to it.leftMinutes })
        // Several children: one tile for an app, without a time that is not one number.
        val emma = HomeKid("emma", "Emma", "e1", listOf(HomePhone("e1", "")))
        val both = giveChoices(listOf(leo, emma), l, ALL_DEVICES)!!
        assertEquals(setOf("youtube", "roblox"), both.map { it.packageName }.toSet())
        assertTrue(both.all { it.leftMinutes < 0 && leftLine(it).isEmpty() })
        assertNull(giveChoices(listOf(leo), emptyMap(), ALL_DEVICES))
    }

    @Test
    fun buttonsSayWhichDevice() {
        assertEquals("Ring Leo's phone", ringLabel("Leo", null))
        assertEquals("Ring Leo", ringLabel("Leo", null, merged = true))
        assertEquals("Ring Leo's Pixel 7a", ringLabel("Leo", "Pixel 7a", merged = true))
        assertEquals("Give Leo 15 min on each", giveLabel("Leo", 15, null, onEach = true))
        assertTrue(closeNote(2).startsWith("On both devices. Calls and messages"))
        assertTrue(closeNote(3).startsWith("It closes the apps on every device."))
        assertTrue(closeNote(1).startsWith("Calls and messages"))
    }

    @Test
    fun whoIsNamed() {
        val kids = listOf(kid(1), kid(1, "emma", "Emma"), kid(1, "omar", "Omar"))
        assertEquals("Leo", whoLabel(setOf("leo"), kids))
        assertEquals("Leo and Emma", whoLabel(setOf("leo", "emma"), kids))
        assertEquals("everyone", whoLabel(setOf("leo", "emma", "omar"), kids))
        assertEquals("Leo", whoLabel(setOf("leo"), listOf(kid(1))))
        assertEquals("both", whoLabel(setOf("leo", "emma"), kids.take(2)))
    }

    @Test
    fun `a sheet opens on the child asked for, else on the first`() {
        val family = listOf(kid(1), HomeKid("emma", "Emma", "e1", listOf(HomePhone("e1", ""))))
        assertEquals("emma", firstKey(family, "emma"))
        assertEquals("leo", firstKey(family, null))
        // A child no longer in the family: the first one, never a key the sheet cannot show.
        assertEquals("leo", firstKey(family, "gone"))
    }

    @Test
    fun `ring starts on the phone of a child with two devices`() {
        val phone = HomePhone("p1", "Phone", DeviceKind.PHONE)
        val tablet = HomePhone("p2", "Tablet", DeviceKind.TABLET)
        assertEquals("p1", firstDevice(HomeKid("leo", "Leo", "p2", listOf(tablet, phone))))
        // One device: there is no row of devices to choose in.
        assertEquals(ALL_DEVICES, firstDevice(HomeKid("leo", "Leo", "p1", listOf(phone))))
        // Neither says it is a phone: all of them, as before.
        assertEquals(ALL_DEVICES, firstDevice(HomeKid("leo", "Leo", "p1", listOf(HomePhone("p1", "Pixel 7a"), tablet))))
        assertEquals(ALL_DEVICES, firstDevice(null))
    }

    @Test
    fun `the sheet says what is ringing`() {
        assertEquals("Ringing Leo's phone", ringingLabel("Leo", null))
        assertEquals("Ringing Leo's tablet", ringingLabel("Leo", "tablet", merged = true))
        assertEquals("Ringing Leo now", ringingLabel("Leo", null, merged = true))
    }
}
