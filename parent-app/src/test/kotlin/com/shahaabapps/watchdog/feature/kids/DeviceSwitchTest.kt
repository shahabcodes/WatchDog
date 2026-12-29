package com.shahaabapps.watchdog.feature.kids

import com.shahaabapps.core.model.ChildAccount
import com.shahaabapps.core.model.DeviceInfo
import com.shahaabapps.core.model.DeviceKind
import com.shahaabapps.core.model.DevicePermissions
import org.junit.Assert.assertEquals
import org.junit.Test

/** What the device switch calls each device, and which icon it gets. */
class DeviceSwitchTest {

    private fun device(id: String, model: String, kind: DeviceKind?, reported: Boolean = true) = ChildAccount(
        childId = id,
        device = DeviceInfo(model = model, permissions = if (reported) DevicePermissions(deviceKind = kind) else null),
    )

    @Test
    fun `a phone and a tablet are called Phone and Tablet`() {
        val choices = deviceChoices(
            listOf(device("a", "Pixel 7a", DeviceKind.PHONE), device("b", "Galaxy Tab A9", DeviceKind.TABLET)),
            mapOf("a" to "1h 45m left"),
        )
        assertEquals(listOf("Phone", "Tablet"), choices.map { it.label })
        assertEquals(listOf(DeviceKind.PHONE, DeviceKind.TABLET), choices.map { it.kind })
        assertEquals(listOf("1h 45m left", ""), choices.map { it.line })
        assertEquals(listOf("a", "b"), choices.map { it.id })
    }

    @Test
    fun `a device that has not said what it is keeps every name as it was`() {
        val old = device("a", "Pixel 7a", null)
        val never = device("c", "Pixel 6", null, reported = false)
        val tablet = device("b", "Galaxy Tab A9", DeviceKind.TABLET)
        val choices = deviceChoices(listOf(old, tablet, never), emptyMap())
        assertEquals(listOf("Pixel 7a", "Galaxy Tab A9", "Pixel 6"), choices.map { it.label })
        // The one that said it is a tablet still gets the tablet icon; the others are not called anything.
        assertEquals(listOf(null, DeviceKind.TABLET, null), choices.map { it.kind })
    }

    @Test
    fun `two of the same kind go by their own names`() {
        val choices = deviceChoices(
            listOf(device("a", "Pixel 7a", DeviceKind.PHONE), device("b", "Pixel 6", DeviceKind.PHONE)),
            emptyMap(),
        )
        assertEquals(listOf("Pixel 7a", "Pixel 6"), choices.map { it.label })
    }

    @Test
    fun `the kinds have their words`() {
        assertEquals("Phone", deviceKindName(DeviceKind.PHONE))
        assertEquals("Tablet", deviceKindName(DeviceKind.TABLET))
    }
}
