package com.shahaabapps.core.firebase.e2ee

import android.content.Context
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.common.crypto.DeviceKeyStore
import com.shahaabapps.core.common.crypto.E2ee
import com.shahaabapps.core.common.crypto.PinnedKeyStore
import com.shahaabapps.core.firebase.diagnostics.DiagnosticsLogger
import com.shahaabapps.core.firebase.e2ee.SlotBinding.Companion.tryOpenSlot
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Ties the device identity ([DeviceKeyStore]) to the backend key exchange
 * ([E2eeKeyRepository]) and holds the child's data key.
 *
 * Child: owns a random data key (persisted sealed under the hardware master key)
 * and wraps it for each linked parent. Parent: unwraps its copy of a child's
 * data key to decrypt that child's payloads. The private key and the plaintext
 * data key never leave the device.
 *
 * The work is split between collaborators in this package: [ChildKeyRing] (the
 * child's ring), [ParentPins] (pinned / pending / revoked parent keys),
 * [DeviceWraps] (wrapping the ring for each parent key), [SlotBinding] (AAD
 * rules), [ReaderRings] (the parent's unwrapped rings and re-sync requests) and
 * [ParentDeviceKeys] (this parent install's published keys).
 */
@Singleton
class E2eeManager @Inject constructor(
    @ApplicationContext context: Context,
    private val deviceKeyStore: DeviceKeyStore,
    private val keys: E2eeKeyRepository,
    private val pinnedKeys: PinnedKeyStore,
    private val diagnostics: DiagnosticsLogger,
) {
    private val appContext = context.applicationContext
    private val ring = ChildKeyRing(appContext, deviceKeyStore)
    private val pins = ParentPins(appContext, keys, diagnostics)
    private val slots = SlotBinding()
    private val wraps = DeviceWraps(keys, deviceKeyStore, ring, pins, slots, diagnostics)
    private val parentDevice = ParentDeviceKeys(appContext, deviceKeyStore, keys, diagnostics)
    private val cutover = EncryptionCutover(appContext)
    private val readers = ReaderRings(appContext, deviceKeyStore, keys, pinnedKeys, ring, diagnostics, parentDevice::deviceId)

    /** Last linked-parent set seen, to detect a removal and rotate. */
    @Volatile private var lastLinkedParents: Set<String>? = null

    /**
     * True once every currently-linked parent has a wrapped copy of the data key,
     * i.e. the child may safely encrypt (no parent would be locked out). Starts
     * false, so the child uploads plaintext until key exchange completes — which
     * makes the cutover to encryption automatic and non-breaking.
     */
    @Volatile var childEncryptionReady: Boolean = false
        private set

    @Volatile private var childKeyPublished = false

    // ---- child side: pinned parent keys (see ParentPins) ----

    /** Parents whose key changed and awaits approval on this phone: uid -> new fingerprint. */
    val parentKeyChanges: StateFlow<Map<String, String>> = pins.changes

    /** The email shown when this parent was approved ("" if pinned on first sight). */
    fun parentEmail(parentUid: String): String = pins.email(parentUid)

    /** The phone model of a pending device key ("" for the legacy single key). */
    fun pendingDeviceModel(changeKey: String): String = pins.pendingDeviceModel(changeKey)

    /** Pin [parentUid]'s current key now (called when the child approves the parent). */
    suspend fun pinParentKey(parentUid: String, email: String) = withContext(Dispatchers.Default) {
        pins.pinParent(parentUid, email)
    }

    /** The child's phone approved [parentUid]'s new key: pin it and share again. */
    fun approveParentKeyChange(changeKey: String) {
        val uid = pins.approve(changeKey) ?: return
        wraps.clearVerifiedParent(uid)
    }

    fun myPublicKeyB64(): String = b64(deviceKeyStore.publicKey())
    fun myFingerprint(): String = deviceKeyStore.publicKeyFingerprint()

    // ---- child side ----

    /** The child's key-ring (newest first), generated and persisted (sealed) on first use. */
    fun childKeyring(): List<ByteArray> = ring.get()

    /** The current encryption key (newest in the ring). */
    fun childDataKey(): ByteArray = childKeyring().first()

    /** Parent side: record a child's capability (from its plaintext status flags). */
    fun noteChildReadsSlots(childId: String, reads: Boolean) = slots.noteChildReadsSlots(childId, reads)

    /** Whether [childId]'s readers refuse plaintext fallbacks (see [EncryptionCutover]). */
    fun encryptionActive(childId: String): Boolean = cutover.isActive(childId)

    /** Mark the encryption cutover for [childId] (called by the migrator when done). */
    fun markEncryptionCutover(childId: String) = cutover.mark(childId)

    /**
     * Publish the child public key and ensure every linked parent has a wrapped
     * copy of the data key. Safe to call repeatedly; a parent whose public key
     * isn't published yet is simply retried on the next call.
     */
    suspend fun syncChildKeys(childId: String, linkedParents: List<String>) =
        withContext(Dispatchers.Default) {
            // EC key-gen / ECDH / file I/O — keep off the main thread. Safe to call
            // often (e.g. on every child snapshot): publishing is done once and
            // already-wrapped parents short-circuit, so a parent that publishes its
            // key late is still picked up on a later call without write amplification.
            if (!childKeyPublished &&
                keys.publishChildPublicKey(childId, myPublicKeyB64()) is AppResult.Success
            ) {
                childKeyPublished = true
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
            childEncryptionReady = allWrapped
            // Defense-in-depth: once this child has been fully ready, its own
            // enforcement reads refuse plaintext too (the child doesn't run the
            // parent-side migrator). Sticky — it only ever reads its own data.
            if (allWrapped) markEncryptionCutover(childId)
        }

    /**
     * The data key to encrypt with, or null if it isn't safe to encrypt yet.
     *
     * Normally gated on [childEncryptionReady] so a capture is never encrypted
     * before every linked parent can read it (the parent would otherwise see an
     * undecryptable blob). Once the fleet has finished key exchange — verified on
     * real devices — flipping [ENCRYPT_ONLY] to true removes the plaintext-write
     * fallback entirely (the P6 cutover): writers then always encrypt.
     *
     * Read paths intentionally stay dual-read regardless, so plaintext history
     * written before the cutover remains viewable ("encrypt new data only").
     */
    fun encryptionKeyIfReady(): ByteArray? =
        if (ENCRYPT_ONLY || childEncryptionReady) childDataKey() else null

    /**
     * Child: seal a coordinate pair into a base64 blob, or null if it isn't safe
     * to encrypt yet (caller then stores plaintext). Coordinates pack to 16 bytes.
     */
    fun sealCoords(childId: String, lat: Double, lng: Double, slot: String? = null): String? {
        val key = encryptionKeyIfReady() ?: return null
        val packed = ByteBuffer.allocate(16).putDouble(lat).putDouble(lng).array()
        return b64(E2ee.sealPayload(key, packed, slots.writerAad(childId, writerIsChild = true, slot)))
    }

    /** Child: seal raw bytes (e.g. a screenshot) under the current key, or null if not ready. */
    fun sealBytesIfReady(childId: String, bytes: ByteArray, slot: String? = null): ByteArray? =
        encryptionKeyIfReady()?.let { E2ee.sealPayload(it, bytes, slots.writerAad(childId, writerIsChild = true, slot)) }

    /** Parent: decrypt raw bytes, warming + trying the child's key-ring; null if unavailable. */
    suspend fun openBytes(childId: String, viewerUid: String?, blob: ByteArray, slot: String? = null): ByteArray? {
        warmReaderKey(childId, viewerUid)
        return tryOpenSlot(readers.readerRing(childId, viewerUid), blob, childId, slot).also {
            if (it == null) {
                diagnostics.info("e2ee", "bytes decrypt miss (no key) child=$childId viewer=$viewerUid")
                readers.maybeRequestResync(childId, viewerUid)
            }
        }
    }

    /** Child: reader uids currently asking for a re-wrap. */
    fun resyncRequests(childId: String): Flow<List<String>> = keys.observeResyncRequests(childId)

    /** Child: re-wrap the data key for [parentUid] immediately and clear the request. */
    suspend fun honorResync(childId: String, parentUid: String) = withContext(Dispatchers.Default) {
        wraps.clearVerified(childId, parentUid)
        if (wraps.ensureWrappedFor(childId, parentUid)) {
            keys.clearResync(childId, parentUid)
            diagnostics.info("e2ee", "re-shared with parent=$parentUid")
        } else {
            // It used to give up silently, so a parent's repeated asks had no visible cause.
            diagnostics.warn("e2ee", "re-share with parent=$parentUid not done: ${wraps.whyNotShared(parentUid)}")
        }
    }

    /** Parent: decrypt a coordinate blob using the already-cached key-ring; null if unavailable. */
    fun openCoordsCached(childId: String, sealedB64: String, slot: String? = null): Pair<Double, Double>? {
        val raw = tryOpenSlot(readers.cached(childId), unb64(sealedB64), childId, slot)
        if (raw == null) {
            // Like other reads: a miss may mean the child moved to a newer key-ring
            // (rotation, restore), so fetch it instead of showing no location forever.
            readers.maybeRequestResync(childId, readers.parentViewerUid)
            return null
        }
        return runCatching {
            val bb = ByteBuffer.wrap(raw)
            bb.double to bb.double
        }.getOrNull()
    }

    /** Parent: ensure this child's key-ring is loaded/cached (call before reading encrypted docs). */
    suspend fun warmDataKey(childId: String, parentUid: String) {
        dataKeyForChild(childId, parentUid, null)
    }

    // ---- generic reader/writer-aware payloads (for data both sides read, e.g. geofences) ----

    /**
     * Seal an arbitrary string for [childId]'s data. [writerUid] picks the key:
     * the child uses its own (ready-gated) data key; a parent uses its unwrapped
     * copy. Returns null when encryption isn't possible yet (store plaintext).
     */
    suspend fun sealString(childId: String, writerUid: String?, plaintext: String, slot: String? = null): String? =
        withContext(Dispatchers.Default) {
            // Encrypt with the newest key (ring[0]); the child uses its ready-gated
            // key, a parent its unwrapped ring's newest entry.
            val key: ByteArray? = if (writerUid == childId) encryptionKeyIfReady()
            else writerUid?.let { dataKeyForChild(childId, it, null)?.firstOrNull() }
            key?.let {
                b64(E2ee.sealPayload(it, plaintext.toByteArray(Charsets.UTF_8), slots.writerAad(childId, writerUid == childId, slot)))
            }
        }

    /** Ensure the key-ring for reading [childId] is cached, whichever side this device is. */
    suspend fun warmReaderKey(childId: String, viewerUid: String?) {
        withContext(Dispatchers.Default) {
            if (viewerUid != null && viewerUid == childId) childKeyring()
            else viewerUid?.let { dataKeyForChild(childId, it, null) }
        }
    }

    /** Decrypt a string sealed for [childId], using the already-cached key-ring; null if unavailable. */
    fun openStringCached(childId: String, viewerUid: String?, sealedB64: String, slot: String? = null): String? {
        val ring = readers.readerRing(childId, viewerUid)
        val raw = tryOpenSlot(ring, unb64(sealedB64), childId, slot)
        if (raw == null) {
            // Say which miss it was: the keys not loaded yet (a race, harmless) or
            // loaded but none opening this data (stale key or wrong label). "no key"
            // alone left weeks of repeats undiagnosable.
            val why = if (ring == null) "keys not loaded" else "no key of ${ring.size} opens it"
            diagnostics.info("e2ee", "string decrypt miss ($why) slot=${slot ?: "-"} child=$childId viewer=$viewerUid")
            readers.maybeRequestResync(childId, viewerUid)
            return null
        }
        return runCatching { String(raw, Charsets.UTF_8) }.getOrNull()
    }

    // ---- parent side ----

    /** Publish this parent's public key so children can wrap their data key for it. */
    suspend fun publishParentKey(parentUid: String) = withContext(Dispatchers.Default) {
        parentDevice.publish(parentUid)
    }

    /**
     * Parent signing out: remove this device's key so children stop sharing with it.
     * If the shared key (still read by older app versions) is this phone's, hand it
     * to the parent's most recent other phone, or delete it when none is left.
     */
    suspend fun unpublishDevice(parentUid: String) = parentDevice.unpublish(parentUid)

    /** This install's stable device id (one Watch Dog install = one device key). */
    fun deviceId(): String = parentDevice.deviceId()

    /** Parent, restoring a reinstalled Shield: this phone's copy of the child's ring, read fresh. */
    suspend fun ringForRestore(childId: String, parentUid: String): List<ByteArray>? =
        readers.ringForRestore(childId, parentUid)

    /** Parent: hand [ring] to the reinstalled install, wrapped for its new key [newChildPubB64]. */
    suspend fun handRingToRestoredChild(
        childId: String, parentUid: String, newChildPubB64: String, ring: List<ByteArray>,
    ): Boolean = readers.handRingToRestoredChild(childId, parentUid, newChildPubB64, ring)

    /** Parent: the restore didn't happen; drop the handed-over ring. */
    suspend fun cancelRingHandoff(childId: String, parentUid: String) = readers.cancelRingHandoff(childId, parentUid)

    /** Pin a child's public key captured out-of-band from its pairing QR. */
    suspend fun pinChildKey(childId: String, childPublicKeyB64: String) {
        pinnedKeys.pin(childId, childPublicKeyB64)
        readers.forget(childId) // re-derive against the verified key next read
    }

    /** True once this child's key has been verified out-of-band (via a QR scan). */
    fun observeChildKeyVerified(childId: String) = pinnedKeys.observePinnedKey(childId)

    /**
     * Unwrap this parent's copy of [childId]'s key-ring, or null if it hasn't been
     * wrapped yet. [childPublicKeyB64] should come from the pairing QR when available.
     */
    suspend fun dataKeyForChild(
        childId: String,
        parentUid: String,
        childPublicKeyB64: String?,
    ): List<ByteArray>? = readers.dataKeyForChild(childId, parentUid, childPublicKeyB64)

    /**
     * Parent: manually reconcile the secure link for [childId] — drop the cached
     * key-ring and ask the child to re-wrap its data key for this device now. Used
     * by the "Reconcile" button when encrypted data (location/history) won't open,
     * e.g. after a reinstall rotated this device's key. The child must be online to
     * honour it; the next read picks up the fresh wrap.
     */
    suspend fun reconcileAsParent(childId: String, parentUid: String) {
        readers.forget(childId)
        readers.resetResyncThrottle(childId, parentUid)
        runCatching { keys.requestResync(childId, parentUid) }
        runCatching { warmDataKey(childId, parentUid) }
    }

    /**
     * Child: manually re-publish this device's public key and re-wrap the data key
     * for all [linkedParents] immediately, bypassing the periodic TTL. Used by the
     * child's "Re-sync security" button to unstick a parent that can't decrypt.
     */
    suspend fun reconcileAsChild(childId: String, linkedParents: List<String>) {
        wraps.clearVerified()
        childKeyPublished = false
        syncChildKeys(childId, linkedParents)
    }

    /**
     * Drop in-memory session key material on sign-out, so a different account
     * signing in on the same device starts clean. The device identity keypair
     * (per-device, not per-account) is intentionally kept.
     */
    fun clearSession() {
        readers.clearSession()
        wraps.clearSession()
        lastLinkedParents = null
        childKeyPublished = false
        childEncryptionReady = false
    }

    companion object {
        const val PARENT_PINS_PREFS = "e2ee_parent_pins"
        const val PENDING_PREFIX = "pending:"

        /**
         * P6 encrypt-only cutover. Keep false until every active device has
         * completed key exchange (verified on real hardware); flipping it true
         * makes child writers stop emitting plaintext. One-way for new data — do
         * not flip without that verification.
         */
        const val ENCRYPT_ONLY = false
    }
}
