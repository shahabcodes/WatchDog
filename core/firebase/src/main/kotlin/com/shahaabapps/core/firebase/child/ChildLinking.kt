package com.shahaabapps.core.firebase.child

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.functions.FirebaseFunctions
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.common.Diag
import com.shahaabapps.core.common.runCatchingResult
import com.shahaabapps.core.firebase.callSafely
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Pairing, linking and unlinking parents, the parent requests / removals the
 * child's phone approves, and restoring a reinstalled Shield.
 */
internal class ChildLinking(
    private val firestore: FirebaseFirestore,
    private val children: () -> CollectionReference,
) {
    private val functions get() = FirebaseFunctions.getInstance()

    suspend fun startPairing(childId: String?): AppResult<PairingCode> = runCatchingResult {
        Diag.action("child.startPairing", "childId=$childId")
        val args = hashMapOf<String, Any>()
        if (childId != null) args["childId"] = childId
        val data = functions.getHttpsCallable("startPairing").callSafely(name = "startPairing", data = args).getData() as? Map<*, *>
        PairingCode(
            code = requireNotNull(data?.get("code") as? String) { "No pairing code returned" },
            expiresAtMillis = (data?.get("expiresAtMillis") as? Number)?.toLong() ?: 0L,
        )
    }

    fun observeParentRequests(childId: String): Flow<List<ParentRequest>> = callbackFlow {
        val registration = children().document(childId).collection("parentRequests")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                trySend(
                    snapshot?.documents.orEmpty().map { d ->
                        ParentRequest(
                            parentId = d.id,
                            email = d.getString("email").orEmpty(),
                            expiresAtMillis = d.getTimestamp("expiresAt")?.toDate()?.time ?: 0L,
                        )
                    },
                )
            }
        awaitClose { registration.remove() }
    }

    fun observeOwnParentRequest(childId: String, parentUid: String): Flow<Boolean> = callbackFlow {
        val registration = children().document(childId).collection("parentRequests").document(parentUid)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                // A cached "missing" before the server answers would read as a denial.
                if (snapshot.metadata.isFromCache && !snapshot.exists()) return@addSnapshotListener
                trySend(snapshot.exists())
            }
        awaitClose { registration.remove() }
    }

    suspend fun linkedParentInfo(childId: String?): AppResult<List<ParentInfo>> = runCatchingResult {
        val args = hashMapOf<String, Any>()
        if (childId != null) args["childId"] = childId
        val data = functions.getHttpsCallable("linkedParentInfo").callSafely(name = "linkedParentInfo", data = args).getData() as? Map<*, *>
        (data?.get("parents") as? List<*>).orEmpty().mapNotNull { p ->
            val m = p as? Map<*, *> ?: return@mapNotNull null
            ParentInfo(uid = m["uid"] as? String ?: return@mapNotNull null, email = m["email"] as? String ?: "")
        }
    }

    suspend fun respondToParentRequest(parentId: String, approve: Boolean): AppResult<Unit> =
        runCatchingResult {
            Diag.action("child.respondToParentRequest", "parentId=$parentId approve=$approve")
            functions.getHttpsCallable("respondToParentRequest")
                .callSafely(name = "respondToParentRequest", data = hashMapOf("parentId" to parentId, "approve" to approve))
            Unit
        }

    suspend fun requestParentRemoval(childId: String, parentId: String): AppResult<Unit> =
        runCatchingResult {
            Diag.action("child.requestParentRemoval", "childId=$childId parentId=$parentId")
            functions.getHttpsCallable("requestParentRemoval")
                .callSafely(name = "requestParentRemoval", data = hashMapOf("childId" to childId, "parentId" to parentId))
            Unit
        }

    fun observeParentRemovals(childId: String): Flow<List<ParentRemoval>> = callbackFlow {
        val registration = children().document(childId).collection("parentRemovals")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val now = System.currentTimeMillis()
                trySend(
                    snapshot?.documents.orEmpty().map { d ->
                        ParentRemoval(
                            parentId = d.id,
                            email = d.getString("email").orEmpty(),
                            requestedByEmail = d.getString("requestedByEmail").orEmpty(),
                            expiresAtMillis = d.getTimestamp("expiresAt")?.toDate()?.time ?: 0L,
                        )
                    }.filter { it.expiresAtMillis > now },
                )
            }
        awaitClose { registration.remove() }
    }

    suspend fun respondToParentRemoval(parentId: String, approve: Boolean): AppResult<Unit> =
        runCatchingResult {
            Diag.action("child.respondToParentRemoval", "parentId=$parentId approve=$approve")
            functions.getHttpsCallable("respondToParentRemoval")
                .callSafely(name = "respondToParentRemoval", data = hashMapOf("parentId" to parentId, "approve" to approve))
            Unit
        }

    suspend fun linkChild(code: String): AppResult<LinkOutcome> = runCatchingResult {
        Diag.action("child.linkChild")
        // Linking needs a verified email. If it was verified since sign-in, the
        // token still says otherwise until it is refreshed.
        FirebaseAuth.getInstance().currentUser?.let { user ->
            if (!user.isEmailVerified) {
                runCatching { user.reload().await() }
                if (user.isEmailVerified) runCatching { user.getIdToken(true).await() }
            }
        }
        // The linkChild Cloud Function redeems the single-use code and asks the
        // child's phone to approve this parent; nothing is linked until it does.
        val data = functions.getHttpsCallable("linkChild")
            .callSafely(name = "linkChild", data = hashMapOf("code" to code.trim()))
            .getData() as? Map<*, *>
        val childId = requireNotNull(data?.get("childId") as? String) { "No child returned" }
        if (data?.get("status") == "linked") LinkOutcome.Linked(childId) else LinkOutcome.AwaitingApproval(childId)
    }

    fun observeRestoreToken(installId: String): Flow<String?> = callbackFlow {
        val registration = firestore.collection("restoreTokens").document(installId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                val expires = snapshot?.getTimestamp("expiresAt")?.toDate()?.time ?: 0L
                trySend(snapshot?.getString("token")?.takeIf { expires > System.currentTimeMillis() })
            }
        awaitClose { registration.remove() }
    }

    suspend fun completeRestore(tempChildId: String): AppResult<Unit> = runCatchingResult {
        Diag.action("child.completeRestore")
        functions.getHttpsCallable("completeRestore").callSafely(name = "completeRestore", data = hashMapOf("tempChildId" to tempChildId))
        Unit
    }

    suspend fun unlinkChild(childId: String): AppResult<Unit> =
        runCatchingResult {
            Diag.action("child.unlinkChild", "childId=$childId")
            functions.getHttpsCallable("unlinkChild").callSafely(name = "unlinkChild", data = hashMapOf("childId" to childId))
            Unit
        }
}
