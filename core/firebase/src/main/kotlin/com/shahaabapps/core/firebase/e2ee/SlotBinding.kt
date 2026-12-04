package com.shahaabapps.core.firebase.e2ee

import com.shahaabapps.core.common.crypto.E2ee
import java.util.concurrent.ConcurrentHashMap

/**
 * Associated-data (AAD) rules: which binding a writer seals with, and the order
 * in which a reader tries bindings.
 *
 * Writers only switch to slot binding once the readers on the other side can
 * open it — so a phone that updates later never sees undecryptable data.
 */
internal class SlotBinding {
    /** Parent side: children whose Shield reads slot-bound payloads. */
    private val childReadsSlots = ConcurrentHashMap<String, Boolean>()
    /** Child side: linked parents whose Watch Dog reads slot-bound payloads. */
    private val parentReadsSlots = ConcurrentHashMap<String, Boolean>()
    @Volatile var currentParents: Set<String> = emptySet()

    /** Parent side: record a child's capability (from its plaintext status flags). */
    fun noteChildReadsSlots(childId: String, reads: Boolean) { childReadsSlots[childId] = reads }

    /** Child side: a parent reads slots only while every one of its listed phones does. */
    fun noteParentDevices(parentUid: String, allDevicesReadSlots: Boolean) {
        parentReadsSlots[parentUid] = (parentReadsSlots[parentUid] ?: true) && allDevicesReadSlots
    }

    /** Child side: the parent's capability from its shared-key flag. */
    fun setParentReadsSlots(parentUid: String, reads: Boolean) { parentReadsSlots[parentUid] = reads }

    private fun childWritesSlots(): Boolean = childWritesSlots(currentParents) { parentReadsSlots[it] }

    /** The binding a writer uses now: slot-bound once the readers support it. */
    fun writerAad(childId: String, writerIsChild: Boolean, slot: String?): ByteArray {
        val v2 = slot != null && if (writerIsChild) childWritesSlots() else childReadsSlots[childId] == true
        return if (v2) aadFor(childId, slot) else aadFor(childId)
    }

    companion object {
        /** Whether the child seals slot-bound: only once every linked parent reads slots. */
        fun childWritesSlots(parents: Set<String>, parentReads: (String) -> Boolean?): Boolean =
            parents.isNotEmpty() && parents.all { parentReads(it) == true }

        /** Associated data binding a payload to its child, so it can't be pasted cross-child. */
        fun aadFor(childId: String): ByteArray = childId.toByteArray(Charsets.UTF_8)

        /**
         * Per-document binding ("slot", e.g. "geofences/<id>"): a payload sealed for one
         * document won't open in another, so a writer can't paste one encrypted value
         * into a different document. Older payloads (child-only or no AAD) still open.
         */
        fun aadFor(childId: String, slot: String?): ByteArray =
            if (slot == null) aadFor(childId) else "$childId|$slot".toByteArray(Charsets.UTF_8)

        /**
         * Try every key in [ring] (newest first); return the first that authenticates.
         * Tries with [aad] bound first, then without — so payloads sealed by an older
         * build (no AAD) still open while new payloads are context-bound.
         */
        fun tryOpen(ring: List<ByteArray>?, blob: ByteArray, aad: ByteArray? = null): ByteArray? {
            ring ?: return null
            for (key in ring) {
                runCatching { return E2ee.openPayload(key, blob, aad) }
                if (aad != null) runCatching { return E2ee.openPayload(key, blob, null) }
            }
            return null
        }

        /** Opens with the slot binding first, then the older child-only binding (and none). */
        fun tryOpenSlot(ring: List<ByteArray>?, blob: ByteArray, childId: String, slot: String?): ByteArray? {
            if (slot != null) {
                ring ?: return null
                for (key in ring) runCatching { return E2ee.openPayload(key, blob, aadFor(childId, slot)) }
            }
            return tryOpen(ring, blob, aadFor(childId))
        }
    }
}
