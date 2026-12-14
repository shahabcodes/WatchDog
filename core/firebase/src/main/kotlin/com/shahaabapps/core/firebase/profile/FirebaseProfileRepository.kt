package com.shahaabapps.core.firebase.profile

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.storage.FirebaseStorage
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.common.Diag
import com.shahaabapps.core.common.runCatchingResult
import com.shahaabapps.core.model.UserProfile
import com.shahaabapps.core.model.UserRole
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

/**
 * Firestore layout: `users/{userId}` holds the profile document.
 * Storage layout: `avatars/{userId}.jpg` holds the avatar image.
 */
class FirebaseProfileRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val storage: FirebaseStorage,
) : ProfileRepository {

    /**
     * The profile, or null only when the server says there is none. An error, or
     * the phone's cache not holding the document yet, used to read as "no profile":
     * the app then left the tabs for profile setup and rebuilt them from the
     * Dashboard, every screen loading again.
     */
    override fun observeProfile(userId: String): Flow<UserProfile?> = callbackFlow {
        val registration = firestore.collection(COLLECTION_USERS)
            .document(userId)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null || snapshot == null) {
                    Diag.warn("profile", "listen failed: ${error?.javaClass?.simpleName}; kept the last answer")
                    return@addSnapshotListener
                }
                if (!profileAnswerTrusted(snapshot.exists(), snapshot.metadata.isFromCache)) return@addSnapshotListener
                trySend(snapshot.takeIf { it.exists() }?.toUserProfile(userId))
            }
        awaitClose { registration.remove() }
    }.distinctUntilChanged()

    override suspend fun saveProfile(profile: UserProfile): AppResult<Unit> =
        runCatchingResult {
            Diag.action("profile.saveProfile")
            firestore.collection(COLLECTION_USERS)
                .document(profile.id)
                .set(profile.toMap())
                .await()
            Unit
        }

    override suspend fun uploadAvatar(userId: String, bytes: ByteArray): AppResult<String> =
        runCatchingResult {
            val ref = storage.reference.child("avatars/$userId.jpg")
            ref.putBytes(bytes).await()
            ref.downloadUrl.await().toString()
        }

    private fun UserProfile.toMap(): Map<String, Any?> = mapOf(
        FIELD_NAME to name,
        FIELD_PHOTO_URL to photoUrl,
        FIELD_DOB to dateOfBirthMillis,
        FIELD_ROLE to role.name,
    )

    private fun com.google.firebase.firestore.DocumentSnapshot.toUserProfile(
        userId: String,
    ): UserProfile = UserProfile(
        id = userId,
        name = getString(FIELD_NAME).orEmpty(),
        photoUrl = getString(FIELD_PHOTO_URL),
        dateOfBirthMillis = getLong(FIELD_DOB),
        role = getString(FIELD_ROLE)?.let { runCatching { UserRole.valueOf(it) }.getOrNull() }
            ?: UserRole.CHILD,
    )

    private companion object {
        const val COLLECTION_USERS = "users"
        const val FIELD_NAME = "name"
        const val FIELD_PHOTO_URL = "photoUrl"
        const val FIELD_DOB = "dateOfBirthMillis"
        const val FIELD_ROLE = "role"
    }
}

/** A profile answer to act on: a document, or the server saying there is none (pure, for tests). */
internal fun profileAnswerTrusted(exists: Boolean, fromCache: Boolean): Boolean = exists || !fromCache
