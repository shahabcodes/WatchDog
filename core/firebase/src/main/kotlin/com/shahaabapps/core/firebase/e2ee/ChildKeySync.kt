package com.shahaabapps.core.firebase.e2ee

import com.shahaabapps.core.common.AppResult

/**
 * Child side of [E2eeManager.syncChildKeys]: publishes the child's public key once
 * and keeps the key-ring wrapped for every linked parent, rotating it when a
 * parent is removed.
 */
internal class ChildKeySync(
    private val keys: E2eeKeyRepository,
    private val wraps: DeviceWraps,
    private val pins: ParentPins,
    private val slots: SlotBinding,
) {
    /** Last linked-parent set seen, to detect a removal and rotate. */
    @Volatile private var lastLinkedParents: Set<String>? = null

    @Volatile var keyPublished = false

    /**
     * One sync pass; true when every linked parent can read what the child
     * encrypts now. [publicKeyB64] is only read while the key is unpublished.
     */
    suspend fun sync(childId: String, linkedParents: List<String>, publicKeyB64: () -> String): Boolean {
        if (!keyPublished &&
            keys.publishChildPublicKey(childId, publicKeyB64()) is AppResult.Success
        ) {
            keyPublished = true
        }
        // If a parent was removed since the last sync, rotate the key-ring so
        // their cached key can't read future data (forward secrecy), delete
        // their wrapped key, and force a re-wrap for the remaining parents.
        val current = linkedParents.toSet()
        val removed = lastLinkedParents?.minus(current).orEmpty()
        if (removed.isNotEmpty()) wraps.dropRemovedParents(childId, removed)
        lastLinkedParents = current
        slots.currentParents = current
        wraps.importRestoredRings(childId, current)
        var allWrapped = linkedParents.isNotEmpty()
        for (parentUid in linkedParents) {
            val wrapped = wraps.ensureWrappedFor(childId, parentUid)
            // A parent whose key changed is held back until approved, but must
            // not make the child fall back to unencrypted uploads.
            if (!wrapped && !wraps.isSignedOut(parentUid) &&
                pins.pending.keys.none { it.substringBefore('/') == parentUid }
            ) allWrapped = false
        }
        return allWrapped
    }

    fun clearSession() {
        lastLinkedParents = null
        keyPublished = false
    }
}
