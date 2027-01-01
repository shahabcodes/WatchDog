package com.shahaabapps.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DeviceKindTest {

    @Test
    fun `a screen at least 600dp on its smallest side is a tablet`() {
        assertEquals(DeviceKind.PHONE, DeviceKind.ofSmallestWidthDp(360))
        assertEquals(DeviceKind.PHONE, DeviceKind.ofSmallestWidthDp(599))
        assertEquals(DeviceKind.TABLET, DeviceKind.ofSmallestWidthDp(600))
        assertEquals(DeviceKind.TABLET, DeviceKind.ofSmallestWidthDp(800))
    }

    @Test
    fun `an unknown width is no kind at all`() {
        assertNull(DeviceKind.ofSmallestWidthDp(0))
        assertNull(DeviceKind.ofSmallestWidthDp(-1))
    }

    @Test
    fun `the stored word reads back, and anything else is unknown`() {
        DeviceKind.entries.forEach { assertEquals(it, DeviceKind.ofWire(it.wire)) }
        assertNull(DeviceKind.ofWire(null))
        assertNull(DeviceKind.ofWire(""))
        assertNull(DeviceKind.ofWire("watch"))
        assertEquals(DeviceKind.COMPUTER, DeviceKind.ofWire("computer"))
    }

    @Test
    fun `a report without the new facts is unknown, not off`() {
        val old = DevicePermissions()
        assertNull(old.startsOnBoot)
        assertNull(old.deviceKind)
    }
}
