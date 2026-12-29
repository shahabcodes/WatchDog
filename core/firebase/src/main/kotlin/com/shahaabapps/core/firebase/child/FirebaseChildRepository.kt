package com.shahaabapps.core.firebase.child

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.SetOptions
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.common.Diag
import com.shahaabapps.core.common.runCatchingResult
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.firebase.e2ee.E2eeManager
import com.shahaabapps.core.model.BatteryStats
import com.shahaabapps.core.model.ChildAccount
import com.shahaabapps.core.model.DevicePermissions
import com.shahaabapps.core.model.UserProfile
import com.shahaabapps.core.model.UserRole
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

/**
 * [ChildRepository] on Firestore and Cloud Functions. Observing children and the
 * profile live here; linking ([ChildLinking]), rename / merge ([ChildMerging]),
 * Shield's device status writes ([ChildDeviceStatus]) and reading a child
 * document ([ChildDocumentReader]) are split out.
 */
class FirebaseChildRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val e2ee: E2eeManager,
    private val authRepository: AuthRepository,
    kidDirectory: KidDirectory,
) : ChildRepository {

    private val childrenCollection get() = firestore.collection(COLLECTION_CHILDREN)
    private val reader = ChildDocumentReader(e2ee, kidDirectory)
    private val linking = ChildLinking(firestore) { childrenCollection }
    private val merging = ChildMerging()
    private val deviceStatus = ChildDeviceStatus(e2ee) { childrenCollection }

    // ---- observers ----

    override fun observeChild(childId: String): Flow<ChildAccount?> =
        e2ee.keyedFlow(childId, authRepository::currentUserIdOrNull) { viewerUid ->
            callbackFlow {
                val registration = childrenCollection.document(childId)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            trySend(null)
                            return@addSnapshotListener
                        }
                        trySend(snapshot?.takeIf { it.exists() }?.let { reader.toChildAccount(it, viewerUid) })
                    }
                awaitClose { registration.remove() }
            }
        }

    override fun observeLinkedChildren(parentId: String): Flow<List<ChildAccount>> = callbackFlow {
        // Metadata changes too, so the server's answer arrives even when it matches the
        // phone's copy: an empty copy alone isn't trusted (below), so a parent with no
        // children would otherwise never get past loading.
        val registration = childrenCollection
            .whereArrayContains(FIELD_LINKED_PARENTS, parentId)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null || snapshot == null) {
                    // Not "no children": a failed read sent an empty list, and the widget
                    // and start screen said "No children linked yet" / "Add a child".
                    Diag.warn("children", "linked children read failed; waiting for the next answer", error)
                    return@addSnapshotListener
                }
                val docs = snapshot.documents
                if (!LinkedChildrenGate.trust(docs.size, snapshot.metadata.isFromCache)) return@addSnapshotListener
                fun accounts() = docs.mapNotNull { it.takeIf { d -> d.exists() }?.let { d -> reader.toChildAccount(d, parentId) } }
                // The list at once (names aren't sealed), then again once every child's
                // key is loaded so the sealed device fields fill in. Waiting for all the
                // keys first kept the whole dashboard empty on a slow connection.
                trySend(accounts())
                launch {
                    docs.map { d -> async { runCatching { e2ee.warmReaderKey(d.id, parentId) } } }.awaitAll()
                    trySend(accounts())
                }
            }
        awaitClose { registration.remove() }
    }.distinctUntilChanged()

    // ---- profile ----

    override suspend fun saveChildProfile(
        childId: String,
        profile: UserProfile,
    ): AppResult<Unit> = runCatchingResult {
        Diag.action("child.saveChildProfile", "childId=$childId")
        // Only the profile: linkedParents and pairing are server-managed (the
        // rules reject client writes to them).
        val data = mapOf(
            FIELD_PROFILE to mapOf(
                "name" to profile.name,
                "photoUrl" to profile.photoUrl,
                "dateOfBirthMillis" to profile.dateOfBirthMillis,
            ),
            FIELD_ROLE to UserRole.CHILD.name,
        )
        childrenCollection.document(childId).set(data, SetOptions.merge()).await()
    }

    override suspend fun setChildLook(childId: String, character: String?, colour: String?): AppResult<Unit> =
        runCatchingResult {
            Diag.action("child.setChildLook", "childId=$childId")
            val changes = ChildProfileFields.lookUpdate(character, colour)
            // Only these keys of the profile: the name, the date and everything else stay as they are.
            if (changes.isNotEmpty()) childrenCollection.document(childId).update(changes).await()
        }

    override suspend fun setChildDateOfBirth(childId: String, dateOfBirthMillis: Long?): AppResult<Unit> =
        runCatchingResult {
            Diag.action("child.setChildDateOfBirth", "childId=$childId")
            childrenCollection.document(childId).update(ChildProfileFields.dateOfBirthUpdate(dateOfBirthMillis)).await()
        }

    // ---- linking / parents ----

    override suspend fun startPairing(childId: String?): AppResult<PairingCode> = linking.startPairing(childId)

    override fun observeParentRequests(childId: String): Flow<List<ParentRequest>> =
        linking.observeParentRequests(childId)

    override fun observeOwnParentRequest(childId: String, parentUid: String): Flow<Boolean> =
        linking.observeOwnParentRequest(childId, parentUid)

    override suspend fun linkedParentInfo(childId: String?): AppResult<List<ParentInfo>> =
        linking.linkedParentInfo(childId)

    override suspend fun respondToParentRequest(parentId: String, approve: Boolean): AppResult<Unit> =
        linking.respondToParentRequest(parentId, approve)

    override suspend fun requestParentRemoval(childId: String, parentId: String): AppResult<Unit> =
        linking.requestParentRemoval(childId, parentId)

    override fun observeParentRemovals(childId: String): Flow<List<ParentRemoval>> =
        linking.observeParentRemovals(childId)

    override suspend fun respondToParentRemoval(parentId: String, approve: Boolean): AppResult<Unit> =
        linking.respondToParentRemoval(parentId, approve)

    override suspend fun linkChild(code: String): AppResult<LinkOutcome> = linking.linkChild(code)

    override fun observeRestoreToken(installId: String): Flow<String?> = linking.observeRestoreToken(installId)

    override suspend fun completeRestore(tempChildId: String): AppResult<Unit> = linking.completeRestore(tempChildId)

    override suspend fun unlinkChild(childId: String): AppResult<Unit> = linking.unlinkChild(childId)

    // ---- rename / merge ----

    override suspend fun mergeChildren(childIds: List<String>, name: String): AppResult<String> =
        merging.mergeChildren(childIds, name)

    override suspend fun renameChild(childId: String, name: String): AppResult<Unit> =
        merging.renameChild(childId, name)

    override suspend fun unmergeChild(childId: String): AppResult<Unit> = merging.unmergeChild(childId)

    // ---- device status (Shield) ----

    override suspend fun heartbeat(
        childId: String,
        model: String,
        batteryPercent: Int,
        charging: Boolean,
        drainPerHour: Double,
        temperatureTenthsC: Int,
    ): AppResult<Unit> =
        deviceStatus.heartbeat(childId, model, batteryPercent, charging, drainPerHour, temperatureTenthsC)

    override suspend fun updateBatteryStats(childId: String, stats: BatteryStats): AppResult<Unit> =
        deviceStatus.updateBatteryStats(childId, stats)

    override suspend fun updatePermissions(childId: String, permissions: DevicePermissions): AppResult<Unit> =
        deviceStatus.updatePermissions(childId, permissions)

    internal companion object {
        const val COLLECTION_CHILDREN = "children"
        const val FIELD_PROFILE = "profile"
        const val FIELD_PAIRING_CODE = "pairingCode"
        const val FIELD_LINKED_PARENTS = "linkedParents"
        const val FIELD_DEVICE = "device"
        const val FIELD_ROLE = "role"
    }
}
