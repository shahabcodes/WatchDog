package com.shahaabapps.core.firebase.e2ee

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.common.runCatchingResult
import com.shahaabapps.core.firebase.e2ee.E2eeKeyPaths.CHILDREN
import com.shahaabapps.core.firebase.e2ee.E2eeKeyPaths.E2EE_KEYS
import com.shahaabapps.core.firebase.e2ee.E2eeKeyPaths.FIELD_AAD2
import com.shahaabapps.core.firebase.e2ee.E2eeKeyPaths.FIELD_PUBLIC_KEY
import com.shahaabapps.core.firebase.e2ee.E2eeKeyPaths.KEY_RESYNC
import com.shahaabapps.core.firebase.e2ee.E2eeKeyPaths.PUBLIC_KEYS
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

/**
 * Stores and exchanges E2EE public keys and wrapped data keys. Only public keys
 * and per-parent *wrapped* (encrypted) data keys ever touch the backend — never
 * a private key or a plaintext data key.
 *
 * Layout:
 *  - `publicKeys/{uid}`                          — a device public key (b64), for
 *    both children and parents; a key directory readable by any signed-in user
 *    (public keys aren't secret) and writable only by its owner.
 *  - `children/{childId}/e2eeKeys/{parentUid}`   — { wrapped, ringFp, parentKeyFp, updatedAt }
 *  - `publicKeys/{uid}/devices/{deviceId}`       — one key per Watch Dog install, so a
 *    parent signed in on several devices doesn't overwrite one shared key.
 *  - `children/{childId}/e2eeKeys/{parentUid}/devices/{deviceId}` — the data key
 *    wrapped for that one device.
 *
 * The per-device and restore calls are declared in [E2eeDeviceKeyRepository].
 */
interface E2eeKeyRepository : E2eeDeviceKeyRepository {
    suspend fun publishChildPublicKey(childId: String, publicKeyB64: String): AppResult<Unit>
    suspend fun publishParentPublicKey(parentUid: String, publicKeyB64: String): AppResult<Unit>
    /** Parent: remove the shared key (the last of their phones signed out). */
    suspend fun deleteParentPublicKey(parentUid: String): AppResult<Unit>

    /** [cacheOnly]: what this phone already has, without asking the server. */
    suspend fun getChildPublicKey(childId: String, cacheOnly: Boolean = false): String?
    suspend fun getParentPublicKey(parentUid: String): String?

    /** Whether [uid]'s app reads slot-bound (per-document) payloads. */
    suspend fun supportsSlotAad(uid: String): Boolean
    fun observeParentPublicKey(parentUid: String): Flow<String?>

    suspend fun putWrappedKey(
        childId: String,
        parentUid: String,
        wrappedB64: String,
        ringFp: String,
        parentKeyFp: String,
    ): AppResult<Unit>

    suspend fun getWrappedKey(childId: String, parentUid: String, cacheOnly: Boolean = false): WrappedKey?

    /**
     * The parent's published key and the existing wrap, read from the SERVER (never
     * the offline cache), for key-change checks. The key read fails when the server
     * can't be reached, and succeeds with null when the parent has no key; the wrap
     * read is null in either case.
     */
    suspend fun readParentKeyFresh(parentUid: String): Result<String?>
    suspend fun getWrappedKeyFresh(childId: String, parentUid: String): WrappedKey?
    fun observeWrappedKey(childId: String, parentUid: String): Flow<WrappedKey?>
    suspend fun deleteWrappedKey(childId: String, parentUid: String): AppResult<Unit>

    /**
     * A reader (parent/viewer) that can't decrypt asks the child to re-wrap the
     * data key for it now, instead of waiting for the child's next periodic sync.
     * `children/{childId}/keyResync/{parentUid}`.
     */
    suspend fun requestResync(childId: String, parentUid: String): AppResult<Unit>
    /** Child: observe the set of reader uids currently asking for a re-wrap. */
    fun observeResyncRequests(childId: String): Flow<List<String>>
    /** Child: clear a request once it has been honoured. */
    suspend fun clearResync(childId: String, parentUid: String): AppResult<Unit>
}

/** A key-ring a parent handed to this install after a restore. */
data class RingImport(val parentUid: String, val wrappedB64: String, val senderPubB64: String)

/** One Watch Dog install's published key. */
data class ParentDevice(
    val deviceId: String,
    val publicKeyB64: String,
    val aad2: Boolean,
    val model: String,
    val updatedAt: Long,
)

/**
 * A child's key-ring encrypted (wrapped) for one parent. [ringFp] fingerprints
 * the ring contents, so the child re-wraps after a key rotation; [parentKeyFp]
 * fingerprints the parent device key it was sealed for, so the child re-wraps
 * when a parent reinstalls with a new key.
 */
data class WrappedKey(
    val wrappedB64: String,
    val ringFp: String,
    val parentKeyFp: String = "",
)

class FirebaseE2eeKeyRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
) : E2eeKeyRepository, E2eeDeviceKeyRepository by FirebaseE2eeDeviceKeyRepository(firestore) {

    override suspend fun publishChildPublicKey(childId: String, publicKeyB64: String): AppResult<Unit> =
        publishPublicKey(childId, publicKeyB64)

    override suspend fun publishParentPublicKey(parentUid: String, publicKeyB64: String): AppResult<Unit> =
        publishPublicKey(parentUid, publicKeyB64)

    override suspend fun deleteParentPublicKey(parentUid: String): AppResult<Unit> =
        runCatchingResult { firestore.collection(PUBLIC_KEYS).document(parentUid).delete().await() }

    private suspend fun publishPublicKey(uid: String, publicKeyB64: String): AppResult<Unit> =
        runCatchingResult {
            firestore.collection(PUBLIC_KEYS).document(uid)
                // aad2: this app reads payloads bound to their document (slot).
                .set(mapOf(FIELD_PUBLIC_KEY to publicKeyB64, FIELD_AAD2 to true), SetOptions.merge()).await()
        }

    override suspend fun getChildPublicKey(childId: String, cacheOnly: Boolean): String? =
        if (!cacheOnly) getPublicKey(childId) else runCatching {
            firestore.collection(PUBLIC_KEYS).document(childId).get(Source.CACHE).await().getString(FIELD_PUBLIC_KEY)
        }.getOrNull()?.ifBlank { null }

    override suspend fun getParentPublicKey(parentUid: String): String? = getPublicKey(parentUid)

    override suspend fun supportsSlotAad(uid: String): Boolean = runCatching {
        firestore.collection(PUBLIC_KEYS).document(uid).get().await().getBoolean(FIELD_AAD2) == true
    }.getOrDefault(false)

    private suspend fun getPublicKey(uid: String): String? = runCatching {
        firestore.collection(PUBLIC_KEYS).document(uid).get().await().getString(FIELD_PUBLIC_KEY)
    }.getOrNull()?.ifBlank { null }

    override fun observeParentPublicKey(parentUid: String): Flow<String?> = callbackFlow {
        val reg = firestore.collection(PUBLIC_KEYS).document(parentUid)
            .addSnapshotListener { snap, err ->
                if (err != null) { trySend(null); return@addSnapshotListener }
                trySend(snap?.getString(FIELD_PUBLIC_KEY)?.ifBlank { null })
            }
        awaitClose { reg.remove() }
    }

    override suspend fun putWrappedKey(
        childId: String,
        parentUid: String,
        wrappedB64: String,
        ringFp: String,
        parentKeyFp: String,
    ): AppResult<Unit> = runCatchingResult {
        wrappedDoc(childId, parentUid).set(
            mapOf(
                "wrapped" to wrappedB64,
                "ringFp" to ringFp,
                "parentKeyFp" to parentKeyFp,
                "updatedAt" to System.currentTimeMillis(),
            ),
        ).await()
    }

    override suspend fun readParentKeyFresh(parentUid: String): Result<String?> = runCatching {
        firestore.collection(PUBLIC_KEYS).document(parentUid)
            .get(Source.SERVER).await().getString(FIELD_PUBLIC_KEY)?.ifBlank { null }
    }

    override suspend fun getWrappedKeyFresh(childId: String, parentUid: String): WrappedKey? = runCatching {
        val doc = wrappedDoc(childId, parentUid).get(Source.SERVER).await()
        val wrapped = doc.getString("wrapped") ?: return@runCatching null
        WrappedKey(wrapped, doc.getString("ringFp") ?: "", doc.getString("parentKeyFp") ?: "")
    }.getOrNull()

    override suspend fun getWrappedKey(childId: String, parentUid: String, cacheOnly: Boolean): WrappedKey? = runCatching {
        val ref = wrappedDoc(childId, parentUid)
        val doc = if (cacheOnly) ref.get(Source.CACHE).await() else ref.get().await()
        val wrapped = doc.getString("wrapped") ?: return@runCatching null
        WrappedKey(wrapped, doc.getString("ringFp") ?: "", doc.getString("parentKeyFp") ?: "")
    }.getOrNull()

    override fun observeWrappedKey(childId: String, parentUid: String): Flow<WrappedKey?> = callbackFlow {
        val reg = wrappedDoc(childId, parentUid).addSnapshotListener { snap, err ->
            if (err != null || snap == null) { trySend(null); return@addSnapshotListener }
            val wrapped = snap.getString("wrapped")
            trySend(
                if (wrapped == null) null
                else WrappedKey(wrapped, snap.getString("ringFp") ?: "", snap.getString("parentKeyFp") ?: ""),
            )
        }
        awaitClose { reg.remove() }
    }

    override suspend fun deleteWrappedKey(childId: String, parentUid: String): AppResult<Unit> =
        runCatchingResult { wrappedDoc(childId, parentUid).delete().await() }

    override suspend fun requestResync(childId: String, parentUid: String): AppResult<Unit> =
        runCatchingResult {
            resyncDoc(childId, parentUid).set(mapOf("at" to System.currentTimeMillis())).await()
        }

    override fun observeResyncRequests(childId: String): Flow<List<String>> = callbackFlow {
        val reg = firestore.collection(CHILDREN).document(childId).collection(KEY_RESYNC)
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null) { trySend(emptyList()); return@addSnapshotListener }
                trySend(snap.documents.map { it.id })
            }
        awaitClose { reg.remove() }
    }

    override suspend fun clearResync(childId: String, parentUid: String): AppResult<Unit> =
        runCatchingResult { resyncDoc(childId, parentUid).delete().await() }

    private fun wrappedDoc(childId: String, parentUid: String) =
        firestore.collection(CHILDREN).document(childId)
            .collection(E2EE_KEYS).document(parentUid)

    private fun resyncDoc(childId: String, parentUid: String) =
        firestore.collection(CHILDREN).document(childId)
            .collection(KEY_RESYNC).document(parentUid)
}
