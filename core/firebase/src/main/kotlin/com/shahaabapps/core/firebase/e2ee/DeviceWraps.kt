package com.shahaabapps.core.firebase.e2ee

import com.shahaabapps.core.common.crypto.DeviceKeyStore
import com.shahaabapps.core.common.crypto.E2ee
import com.shahaabapps.core.firebase.diagnostics.DiagnosticsLogger
import java.util.concurrent.ConcurrentHashMap

/**
 * Child side: keeps a copy of the key-ring wrapped for every trusted key of each
 * linked parent — one per Watch Dog device, plus the per-account (shared) wrap
 * older Watch Dog versions read — and merges rings handed over after a restore.
 */
internal class DeviceWraps(
    private val keys: E2eeKeyRepository,
    private val deviceKeyStore: DeviceKeyStore,
    private val ring: ChildKeyRing,
    private val pins: ParentPins,
    private val slots: SlotBinding,
    private val diagnostics: DiagnosticsLogger,
) {
    /**
     * "childId/parentUid" -> last time (ms) we confirmed a wrapped key sealed for
     * the parent's *current* device key. Lets routine syncs short-circuit, while
     * re-verifying every [VERIFY_TTL_MS] so a parent that reinstalled with a new
     * device key is re-wrapped within that window even if the child never restarts.
     */
    private val verifiedParents = ConcurrentHashMap<String, Long>()
    /**
     * Parents with no usable key at all (signed out of every phone). They can't read
     * anything, so they don't hold back encryption; when they sign in again, a fresh
     * wrap of the whole key-ring lets them read what was written meanwhile.
     */
    private val signedOutParents = ConcurrentHashMap.newKeySet<String>()
    /** Whether a parent had no phones listed at the last check. */
    private val noDevices = ConcurrentHashMap<String, Boolean>()

    /** Syncs left in which to look for a ring handed over after a restore. */
    @Volatile private var importChecksLeft = 30

    fun isSignedOut(parentUid: String): Boolean = parentUid in signedOutParents

    /** Forces every parent to be re-verified on the next sync. */
    fun clearVerified() = verifiedParents.clear()

    /** Forces [parentUid] to be re-verified on the next sync for [childId]. */
    fun clearVerified(childId: String, parentUid: String) {
        verifiedParents.remove("$childId/$parentUid")
    }

    /** Forces [parentUid] to be re-verified for every child on this phone. */
    fun clearVerifiedParent(parentUid: String) {
        verifiedParents.keys.removeAll { it.endsWith("/$parentUid") }
    }

    fun clearSession() {
        verifiedParents.clear()
        signedOutParents.clear()
        noDevices.clear()
    }

    /**
     * Parents unlinked since the last sync: rotate the key-ring so their cached key
     * can't read future data, force a re-wrap for the rest, delete their wraps and
     * forget their pins.
     */
    suspend fun dropRemovedParents(childId: String, removed: Set<String>) {
        ring.rotate()
        verifiedParents.clear()
        for (gone in removed) {
            keys.deleteWrappedKey(childId, gone)
            keys.listDeviceWrapIds(childId, gone).forEach { keys.deleteDeviceWrap(childId, gone, it) }
            pins.forgetParent(gone)
        }
    }

    /** Why [ensureWrappedFor] couldn't share with [parentUid], for diagnostics. */
    fun whyNotShared(parentUid: String): String = when {
        parentUid in signedOutParents -> "parent signed out"
        noDevices[parentUid] == true -> "parent has no phone key"
        pins.pending.keys.any { it == parentUid || it.startsWith("$parentUid/") } -> "waiting for approval on this phone"
        else -> "offline or key unreadable"
    }

    /**
     * Child, after a restore: merge the old key-ring a linked parent handed over
     * (wrapped for this install's key), so the old data stays readable. Only from a
     * linked parent, sent from one of that parent's published keys. The ring keeps
     * this install's newest key first; old keys are added after it.
     */
    suspend fun importRestoredRings(childId: String, linkedParents: Set<String>) {
        if (importChecksLeft <= 0) return
        importChecksLeft--
        val imports = keys.listRingImports(childId)
        if (imports.isEmpty()) return
        for (imp in imports) {
            val trusted = imp.parentUid in linkedParents && run {
                val fp = E2ee.fingerprint(unb64(imp.senderPubB64))
                val known = buildSet {
                    keys.readParentKeyFresh(imp.parentUid).getOrNull()?.let { add(E2ee.fingerprint(unb64(it))) }
                    keys.listParentDevicesFresh(imp.parentUid)?.forEach { add(E2ee.fingerprint(unb64(it.publicKeyB64))) }
                }
                fp in known
            }
            val handed = if (trusted) {
                runCatching { RingCodec.decode(deviceKeyStore.unwrapDataKeyFrom(unb64(imp.senderPubB64), unb64(imp.wrappedB64))) }.getOrNull()
            } else null
            if (handed != null) {
                ring.merge(handed)
                verifiedParents.clear()
                diagnostics.info("e2ee", "restored key-ring merged from parent=${imp.parentUid} keys=${handed.size}")
            } else {
                diagnostics.warn("e2ee", "ignored a handed-over key-ring parent=${imp.parentUid}")
            }
            keys.deleteRingImport(childId, imp.parentUid)
        }
    }

    suspend fun ensureWrappedFor(childId: String, parentUid: String): Boolean {
        val tag = "$childId/$parentUid"
        val now = System.currentTimeMillis()
        val lastVerified = verifiedParents[tag]
        if (lastVerified != null && now - lastVerified < VERIFY_TTL_MS) return true
        // Old Watch Dog versions read the single per-account wrap; current ones read
        // their own per-device wrap. Keep both up to date.
        // Devices first: they record phones that signed out, which the shared-key
        // check then refuses.
        val devices = ensureDeviceWraps(childId, parentUid)
        val legacy = ensureLegacyWrap(childId, parentUid)
        if (legacy || devices) {
            verifiedParents[tag] = now
            signedOutParents.remove(parentUid)
        }
        return legacy || devices
    }

    /**
     * One wrap per Watch Dog device (publicKeys/{uid}/devices/{deviceId}). A device
     * is trusted when it's the parent's first key, has the same key as the one
     * already trusted, or this phone already shared with it; any other new device
     * or changed key waits for approval on this phone. Devices the parent signed
     * out of lose their wrap, and the key-ring rotates so they can't read new data.
     */
    private suspend fun ensureDeviceWraps(childId: String, parentUid: String): Boolean {
        val devices = keys.listParentDevicesFresh(parentUid) ?: return false
        if (devices.isNotEmpty()) {
            slots.noteParentDevices(parentUid, devices.all { it.aad2 })
        }
        val hasAnyPin = pins.hasAnyPin(parentUid)
        val legacyPin = pins.pin(parentUid)
        val revoked = pins.revokedFps(parentUid)
        noDevices[parentUid] = devices.isEmpty()
        val ringBytes = RingCodec.encode(ring.get())
        val ringFp = E2ee.fingerprint(ringBytes)
        var any = false
        for (d in devices) {
            val key = "$parentUid/${d.deviceId}"
            val fp = E2ee.fingerprint(unb64(d.publicKeyB64))
            val pinned = pins.pin(key)
            val trusted = SharedKeyPolicy.deviceTrustedOnSight(fp, pinned, hasAnyPin, legacyPin, revoked) ||
                keys.getDeviceWrap(childId, parentUid, d.deviceId, fresh = true)?.parentKeyFp == fp
            if (!trusted) {
                pins.markPending(key, fp, d.model)
                continue
            }
            if (pinned != fp) pins.putPin(key, fp)
            if (fp in revoked) {
                pins.setRevoked(parentUid, pins.revokedFps(parentUid) - fp)
                diagnostics.info("e2ee", "parent phone signed back in, trusted again parent=$parentUid device=${d.deviceId}")
            }
            pins.clearPending(key)
            val existing = keys.getDeviceWrap(childId, parentUid, d.deviceId)
            if (existing == null || existing.parentKeyFp != fp || existing.ringFp != ringFp) {
                val wrapped = deviceKeyStore.wrapDataKeyFor(unb64(d.publicKeyB64), ringBytes)
                keys.putDeviceWrap(childId, parentUid, d.deviceId, b64(wrapped), ringFp, fp)
            }
            any = true
        }
        // Signed-out / removed devices: drop their wrap and rotate the ring.
        val current = devices.map { it.deviceId }.toSet()
        val gone = keys.listDeviceWrapIds(childId, parentUid).filter { it !in current }
        pins.pending.keys
            .filter { it.substringBefore('/') == parentUid && it.contains('/') && it.substringAfter('/') !in current }
            .forEach { pins.clearPending(it) }
        if (gone.isNotEmpty()) {
            val goneFps = HashSet<String>()
            gone.forEach { id ->
                val goneFp = pins.pin("$parentUid/$id")
                    ?: keys.getDeviceWrap(childId, parentUid, id, fresh = true)?.parentKeyFp
                goneFp?.let { goneFps += it }
                keys.deleteDeviceWrap(childId, parentUid, id)
                pins.removePin("$parentUid/$id")
            }
            // The shared key may still be one of these phones' keys; it is refused too.
            // A key still listed for another of the parent's phones isn't revoked.
            val stillListed = devices.mapTo(HashSet()) { E2ee.fingerprint(unb64(it.publicKeyB64)) }
            pins.setRevoked(parentUid, revoked + (goneFps - stillListed))
            ring.rotate()
            verifiedParents.clear()
            diagnostics.info("e2ee", "parent devices removed parent=$parentUid count=${gone.size}; key-ring rotated")
        }
        return any
    }

    private suspend fun ensureLegacyWrap(childId: String, parentUid: String): Boolean {
        // Key checks use the SERVER's copy: a stale offline-cache read once pinned an
        // out-of-date key and raised a false "parent's phone changed". Offline, fall
        // back to the cached key for wrapping (so encryption never stalls) but make
        // no pin decisions until the server can be checked.
        val read = keys.readParentKeyFresh(parentUid)
        val parentPubB64 = if (read.isFailure) keys.getParentPublicKey(parentUid) else read.getOrNull()
        val parentFp = parentPubB64?.let { E2ee.fingerprint(unb64(it)) }
        val shared = when {
            read.isFailure -> SharedKeyPolicy.SharedKey.Offline(parentFp)
            parentFp == null -> SharedKeyPolicy.SharedKey.Missing
            else -> SharedKeyPolicy.SharedKey.Present(parentFp)
        }
        val pinned = pins.pin(parentUid)
        val revoked = pins.revokedFps(parentUid)
        // The extra server reads are only needed when the key differs from the pin,
        // or belongs to a phone that signed out (is it back?).
        val changed = shared is SharedKeyPolicy.SharedKey.Present &&
            (parentFp in revoked || (pinned != null && pinned != parentFp))
        val action = SharedKeyPolicy.childAction(
            shared = shared,
            pinnedFp = pinned,
            revokedFps = revoked,
            sharedWrapFp = if (changed) keys.getWrappedKeyFresh(childId, parentUid)?.parentKeyFp else null,
            approvedDeviceFps = if (changed) pins.approvedDeviceFps(parentUid) else emptySet(),
            listedDeviceFps = if (changed) {
                keys.listParentDevicesFresh(parentUid)?.mapTo(HashSet()) { E2ee.fingerprint(unb64(it.publicKeyB64)) }
            } else null,
        )
        when (action) {
            SharedKeyPolicy.ChildAction.SKIP -> return false
            SharedKeyPolicy.ChildAction.DROP -> {
                dropSharedWrap(childId, parentUid)
                if (noDevices[parentUid] == true) signedOutParents += parentUid
                return false
            }
            SharedKeyPolicy.ChildAction.ASK -> {
                pins.markPending(parentUid, parentFp!!)
                return false
            }
            SharedKeyPolicy.ChildAction.PIN_AND_WRAP -> {
                pins.putPin(parentUid, parentFp!!)
                pins.clearPending(parentUid)
                if (pinned != null) diagnostics.info("e2ee", "shared parent key re-pinned (already trusted) parent=$parentUid")
            }
            SharedKeyPolicy.ChildAction.WRAP -> if (shared is SharedKeyPolicy.SharedKey.Present) {
                // The published key went back to the trusted one: nothing to approve.
                pins.clearPending(parentUid)
            }
        }
        val pub = parentPubB64!!
        val fp = parentFp!!
        slots.setParentReadsSlots(parentUid, keys.supportsSlotAad(parentUid))
        val ringBytes = RingCodec.encode(ring.get())
        val ringFp = E2ee.fingerprint(ringBytes)
        // Re-wrap when the existing wrap is missing, was sealed for a different
        // parent device key (parent reinstalled), or predates a key rotation.
        val existing = keys.getWrappedKey(childId, parentUid)
        if (existing == null || existing.parentKeyFp != fp || existing.ringFp != ringFp) {
            val wrapped = deviceKeyStore.wrapDataKeyFor(unb64(pub), ringBytes)
            keys.putWrappedKey(childId, parentUid, b64(wrapped), ringFp, fp)
        }
        return true
    }

    /**
     * The parent's shared key is gone, or belongs to a phone that signed out: delete
     * the copy of the data key sealed for it and start a new data key, so that
     * phone can't read anything written from now on.
     */
    private suspend fun dropSharedWrap(childId: String, parentUid: String) {
        pins.clearPending(parentUid)
        if (keys.getWrappedKeyFresh(childId, parentUid) == null) return
        keys.deleteWrappedKey(childId, parentUid)
        ring.rotate()
        verifiedParents.clear()
        diagnostics.info("e2ee", "shared parent key retired parent=$parentUid; key-ring rotated")
    }

    private companion object {
        /** How often the child re-confirms each parent's wrapped key is current. */
        // Short so a parent that reinstalled / rotated its device key (common on a
        // shared test device) gets its wrap refreshed within minutes, not half an
        // hour — the window during which the parent can't decrypt the child's data.
        const val VERIFY_TTL_MS = 3L * 60 * 1000
    }
}
