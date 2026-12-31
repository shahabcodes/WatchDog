package com.shahaabapps.core.firebase.message

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.common.runCatchingResult
import com.shahaabapps.core.firebase.listenFlow
import com.shahaabapps.core.model.HomeMessage
import com.shahaabapps.core.model.HomeMessageKind
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import javax.inject.Inject

/**
 * Messages home: the child's phone sends one of a few fixed kinds, the parents
 * read them. Firestore: `children/{childId}/messages/{id}`.
 */
interface MessageRepository {
    /** The child's phone sends [kind] to its parents. Fails when it did not arrive: it is not kept for later. */
    suspend fun send(childId: String, kind: HomeMessageKind): AppResult<Unit>

    /** The newest messages from this phone, newest first. */
    fun observe(childId: String, limit: Long = 30): Flow<List<HomeMessage>>
}

class FirebaseMessageRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
) : MessageRepository {

    override suspend fun send(childId: String, kind: HomeMessageKind): AppResult<Unit> = runCatchingResult {
        val message = mapOf("kind" to kind.name, "createdAtMillis" to System.currentTimeMillis())
        // A plain write waits for the internet without end, so a call for help would say nothing.
        // A transaction goes to the server or fails, and never waits in the phone's queue.
        withTimeoutOrNull(SEND_TIMEOUT_MS) {
            firestore.runTransaction { it.set(messages(childId).document(), message); null }.await()
            true
        } ?: throw IOException("message not sent in time")
        Unit
    }

    override fun observe(childId: String, limit: Long): Flow<List<HomeMessage>> = listenFlow {
        val registration = messages(childId)
            .orderBy("createdAtMillis", Query.Direction.DESCENDING)
            .limit(limit)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error); return@addSnapshotListener
                }
                trySend(
                    snapshot?.documents.orEmpty().mapNotNull { doc ->
                        // A kind this version doesn't know is left out, never guessed.
                        val kind = runCatching { HomeMessageKind.valueOf(doc.getString("kind").orEmpty()) }.getOrNull()
                            ?: return@mapNotNull null
                        HomeMessage(doc.id, kind, doc.getLong("createdAtMillis") ?: 0L, childId)
                    },
                )
            }
        awaitClose { registration.remove() }
    }

    private companion object {
        const val SEND_TIMEOUT_MS = 10_000L
    }

    private fun messages(childId: String) = firestore.collection("children").document(childId).collection("messages")
}
