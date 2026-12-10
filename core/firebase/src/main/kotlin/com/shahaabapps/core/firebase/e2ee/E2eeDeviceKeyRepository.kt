package com.shahaabapps.core.firebase.e2ee

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.common.runCatchingResult
import com.shahaabapps.core.firebase.e2ee.E2eeKeyPaths.CHILDREN
import com.shahaabapps.core.firebase.e2ee.E2eeKeyPaths.DEVICES
import com.shahaabapps.core.firebase.e2ee.E2eeKeyPaths.E2EE_KEYS
import com.shahaabapps.core.firebase.e2ee.E2eeKeyPaths.FIELD_AAD2
import com.shahaabapps.core.firebase.e2ee.E2eeKeyPaths.FIELD_PUBLIC_KEY
import com.shahaabapps.core.firebase.e2ee.E2eeKeyPaths.PUBLIC_KEYS
import com.shahaabapps.core.firebase.e2ee.E2eeKeyPaths.RING_IMPORT
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * The per-device half of [E2eeKeyRepository]: one published key per Watch Dog
 * install, the ring wrapped for each of them, and the ring handed to a
 * reinstalled install.
 */
interface E2eeDeviceKeyRepository {
    // ---- per-device keys ----
    suspend fun publishParentDevice(parentUid: String, deviceId: String, publicKeyB64: String, model: String): AppResult<Unit>
    suspend fun deleteParentDevice(parentUid: String, deviceId: String): AppResult<Unit>
    /** The parent's devices, from the server; null when the server can't be reached. */
    suspend fun listParentDevicesFresh(parentUid: String): List<ParentDevice>?
    fun observeParentDevices(parentUid: String): Flow<List<ParentDevice>>
    suspend fun putDeviceWrap(
        childId: String,
        parentUid: String,
        deviceId: String,
        wrappedB64: String,
        ringFp: String,
        parentKeyFp: String,
    ): AppResult<Unit>
    suspend fun getDeviceWrap(
        childId: String,
        parentUid: String,
        deviceId: String,
        fresh: Boolean = false,
        cacheOnly: Boolean = false,
    ): WrappedKey?
    suspend fun deleteDeviceWrap(childId: String, parentUid: String, deviceId: String): AppResult<Unit>
    /** Device ids that currently have a wrap under this parent (for clean-up). */
    suspend fun listDeviceWrapIds(childId: String, parentUid: String): List<String>

    // ---- restore: the old key-ring handed to a reinstalled install ----
    suspend fun putRingImport(childId: String, parentUid: String, wrappedB64: String, senderPubB64: String): AppResult<Unit>
    suspend fun listRingImports(childId: String): List<RingImport>
    suspend fun deleteRingImport(childId: String, parentUid: String): AppResult<Unit>
}

/** Firestore paths and fields shared by the key repositories. */
internal object E2eeKeyPaths {
    const val MAX_MODEL_CHARS = 60
    const val CHILDREN = "children"
    const val PUBLIC_KEYS = "publicKeys"
    const val E2EE_KEYS = "e2eeKeys"
    const val KEY_RESYNC = "keyResync"
    const val FIELD_PUBLIC_KEY = "e2ePublicKey"
    const val FIELD_AAD2 = "aad2"
    const val DEVICES = "devices"
    const val RING_IMPORT = "ringImport"
}

internal class FirebaseE2eeDeviceKeyRepository(
    private val firestore: FirebaseFirestore,
) : E2eeDeviceKeyRepository {

    private fun wrappedDoc(childId: String, parentUid: String) =
        firestore.collection(CHILDREN).document(childId)
            .collection(E2EE_KEYS).document(parentUid)

    private fun deviceDoc(parentUid: String, deviceId: String) =
        firestore.collection(PUBLIC_KEYS).document(parentUid).collection(DEVICES).document(deviceId)

    private fun deviceWrapDoc(childId: String, parentUid: String, deviceId: String) =
        wrappedDoc(childId, parentUid).collection(DEVICES).document(deviceId)

    override suspend fun publishParentDevice(parentUid: String, deviceId: String, publicKeyB64: String, model: String): AppResult<Unit> =
        runCatchingResult {
            deviceDoc(parentUid, deviceId).set(
                mapOf(
                    FIELD_PUBLIC_KEY to publicKeyB64,
                    FIELD_AAD2 to true,
                    "model" to model.take(E2eeKeyPaths.MAX_MODEL_CHARS),
                    "updatedAt" to System.currentTimeMillis(),
                ),
            ).await()
        }

    override suspend fun deleteParentDevice(parentUid: String, deviceId: String): AppResult<Unit> =
        runCatchingResult { deviceDoc(parentUid, deviceId).delete().await() }

    private fun DocumentSnapshot.toParentDevice(): ParentDevice? {
        val key = getString(FIELD_PUBLIC_KEY)?.ifBlank { null } ?: return null
        return ParentDevice(id, key, getBoolean(FIELD_AAD2) == true, getString("model").orEmpty(), getLong("updatedAt") ?: 0L)
    }

    override suspend fun listParentDevicesFresh(parentUid: String): List<ParentDevice>? = runCatching {
        firestore.collection(PUBLIC_KEYS).document(parentUid).collection(DEVICES)
            .get(Source.SERVER).await()
            .documents.mapNotNull { it.toParentDevice() }
    }.getOrNull()

    override fun observeParentDevices(parentUid: String): Flow<List<ParentDevice>> = callbackFlow {
        val reg = firestore.collection(PUBLIC_KEYS).document(parentUid).collection(DEVICES)
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null) return@addSnapshotListener
                trySend(snap.documents.mapNotNull { it.toParentDevice() })
            }
        awaitClose { reg.remove() }
    }

    override suspend fun putDeviceWrap(
        childId: String, parentUid: String, deviceId: String, wrappedB64: String, ringFp: String, parentKeyFp: String,
    ): AppResult<Unit> = runCatchingResult {
        deviceWrapDoc(childId, parentUid, deviceId).set(
            mapOf("wrapped" to wrappedB64, "ringFp" to ringFp, "parentKeyFp" to parentKeyFp, "updatedAt" to System.currentTimeMillis()),
        ).await()
    }

    override suspend fun getDeviceWrap(
        childId: String,
        parentUid: String,
        deviceId: String,
        fresh: Boolean,
        cacheOnly: Boolean,
    ): WrappedKey? = runCatching {
        val ref = deviceWrapDoc(childId, parentUid, deviceId)
        val doc = when {
            cacheOnly -> ref.get(Source.CACHE).await()
            fresh -> ref.get(Source.SERVER).await()
            else -> ref.get().await()
        }
        val wrapped = doc.getString("wrapped") ?: return@runCatching null
        WrappedKey(wrapped, doc.getString("ringFp") ?: "", doc.getString("parentKeyFp") ?: "")
    }.getOrNull()

    override suspend fun deleteDeviceWrap(childId: String, parentUid: String, deviceId: String): AppResult<Unit> =
        runCatchingResult { deviceWrapDoc(childId, parentUid, deviceId).delete().await() }

    override suspend fun listDeviceWrapIds(childId: String, parentUid: String): List<String> = runCatching {
        wrappedDoc(childId, parentUid).collection(DEVICES).get().await().documents.map { it.id }
    }.getOrDefault(emptyList())

    // ---- restore ----

    private fun ringImportDoc(childId: String, parentUid: String) =
        firestore.collection(CHILDREN).document(childId).collection(RING_IMPORT).document(parentUid)

    override suspend fun putRingImport(
        childId: String, parentUid: String, wrappedB64: String, senderPubB64: String,
    ): AppResult<Unit> = runCatchingResult {
        ringImportDoc(childId, parentUid).set(
            mapOf("wrapped" to wrappedB64, "senderPub" to senderPubB64, "at" to System.currentTimeMillis()),
        ).await()
    }

    override suspend fun listRingImports(childId: String): List<RingImport> = runCatching {
        firestore.collection(CHILDREN).document(childId).collection(RING_IMPORT)
            .get(Source.SERVER).await().documents.mapNotNull { d ->
                RingImport(d.id, d.getString("wrapped") ?: return@mapNotNull null, d.getString("senderPub") ?: return@mapNotNull null)
            }
    }.getOrDefault(emptyList())

    override suspend fun deleteRingImport(childId: String, parentUid: String): AppResult<Unit> =
        runCatchingResult { ringImportDoc(childId, parentUid).delete().await() }
}
