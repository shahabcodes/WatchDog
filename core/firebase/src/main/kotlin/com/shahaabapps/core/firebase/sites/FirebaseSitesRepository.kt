package com.shahaabapps.core.firebase.sites

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.common.runCatchingResult
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.firebase.e2ee.E2eeManager
import com.shahaabapps.core.model.SiteAlert
import com.shahaabapps.core.model.SiteConcern
import com.shahaabapps.core.model.VisitedSite
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject

class FirebaseSitesRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val e2ee: E2eeManager,
    private val authRepository: AuthRepository,
) : SitesRepository {

    override fun observeRecentSites(childId: String): Flow<List<VisitedSite>> =
        e2ee.keyedFlow(childId, authRepository::currentUserIdOrNull) { viewerUid ->
            callbackFlow {
                val registration = recentDoc(childId).addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        trySend(emptyList()); return@addSnapshotListener
                    }
                    trySend(snapshot?.decodeRecent(childId, viewerUid) ?: emptyList())
                }
                awaitClose { registration.remove() }
            }
        }

    override fun observeAlerts(childId: String): Flow<List<SiteAlert>> =
        e2ee.keyedFlow(childId, authRepository::currentUserIdOrNull) { viewerUid ->
            callbackFlow {
                val query = alerts(childId).orderBy("atMillis", Query.Direction.DESCENDING).limit(ALERT_LIMIT)
                val registration = query.addSnapshotListener { snapshot, error ->
                    if (error != null || snapshot == null) {
                        trySend(emptyList()); return@addSnapshotListener
                    }
                    trySend(snapshot.documents.mapNotNull { it.decodeAlert(childId, viewerUid) })
                }
                awaitClose { registration.remove() }
            }
        }

    override suspend fun getAlert(childId: String, alertId: String): SiteAlert? {
        val viewerUid = authRepository.currentUserIdOrNull()
        e2ee.warmReaderKey(childId, viewerUid)
        return runCatching {
            val doc = alerts(childId).document(alertId).get().await()
            if (!doc.exists()) return@runCatching null
            doc.decodeAlert(childId, viewerUid)
        }.getOrNull()
    }

    override suspend fun clearAlert(childId: String, alertId: String): AppResult<Unit> =
        runCatchingResult {
            alerts(childId).document(alertId).delete().await()
            Unit
        }

    override suspend fun deleteAlertsOlderThan(childId: String, cutoffMillis: Long): AppResult<Unit> =
        runCatchingResult {
            val snap = alerts(childId).whereLessThan("atMillis", cutoffMillis).limit(DELETE_BATCH).get().await()
            if (snap.isEmpty) return@runCatchingResult
            val batch = firestore.batch()
            snap.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
            Unit
        }

    /** The recent-sites report, decrypted; empty when not sealed or unreadable. */
    private fun DocumentSnapshot.decodeRecent(childId: String, viewerUid: String?): List<VisitedSite> {
        val sealed = getString("e")
        if (getBoolean("enc") != true || sealed == null) return emptyList()
        val json = e2ee.openStringCached(childId, viewerUid, sealed, slot = "$SITES/$id")
            ?.let { JSONArray(it) } ?: return emptyList()
        return (0 until json.length()).mapNotNull { i ->
            val o = json.optJSONObject(i) ?: return@mapNotNull null
            val host = o.optString("h").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            VisitedSite(
                host = host,
                browser = o.optString("b"),
                times = o.optInt("n", 1).coerceAtLeast(1),
                lastAtMillis = o.optLong("t"),
                concern = SiteConcern.of(o.optString("c").takeIf { it.isNotBlank() }),
            )
        }
    }

    /** One flagged look-up, decrypted; null when unreadable. The kind is plaintext. */
    private fun DocumentSnapshot.decodeAlert(childId: String, viewerUid: String?): SiteAlert? {
        val sealed = getString("e") ?: return null
        val json = e2ee.openStringCached(childId, viewerUid, sealed, slot = "$ALERTS/$id")
            ?.let { JSONObject(it) } ?: return null
        return SiteAlert(
            id = id,
            host = json.optString("h"),
            browser = json.optString("b"),
            concern = SiteConcern.of(getString("kind")) ?: SiteConcern.PROXY,
            atMillis = getLong("atMillis") ?: 0L,
        )
    }

    private fun recentDoc(childId: String) =
        firestore.collection(CHILDREN).document(childId).collection(SITES).document(RECENT)

    private fun alerts(childId: String) =
        firestore.collection(CHILDREN).document(childId).collection(ALERTS)

    private companion object {
        const val CHILDREN = "children"
        const val SITES = "sites"
        const val RECENT = "recent"
        const val ALERTS = "siteAlerts"
        const val ALERT_LIMIT = 100L
        const val DELETE_BATCH = 200L
    }
}
