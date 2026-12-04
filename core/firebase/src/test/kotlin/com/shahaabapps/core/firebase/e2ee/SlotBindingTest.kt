package com.shahaabapps.core.firebase.e2ee

import com.shahaabapps.core.common.crypto.E2ee
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SlotBindingTest {

    private val key = E2ee.newDataKey()
    private val other = E2ee.newDataKey()
    private val msg = "hello".toByteArray()

    private fun str(b: ByteArray?) = b?.let { String(it, Charsets.UTF_8) }

    // ---- AAD strings (must never change: they are baked into stored data) ----

    @Test fun childAadIsTheChildId() = assertEquals("kid1", str(SlotBinding.aadFor("kid1")))

    @Test fun slotAadJoinsChildAndSlotWithPipe() =
        assertEquals("kid1|geofences/g1", str(SlotBinding.aadFor("kid1", "geofences/g1")))

    @Test fun noSlotFallsBackToChildAad() = assertEquals("kid1", str(SlotBinding.aadFor("kid1", null)))

    // ---- reader order and compatibility ----

    @Test fun opensSlotBoundPayload() {
        val blob = E2ee.sealPayload(key, msg, SlotBinding.aadFor("kid1", "device/hb"))
        assertArrayEquals(msg, SlotBinding.tryOpenSlot(listOf(key), blob, "kid1", "device/hb"))
    }

    @Test fun opensOlderChildBoundPayloadInASlot() {
        val blob = E2ee.sealPayload(key, msg, SlotBinding.aadFor("kid1"))
        assertArrayEquals(msg, SlotBinding.tryOpenSlot(listOf(key), blob, "kid1", "device/hb"))
    }

    @Test fun opensOlderUnboundPayload() {
        val blob = E2ee.sealPayload(key, msg, null)
        assertArrayEquals(msg, SlotBinding.tryOpenSlot(listOf(key), blob, "kid1", "device/hb"))
        assertArrayEquals(msg, SlotBinding.tryOpenSlot(listOf(key), blob, "kid1", null))
    }

    @Test fun refusesPayloadFromAnotherSlot() {
        val blob = E2ee.sealPayload(key, msg, SlotBinding.aadFor("kid1", "geofences/a"))
        assertNull(SlotBinding.tryOpenSlot(listOf(key), blob, "kid1", "geofences/b"))
    }

    @Test fun refusesPayloadFromAnotherChild() {
        val blob = E2ee.sealPayload(key, msg, SlotBinding.aadFor("kid1"))
        assertNull(SlotBinding.tryOpenSlot(listOf(key), blob, "kid2", null))
    }

    @Test fun slotBoundPayloadDoesNotOpenWithoutItsSlot() {
        val blob = E2ee.sealPayload(key, msg, SlotBinding.aadFor("kid1", "device/hb"))
        assertNull(SlotBinding.tryOpenSlot(listOf(key), blob, "kid1", null))
    }

    @Test fun triesEveryKeyInTheRing() {
        val blob = E2ee.sealPayload(key, msg, SlotBinding.aadFor("kid1", "s"))
        assertArrayEquals(msg, SlotBinding.tryOpenSlot(listOf(other, key), blob, "kid1", "s"))
        assertNull(SlotBinding.tryOpenSlot(listOf(other), blob, "kid1", "s"))
    }

    @Test fun noRingOpensNothing() {
        val blob = E2ee.sealPayload(key, msg, null)
        assertNull(SlotBinding.tryOpenSlot(null, blob, "kid1", "s"))
        assertNull(SlotBinding.tryOpen(null, blob))
    }

    // ---- which binding writers use ----

    @Test fun childWritesSlotsOnlyWhenEveryParentReadsThem() {
        val reads = mapOf("p1" to true, "p2" to false)
        assertFalse(SlotBinding.childWritesSlots(emptySet()) { reads[it] })
        assertTrue(SlotBinding.childWritesSlots(setOf("p1")) { reads[it] })
        assertFalse(SlotBinding.childWritesSlots(setOf("p1", "p2")) { reads[it] })
        assertFalse(SlotBinding.childWritesSlots(setOf("p1", "unknown")) { reads[it] })
    }

    @Test fun childWriterStaysOnChildAadUntilParentsReadSlots() {
        val b = SlotBinding()
        b.currentParents = setOf("p1")
        assertEquals("kid1", str(b.writerAad("kid1", writerIsChild = true, slot = "s")))
        b.setParentReadsSlots("p1", true)
        assertEquals("kid1|s", str(b.writerAad("kid1", writerIsChild = true, slot = "s")))
        assertEquals("kid1", str(b.writerAad("kid1", writerIsChild = true, slot = null)))
    }

    @Test fun oneOldParentPhoneKeepsChildOnChildAad() {
        val b = SlotBinding()
        b.currentParents = setOf("p1")
        b.noteParentDevices("p1", allDevicesReadSlots = true)
        assertEquals("kid1|s", str(b.writerAad("kid1", writerIsChild = true, slot = "s")))
        b.noteParentDevices("p1", allDevicesReadSlots = false)
        assertEquals("kid1", str(b.writerAad("kid1", writerIsChild = true, slot = "s")))
        // Follows the parent's current phones: once the older one is gone, slots again.
        b.noteParentDevices("p1", allDevicesReadSlots = true)
        assertEquals("kid1|s", str(b.writerAad("kid1", writerIsChild = true, slot = "s")))
    }

    @Test fun parentWriterFollowsTheChildsCapability() {
        val b = SlotBinding()
        assertEquals("kid1", str(b.writerAad("kid1", writerIsChild = false, slot = "s")))
        b.noteChildReadsSlots("kid1", true)
        assertEquals("kid1|s", str(b.writerAad("kid1", writerIsChild = false, slot = "s")))
        assertEquals("kid2", str(b.writerAad("kid2", writerIsChild = false, slot = "s")))
    }

    // ---- ring encoding ----

    @Test fun ringRoundTrips() {
        val ring = listOf(key, other)
        val bytes = RingCodec.encode(ring)
        assertEquals(1 + 64, bytes.size)
        assertEquals(2, bytes[0].toInt())
        val back = RingCodec.decode(bytes)
        assertEquals(2, back.size)
        assertArrayEquals(key, back[0])
        assertArrayEquals(other, back[1])
    }

    @Test fun legacySingleKeyDecodesAsOneKeyRing() {
        val back = RingCodec.decode(key)
        assertEquals(1, back.size)
        assertArrayEquals(key, back[0])
    }

    // A parent reads slot-bound data only when its shared key AND every listed phone do.
    @Test fun parentReadsWhenKeyAndAllPhonesDo() =
        assertEquals(true, SlotBinding.combinedParentReads(sharedKeyReads = true, allDevicesRead = true))

    @Test fun oneOlderPhoneStopsSlotBindingEvenIfTheKeySaysYes() =
        assertEquals(false, SlotBinding.combinedParentReads(sharedKeyReads = true, allDevicesRead = false))

    @Test fun keyThatCantReadStopsSlotBinding() =
        assertEquals(false, SlotBinding.combinedParentReads(sharedKeyReads = false, allDevicesRead = true))

    @Test fun keyAloneDecidesBeforePhonesAreListed() =
        assertEquals(true, SlotBinding.combinedParentReads(sharedKeyReads = true, allDevicesRead = null))

    @Test fun phonesAloneDecideBeforeTheKeyIsChecked() {
        assertEquals(true, SlotBinding.combinedParentReads(sharedKeyReads = null, allDevicesRead = true))
        assertEquals(false, SlotBinding.combinedParentReads(sharedKeyReads = null, allDevicesRead = false))
        assertEquals(null, SlotBinding.combinedParentReads(sharedKeyReads = null, allDevicesRead = null))
    }

    @Test fun theSharedKeyNoLongerOverridesAnOlderPhone() {
        val b = SlotBinding()
        b.currentParents = setOf("p1")
        b.noteParentDevices("p1", allDevicesReadSlots = false)
        b.setParentReadsSlots("p1", true) // used to overwrite the phones' answer
        assertEquals("kid1", str(b.writerAad("kid1", writerIsChild = true, slot = "s")))
    }

    @Test fun childWritesSlotsOnlyWhenEveryParentReads() {
        val reads = mapOf("p1" to SlotBinding.combinedParentReads(true, true), "p2" to SlotBinding.combinedParentReads(true, false))
        assertEquals(false, SlotBinding.childWritesSlots(setOf("p1", "p2")) { reads[it] })
        assertEquals(true, SlotBinding.childWritesSlots(setOf("p1")) { reads[it] })
    }
}
