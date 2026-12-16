package com.shahaabapps.core.firebase.childlock

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.common.Diag
import com.shahaabapps.core.common.runCatchingResult
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.firebase.e2ee.E2eeManager
import com.shahaabapps.core.model.ChildLock
import com.shahaabapps.core.model.ChildLockKind
import com.shahaabapps.core.model.DayTime
import com.shahaabapps.core.model.FocusName
import com.shahaabapps.core.model.IsoDays
import com.shahaabapps.core.model.PictureCheck
import com.shahaabapps.core.model.ProtectionLock
import com.shahaabapps.core.model.TimeWindow
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject

/**
 * Restrictions added on the child's phone ([ChildLock]).
 *
 * Firestore layout: `children/{childId}/childLocks/{id}` { kind, enc, e (the
 * sealed lock), createdAtMillis }. The child's phone may only create them; only
 * a linked parent may delete one, and nobody may change one (firestore.rules).
 */
interface ChildLockRepository {
    /** The phone's restrictions, oldest first. Errors emit nothing (the last list stays). */
    fun observe(childId: String): Flow<List<ChildLock>>

    /** Child: adds a restriction. Fails when the phone's key isn't ready. */
    suspend fun add(childId: String, lock: ChildLock): AppResult<Unit>

    /** Parent: removes a restriction. */
    suspend fun remove(childId: String, lockId: String): AppResult<Unit>
}

class FirebaseChildLockRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val e2ee: E2eeManager,
    private val authRepository: AuthRepository,
) : ChildLockRepository {

    override fun observe(childId: String): Flow<List<ChildLock>> =
        e2ee.keyedFlow(childId, authRepository::currentUserIdOrNull) { viewerUid ->
            callbackFlow {
                val registration = locks(childId).orderBy("createdAtMillis", Query.Direction.ASCENDING)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null || snapshot == null) return@addSnapshotListener
                        trySend(
                            snapshot.documents.mapNotNull { doc ->
                                val sealed = doc.getString("e") ?: return@mapNotNull null
                                val json = e2ee.openStringCached(childId, viewerUid, sealed, slot = slot(doc.id))
                                    ?: return@mapNotNull null
                                runCatching { decode(doc.id, JSONObject(json), doc.getLong("createdAtMillis") ?: 0L) }.getOrNull()
                            },
                        )
                    }
                awaitClose { registration.remove() }
            }
        }

    override suspend fun add(childId: String, lock: ChildLock): AppResult<Unit> =
        runCatchingResult {
            Diag.action("childLock.add", "kind=${lock.kind}")
            val doc = locks(childId).document()
            // Sealed like the rest of the rules; the rules only accept a sealed lock.
            val sealed = e2ee.sealString(childId, authRepository.currentUserIdOrNull(), encode(lock).toString(), slot = slot(doc.id))
                ?: error("encryption key not ready")
            val now = System.currentTimeMillis()
            doc.set(mapOf("kind" to lock.kind.name, "enc" to true, "e" to sealed, "createdAtMillis" to now)).await()
            Unit
        }

    override suspend fun remove(childId: String, lockId: String): AppResult<Unit> =
        runCatchingResult {
            Diag.action("childLock.remove", "childId=$childId")
            locks(childId).document(lockId).delete().await()
            Unit
        }

    private fun locks(childId: String) =
        firestore.collection("children").document(childId).collection(LOCKS)

    /** Per-document binding, so a sealed lock can't be replayed under another id. */
    private fun slot(id: String) = "$LOCKS/$id"

    companion object {
        const val LOCKS = "childLocks"
        private const val MAX_LABEL_CHARS = 100

        fun encode(lock: ChildLock): JSONObject = JSONObject()
            .put("kind", lock.kind.name)
            .put("packageName", lock.packageName)
            .put("appLabel", lock.appLabel.take(MAX_LABEL_CHARS))
            .put("dailyLimitMinutes", lock.dailyLimitMinutes)
            .put("start", lock.window.startMinuteOfDay)
            .put("end", lock.window.endMinuteOfDay)
            .put("days", JSONArray(lock.window.daysOfWeek.sorted()))
            .put("protection", lock.protection.name)
            .put("focusName", lock.focusName.name)
            .put("watchEverySeconds", lock.watchEverySeconds)
            .put("pictureLevel", lock.pictureLevel)
            .put("holdMinutes", lock.holdMinutes)

        fun decode(id: String, json: JSONObject, createdAtMillis: Long): ChildLock? {
            val kind = ChildLockKind.of(json.optString("kind")) ?: return null
            val daysArr = json.optJSONArray("days")
            val days = if (daysArr == null) emptySet() else (0 until daysArr.length()).map { daysArr.getInt(it) }.toSet()
            return ChildLock(
                id = id,
                kind = kind,
                createdAtMillis = createdAtMillis,
                packageName = json.optString("packageName"),
                appLabel = json.optString("appLabel"),
                dailyLimitMinutes = json.optInt("dailyLimitMinutes", 0),
                window = TimeWindow(
                    startMinuteOfDay = json.optInt("start", 0).coerceIn(0, DayTime.LAST_MINUTE_OF_DAY),
                    endMinuteOfDay = json.optInt("end", DayTime.MINUTES_PER_DAY).coerceIn(1, DayTime.MINUTES_PER_DAY),
                    daysOfWeek = days.filter { it in IsoDays.RANGE }.toSet().ifEmpty { IsoDays.ALL },
                ),
                protection = ProtectionLock.of(json.optString("protection")) ?: ProtectionLock.LOCK_SETTINGS,
                focusName = FocusName.of(json.optString("focusName")),
                watchEverySeconds = json.optInt("watchEverySeconds", 0).coerceAtLeast(0),
                pictureLevel = PictureCheck.level(json.optInt("pictureLevel", PictureCheck.EXPLICIT)),
                holdMinutes = PictureCheck.hold(json.optInt("holdMinutes", PictureCheck.DEFAULT_HOLD)),
            )
        }
    }
}
