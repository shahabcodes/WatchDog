package com.shahaabapps.core.firebase.deskshots

import android.util.Base64
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.firebase.e2ee.E2eeManager
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

class FirebaseDeskShotRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val e2ee: E2eeManager,
    private val authRepository: AuthRepository,
) : DeskShotRepository {

    override fun observeNewest(childId: String, limit: Long): Flow<List<DeskShotRecord>> = callbackFlow {
        val registration = shots(childId)
            .orderBy("capturedAtMillis", Query.Direction.DESCENDING)
            .limit(limit)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                trySend(snapshot.documents.mapNotNull { it.toRecord() })
            }
        awaitClose { registration.remove() }
    }

    override suspend fun fetchOlder(childId: String, beforeMillis: Long, limit: Long): List<DeskShotRecord> =
        runCatching {
            shots(childId)
                .whereLessThan("capturedAtMillis", beforeMillis)
                .orderBy("capturedAtMillis", Query.Direction.DESCENDING)
                .limit(limit)
                .get().await()
                .documents.mapNotNull { it.toRecord() }
        }.getOrDefault(emptyList())

    private fun com.google.firebase.firestore.DocumentSnapshot.toRecord(): DeskShotRecord? {
        val at = getLong("capturedAtMillis") ?: return null
        val data = getString("data").orEmpty()
        return DeskShotRecord(
            id = id,
            capturedAtMillis = at,
            hidden = getBoolean("h") ?: data.isBlank(),
            sealedImage = data,
        )
    }

    override suspend fun open(childId: String, record: DeskShotRecord): DeskShot? {
        val viewerUid = authRepository.currentUserIdOrNull() ?: return null
        e2ee.warmReaderKey(childId, viewerUid)
        val image = if (record.hidden || record.sealedImage.isBlank()) {
            null
        } else {
            val blob = runCatching { Base64.decode(record.sealedImage, Base64.NO_WRAP) }.getOrNull() ?: return null
            e2ee.openBytes(childId, viewerUid, blob, slot = imageSlot(record.id)) ?: return null
        }
        return DeskShot(capturedAtMillis = record.capturedAtMillis, image = image)
    }

    private fun shots(childId: String) =
        firestore.collection(CHILDREN).document(childId).collection(SHOTS)

    // Per-document binding, matching how the Windows agent seals each image.
    private fun imageSlot(id: String) = "$SHOTS/$id/image"

    private companion object {
        const val CHILDREN = "children"
        const val SHOTS = "deskShots"
    }
}
