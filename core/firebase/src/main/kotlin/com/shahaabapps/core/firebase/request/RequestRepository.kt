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

/** The most a parent can open the apps for at bedtime in one go; the server refuses more. */
const val MAX_BEDTIME_MINUTES = 60

/** What "- 15 min" takes off an app's running extra time. */
const val SHORTEN_MINUTES = 15

private const val MAX_LABEL = 100

private const val MINUTE_MILLIS = 60_000L

/** How many of the child's latest requests the child's phone works its grants out from. */
const val GRANT_REQUESTS = 20L

/** An approval without a length lasts the phone's own default, an hour at most; after a day it is surely over. */
private const val UNKNOWN_LENGTH_MILLIS = 24 * 60 * MINUTE_MILLIS

/** Asks whose approval is a stretch of time for one app, as the child's phone reads them. */
private val APP_TIME_KINDS = setOf(RequestKind.MORE_TIME, RequestKind.UNLOCK_APP, RequestKind.USE_IN_SCHOOL)

/** Time a parent gave without being asked: it was approved the moment it was made. */
val TimeRequest.givenByParent: Boolean
    get() = status == RequestStatus.APPROVED && respondedAtMillis > 0 && respondedAtMillis == createdAtMillis

/**
 * When the time this approved ask gives runs out, worked out as the child's phone
 * does: the end the parent set, else so many minutes from when it was approved.
 * 0 when it gives no time, or its length is the phone's own default (not known here).
 */
fun TimeRequest.grantEndMillis(): Long {
    if (status != RequestStatus.APPROVED) return 0L
    if (grantUntilMillis > 0L) return grantUntilMillis
    val from = if (respondedAtMillis > 0L) respondedAtMillis else createdAtMillis
    return if (from > 0L && minutes > 0) from + minutes * MINUTE_MILLIS else 0L
}

/** The approved asks that give [appPackage] a stretch of time, in the order given (newest first, as the phone reads them). */
private fun appGrants(requests: List<TimeRequest>, appPackage: String): List<TimeRequest> =
    if (appPackage.isBlank()) {
        emptyList()
    } else {
        requests.filter { it.status == RequestStatus.APPROVED && it.kind in APP_TIME_KINDS && it.appPackage == appPackage }
    }

/** An approved ask whose length only the phone knows, and which may still be running at [nowMillis]. */
private fun TimeRequest.mayRunUnknown(nowMillis: Long): Boolean {
    val from = if (respondedAtMillis > 0L) respondedAtMillis else createdAtMillis
    return grantEndMillis() == 0L && from > 0L && from + UNKNOWN_LENGTH_MILLIS > nowMillis
}

/**
 * When [appPackage]'s extra time runs out, from [requests]; 0 when none is running
 * at [nowMillis]. Also 0 while an approval of unknown length may be running: its
 * end can't be compared with the others, so nothing is offered to shorten.
 */
fun runningGrantEnd(requests: List<TimeRequest>, appPackage: String, nowMillis: Long): Long {
    val grants = appGrants(requests, appPackage)
    if (grants.any { it.mayRunUnknown(nowMillis) }) return 0L
    return grants.maxOfOrNull { it.grantEndMillis() }?.takeIf { it > nowMillis } ?: 0L
}

/** The apps that have extra time running at [nowMillis], which "- 15 min" can shorten. */
fun shortenable(requests: List<TimeRequest>, nowMillis: Long): Set<String> =
    requests.map { it.appPackage }.distinct().filter { runningGrantEnd(requests, it, nowMillis) > 0L }.toSet()

/**
 * Until when an approved "stay up" keeps the apps open through bedtime, from
 * [requests]; 0 when none is running at [nowMillis] (or its length is the phone's
 * own default, not known here).
 */
fun stayUpUntil(requests: List<TimeRequest>, nowMillis: Long): Long =
    requests
        .filter { it.kind == RequestKind.EXTEND_BEDTIME || (it.kind in APP_TIME_KINDS && it.appPackage.isBlank()) }
        .maxOfOrNull { it.grantEndMillis() }
        ?.takeIf { it > nowMillis }
        ?: 0L

/** One change "- 15 min" makes: request [id] now ends at [untilMillis], which is always earlier than it did. */
data class GrantCut(val id: String, val untilMillis: Long)

/**
 * What taking [minutes] off [appPackage]'s running extra time changes. The phone
 * goes by the approval that runs longest (the newest of equals), and by when that
 * one was approved. So that one is brought back to the new end (never before
 * [nowMillis]) and every other that would outlast it to just under, which keeps
 * the same approval in charge: an older one that a rule change had voided cannot
 * give way to another. Each change only makes a grant shorter; nothing is listed
 * when no extra time is running.
 */
fun shortenPlan(requests: List<TimeRequest>, appPackage: String, nowMillis: Long, minutes: Int = SHORTEN_MINUTES): List<GrantCut> {
    val end = runningGrantEnd(requests, appPackage, nowMillis)
    if (end <= 0L || minutes <= 0) return emptyList()
    val grants = appGrants(requests, appPackage)
    val newEnd = maxOf(end - minutes * MINUTE_MILLIS, nowMillis)
    val inCharge = grants.first { it.grantEndMillis() == end }
    val cut = grants.filter { it.grantEndMillis() >= newEnd }
    if (cut.any { it.id.isBlank() }) return emptyList()
    return cut.map { GrantCut(it.id, if (it === inCharge) newEnd else newEnd - 1) }
}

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

    /**
     * A parent opens the apps for [minutes] at bedtime without being asked. Stored
     * as a "stay up" ask that is already approved, for no app, so the child's phone
     * treats it like any approved "stay up" ask. The server allows at most
     * [MAX_BEDTIME_MINUTES], and only from a parent of the child.
     */
    suspend fun openAtBedtime(childId: String, minutes: Int = MAX_BEDTIME_MINUTES): AppResult<Unit>

    /**
     * A parent takes [minutes] off the extra time [appPackage] has running (see
     * [shortenPlan]). Only the end of each grant is written, and only to an earlier
     * time. Gives the minutes taken off: 0 when no extra time was running.
     */
    suspend fun shorten(childId: String, appPackage: String, minutes: Int = SHORTEN_MINUTES): AppResult<Int>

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

    override suspend fun openAtBedtime(childId: String, minutes: Int): AppResult<Unit> =
        runCatchingResult {
            Diag.action("request.openAtBedtime", "childId=$childId minutes=$minutes")
            val now = System.currentTimeMillis()
            val data = mapOf(
                "kind" to RequestKind.EXTEND_BEDTIME.name,
                "appPackage" to "",
                "appLabel" to "",
                "minutes" to minutes.coerceIn(1, MAX_BEDTIME_MINUTES),
                "status" to RequestStatus.APPROVED.name,
                "createdAtMillis" to now,
                "respondedAtMillis" to now,
                "grantUntilMillis" to 0L,
            )
            requests(childId).add(data).await()
            Unit
        }

    override suspend fun shorten(childId: String, appPackage: String, minutes: Int): AppResult<Int> =
        runCatchingResult {
            Diag.action("request.shorten", "childId=$childId minutes=$minutes")
            val now = System.currentTimeMillis()
            val latest = requests(childId)
                .orderBy("createdAtMillis", Query.Direction.DESCENDING)
                .limit(GRANT_REQUESTS)
                .get()
                .await()
                .documents
                .map { it.toRequest() }
            val cuts = shortenPlan(latest, appPackage, now, minutes)
            if (cuts.isEmpty()) return@runCatchingResult 0
            val before = runningGrantEnd(latest, appPackage, now)
            // Only the end changes: when it was approved stays, so a grant that a later
            // rule change or "Close apps" had voided is not brought back.
            val batch = firestore.batch()
            cuts.forEach { batch.update(requests(childId).document(it.id), "grantUntilMillis", it.untilMillis) }
            batch.commit().await()
            ((before - cuts.maxOf { it.untilMillis } + MINUTE_MILLIS / 2) / MINUTE_MILLIS).toInt()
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
