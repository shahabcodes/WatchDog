package com.shahaabapps.watchdog.feature.kids

import com.shahaabapps.core.model.ChildAccount
import com.shahaabapps.core.model.DeviceInfo
import com.shahaabapps.core.model.DeviceKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DeviceNamesTest {
    @Test
    fun `a Samsung code reads as the name on the box`() {
        assertEquals("Galaxy S25 Ultra", deviceNameOf("SM-S938B"))
        assertEquals("Galaxy Tab S9", deviceNameOf("SM-X710"))
        assertEquals("Galaxy Note 20 Ultra", deviceNameOf("SM-N986U1"))
        assertEquals("Galaxy A54", deviceNameOf(" sm-a546e "))
    }

    @Test
    fun `an unknown code says what it is, and a name stays a name`() {
        assertEquals("Samsung phone", deviceNameOf("SM-S999B"))
        assertEquals("Samsung tablet", deviceNameOf("SM-X999"))
        assertEquals("Pixel 7a", deviceNameOf("Pixel 7a"))
        assertEquals("", deviceNameOf(" "))
    }

    @Test
    fun `the code tells a tablet from a phone`() {
        assertEquals(DeviceKind.TABLET, kindOfModel("SM-X710"))
        assertEquals(DeviceKind.PHONE, kindOfModel("SM-S938B"))
        assertEquals(DeviceKind.COMPUTER, kindOfModel("Windows PC"))
        assertNull(kindOfModel("Pixel 7a"))
    }

    @Test
    fun `an S25 Ultra and a Tab S9 that have not said what they are read Phone and Tablet`() {
        val phones = listOf("a" to "SM-S938B", "b" to "SM-X710").map { (id, model) ->
            ChildAccount(childId = id, device = DeviceInfo(model = model))
        }
        assertEquals(listOf("Phone", "Tablet"), deviceChoices(phones, emptyMap()).map { it.label })
    }
}
