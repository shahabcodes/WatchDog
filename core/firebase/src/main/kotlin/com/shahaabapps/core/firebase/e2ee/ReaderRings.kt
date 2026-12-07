package com.shahaabapps.core.firebase.e2ee

import android.content.Context
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.common.crypto.DeviceKeyStore
import com.shahaabapps.core.common.crypto.PinnedKeyStore
import com.shahaabapps.core.firebase.diagnostics.DiagnosticsLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * Reader side (mostly the parent): unwrapped copies of children's key-rings,
 * trust-on-first-use checks of the child's key, throttled re-sync requests on a
 * decrypt miss, and handing a ring over to a restored child.
 */
internal class ReaderRings(
    private val appContext: Context,
    private val deviceKeyStore: DeviceKeyStore,
    private val keys: E2eeKeyRepository,
    private val pinnedKeys: PinnedKeyStore,
    private val childRing: ChildKeyRing,
    private val diagnostics: DiagnosticsLogger,
    /** This install's stable device id. */
    private val deviceId: () -> String,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    /** Throttles parent-side re-sync requests per child so a read burst sends one. */
    private val lastResyncRequest = ConcurrentHashMap<String, Long>()

    /** The parent account reading on this phone (for re-fetching a key-ring after a miss). */
    @Volatile var parentViewerUid: String? = null
        private set

    /** Parent-side cache of unwrapped key-rings, keyed by childId. */
    private val parentRingCache = ConcurrentHashMap<String, List<ByteArray>>()

    /** The already-cached parent copy of [childId]'s ring, if any. */
    fun cached(childId: String): List<ByteArray>? = parentRingCache[childId]

    /** Drops the cached ring for [childId] (re-derived on the next read). */
    fun forget(childId: String) {
        parentRingCache.remove(childId)
    }

    /** Lets the next decrypt miss for [childId] / [viewerUid] ask again straight away. */
    fun resetResyncThrottle(childId: String, viewerUid: String) {
        lastResyncRequest.remove("$childId/$viewerUid")
    }

    fun clearSession() {
        parentViewerUid = null
        parentRingCache.clear()
    }

    /** The ring a reader opens with: the child's own on the child, else the parent's copy. */
    fun readerRing(childId: String, viewerUid: String?): List<ByteArray>? =
        if (viewerUid != null && viewerUid == childId) childRing.cached else parentRingCache[childId]

    /**
     * A reader that can't decrypt asks the child to re-wrap the data key for it now
     * (self-heal when a parent's device key rotated). Throttled per child so a read
     * burst sends a single request; no-op when this device IS the child.
     */
    fun maybeRequestResync(childId: String, viewerUid: String?) {
        if (viewerUid == null || viewerUid == childId) return
        val tag = "$childId/$viewerUid"
        val now = System.currentTimeMillis()
        if (now - (lastResyncRequest[tag] ?: 0L) < RESYNC_THROTTLE_MS) return
        lastResyncRequest[tag] = now
        diagnostics.warn("e2ee", "decrypt miss; asking child to re-share and refreshing key child=$childId viewer=$viewerUid")
        scope.launch {
            runCatching { keys.requestResync(childId, viewerUid) }
            // The child may have re-wrapped a newer key-ring (a key rotation, or a
            // restored phone's new key): re-derive it, but keep using the cached copy
            // until the new one is in hand. Removing it first left a gap in which
            // anything read (the dashboard's location, after visiting Apps) couldn't
            // be opened and showed as missing until the child next wrote it.
            runCatching { loadRing(childId, viewerUid, null) }.getOrNull()?.let { parentRingCache[childId] = it }
        }
    }

    /**
     * Unwrap this parent's copy of [childId]'s key-ring, or null if it hasn't been
     * wrapped yet (e.g. the child hasn't come online since pairing).
     * [childPublicKeyB64] should come from the pairing QR when available (most
     * trustworthy), else the published child key.
     */
    suspend fun dataKeyForChild(
        childId: String,
        parentUid: String,
        childPublicKeyB64: String?,
    ): List<ByteArray>? {
        parentViewerUid = parentUid
        parentRingCache[childId]?.let { return it }
        return loadRing(childId, parentUid, childPublicKeyB64)?.also { parentRingCache[childId] = it }
    }

    /** Reads and unwraps [childId]'s key-ring from the server, ignoring the cache. */
    private suspend fun loadRing(
        childId: String,
        parentUid: String,
        childPublicKeyB64: String?,
    ): List<ByteArray>? {
        return withContext(Dispatchers.Default) {
            // This device's own wrap first; the per-account wrap for older Shields.
            val candidates = listOfNotNull(
                keys.getDeviceWrap(childId, parentUid, deviceId()),
                keys.getWrappedKey(childId, parentUid),
            )
            if (candidates.isEmpty()) return@withContext null
            // Trust-on-first-use: record the first backend key seen and alert if it
            // later changes under us (possible key substitution / unverified rotation).
            val backendPub = keys.getChildPublicKey(childId)
            if (backendPub != null) detectChildKeyChange(childId, backendPub)
            // Prefer the out-of-band pinned key (verified via QR); fall back to the
            // caller-supplied key, then the backend-published key (trust-on-first-use).
            val childPub = pinnedKeys.getPinnedKey(childId)
                ?: childPublicKeyB64
                ?: backendPub
                ?: return@withContext null
            candidates.firstNotNullOfOrNull { wrapped ->
                runCatching {
                    RingCodec.decode(deviceKeyStore.unwrapDataKeyFrom(unb64(childPub), unb64(wrapped.wrappedB64)))
                }.getOrNull()
            }
        }
    }

    /**
     * Trust-on-first-use key-change detection: records the first backend-published
     * child key, and on a later change logs a warning and drops any now-stale QR
     * pin so the parent is re-prompted to verify. Decryption still proceeds (a
     * legitimate reinstall rotates the key), but the verified badge is withdrawn.
     */
    private suspend fun detectChildKeyChange(childId: String, backendPubB64: String) {
        // A restore this phone did: the reinstalled install's key (from its QR) is
        // expected; pin it once the child has published it.
        if (restorePins().getString(childId, null) == backendPubB64) {
            pinnedKeys.pin(childId, backendPubB64)
            pinnedKeys.putSeenKey(childId, backendPubB64)
            restorePins().edit().remove(childId).apply()
            return
        }
        val seen = pinnedKeys.getSeenKey(childId)
        if (seen == null) {
            pinnedKeys.putSeenKey(childId, backendPubB64)
            return
        }
        if (seen != backendPubB64) {
            diagnostics.warn("e2ee", "child public key changed child=$childId")
            pinnedKeys.putSeenKey(childId, backendPubB64)
            val pinned = pinnedKeys.getPinnedKey(childId)
            if (pinned != null && pinned != backendPubB64) pinnedKeys.unpin(childId)
        }
    }

    /**
     * Parent, restoring a reinstalled Shield as [childId]: this phone's copy of the
     * child's key-ring, read fresh from the server. Null if it can't be read.
     */
    suspend fun ringForRestore(childId: String, parentUid: String): List<ByteArray>? {
        parentRingCache.remove(childId)
        val ring = dataKeyForChild(childId, parentUid, null)
        if (ring == null) diagnostics.warn("restore", "no key-ring for child=$childId on this phone device=${deviceId()}")
        else diagnostics.info("restore", "key-ring read child=$childId keys=${ring.size}")
        return ring
    }

    /**
     * Parent: hand [ring] (the child's old key-ring) to the reinstalled install,
     * wrapped for its new key [newChildPubB64] from the QR, so it can keep reading
     * and extending the old data. The new key is pinned once the child publishes it.
     */
    suspend fun handRingToRestoredChild(
        childId: String, parentUid: String, newChildPubB64: String, ring: List<ByteArray>,
    ): Boolean = withContext(Dispatchers.Default) {
        val wrapped = deviceKeyStore.wrapDataKeyFor(unb64(newChildPubB64), RingCodec.encode(ring))
        val ok = keys.putRingImport(childId, parentUid, b64(wrapped), b64(deviceKeyStore.publicKey())) is AppResult.Success
        if (ok) restorePins().edit().putString(childId, newChildPubB64).apply()
        diagnostics.info("restore", "key-ring handed over child=$childId ok=$ok")
        ok
    }

    /** Parent: the restore didn't happen; drop the handed-over ring. */
    suspend fun cancelRingHandoff(childId: String, parentUid: String) {
        keys.deleteRingImport(childId, parentUid)
        restorePins().edit().remove(childId).apply()
    }

    private fun restorePins() = appContext.getSharedPreferences(RESTORE_PINS_PREFS, Context.MODE_PRIVATE)

    private companion object {
        const val RESTORE_PINS_PREFS = "e2ee_restore_pins"
        const val RESYNC_THROTTLE_MS = 60L * 1000 // at most one re-sync request per child per minute
    }
}
