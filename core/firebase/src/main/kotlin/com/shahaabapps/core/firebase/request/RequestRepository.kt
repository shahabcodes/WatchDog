package com.shahaabapps.core.firebase.request

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.common.Diag
import com.shahaabapps.core.common.flow.tickerFlow
import com.shahaabapps.core.common.runCatchingResult
import com.shahaabapps.core.firebase.listenFlow
import com.shahaabapps.core.model.RequestKind
import com.shahaabapps.core.model.RequestStatus
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.core.model.activeGrants
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

/**
 * Child "asks" (more time, unlock an app, …). The child creates them; a linked
 * parent reads and responds. Firestore: `children/{childId}/requests/{id}`.
 */
/** The most a parent can give in one go; the server refuses more. */
const val MAX_GIVE_MINUTES = 120

private const val MAX_LABEL = 100

/** Time a parent gave without being asked: it was approved the moment it was made. */
val TimeRequest.givenByParent: Boolean
    get() = status == RequestStatus.APPROVED && respondedAtMillis > 0 && respondedAtMillis == createdAtMillis

interface RequestRepository {
    /** Child creates a new ask. */
    suspend fun create(childId: String, request: TimeRequest): AppResult<Unit>

    /** Newest-first stream of the child's requests (both apps observe this). */
    fun observe(childId: String, limit: Long = 30): Flow<List<TimeRequest>>

    /**
     * Parent approves or denies a pending ask. When approving, [grantUntilMillis]
     * (absolute wall-clock millis) sets how long the app stays available; 0 uses
     * the child's default window for the request kind.
     */
    suspend fun respond(
        childId: String,
        requestId: String,
        approved: Boolean,
        grantUntilMillis: Long = 0L,
    ): AppResult<Unit>

    /**
     * A parent gives [minutes] more of one app without being asked. Stored as an
     * ask that is already approved, so the child's phone treats it like any
     * approved "more time" ask. The server allows at most [MAX_GIVE_MINUTES].
     */
    suspend fun give(childId: String, appPackage: String, appLabel: String, minutes: Int): AppResult<Unit>

    /** Child withdraws a pending ask. */
    suspend fun cancel(childId: String, requestId: String): AppResult<Unit>
}

/**
 * Apps the parent let through for now (see [activeGrants]), by package, to when.
 * Re-checked every [refreshMs] so a grant drops out once it runs out.
 */
fun RequestRepository.observeActiveGrants(
    childId: String,
    limit: Long = 30,
    refreshMs: Long = 30_000,
    nowMillis: () -> Long = System::currentTimeMillis,
): Flow<Map<String, Long>> =
    combine(observe(childId, limit), tickerFlow(refreshMs)) { list, _ -> activeGrants(list, nowMillis()) }

class FirebaseRequestRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
) : RequestRepository {

    override suspend fun create(childId: String, request: TimeRequest): AppResult<Unit> =
        runCatchingResult {
            val data = mapOf(
                "kind" to request.kind.name,
                "appPackage" to request.appPackage,
                "appLabel" to request.appLabel,
                "minutes" to request.minutes,
                "status" to RequestStatus.PENDING.name,
                "createdAtMillis" to System.currentTimeMillis(),
                "respondedAtMillis" to 0L,
            )
            requests(childId).add(data).await()
            Unit
        }

    override fun observe(childId: String, limit: Long): Flow<List<TimeRequest>> = listenFlow {
        val registration = requests(childId)
            .orderBy("createdAtMillis", Query.Direction.DESCENDING)
            .limit(limit)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error); return@addSnapshotListener
                }
                trySend(snapshot?.documents?.map { it.toRequest() } ?: emptyList())
            }
        awaitClose { registration.remove() }
    }

    override suspend fun respond(
        childId: String,
        requestId: String,
        approved: Boolean,
        grantUntilMillis: Long,
    ): AppResult<Unit> =
        runCatchingResult {
            Diag.action("request.respond", "childId=$childId requestId=$requestId")
            requests(childId).document(requestId).update(
                mapOf(
                    "status" to (if (approved) RequestStatus.APPROVED else RequestStatus.DENIED).name,
                    "respondedAtMillis" to System.currentTimeMillis(),
                    "grantUntilMillis" to grantUntilMillis,
                ),
            ).await()
            Unit
        }

    override suspend fun give(childId: String, appPackage: String, appLabel: String, minutes: Int): AppResult<Unit> =
        runCatchingResult {
            Diag.action("request.give", "childId=$childId minutes=$minutes")
            val now = System.currentTimeMillis()
            val data = mapOf(
                "kind" to RequestKind.MORE_TIME.name,
                "appPackage" to appPackage,
                "appLabel" to appLabel.take(MAX_LABEL),
                "minutes" to minutes.coerceIn(1, MAX_GIVE_MINUTES),
                "status" to RequestStatus.APPROVED.name,
                "createdAtMillis" to now,
                "respondedAtMillis" to now,
                "grantUntilMillis" to 0L,
            )
            requests(childId).add(data).await()
            Unit
        }

    override suspend fun cancel(childId: String, requestId: String): AppResult<Unit> =
        runCatchingResult { requests(childId).document(requestId).delete().await(); Unit }

    private fun requests(childId: String) =
        firestore.collection("children").document(childId).collection("requests")

    private fun DocumentSnapshot.toRequest() = TimeRequest(
        id = id,
        kind = getString("kind")?.let { runCatching { RequestKind.valueOf(it) }.getOrNull() } ?: RequestKind.MORE_TIME,
        appPackage = getString("appPackage") ?: "",
        appLabel = getString("appLabel") ?: "",
        minutes = (getLong("minutes") ?: 0L).toInt(),
        status = getString("status")?.let { runCatching { RequestStatus.valueOf(it) }.getOrNull() } ?: RequestStatus.PENDING,
        createdAtMillis = getLong("createdAtMillis") ?: 0L,
        respondedAtMillis = getLong("respondedAtMillis") ?: 0L,
        grantUntilMillis = getLong("grantUntilMillis") ?: 0L,
    )
}
