package com.shahaabapps.core.firebase.childphoto

import android.util.Base64
import com.google.firebase.firestore.FirebaseFirestore
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.common.Diag
import com.shahaabapps.core.common.runCatchingResult
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.firebase.child.KidDirectory
import com.shahaabapps.core.firebase.e2ee.E2eeManager
import com.shahaabapps.core.firebase.listenFlow
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

/** The largest picture stored: a small avatar, well inside a Firestore document. */
const val MAX_CHILD_PHOTO_BYTES = 200 * 1024

/** Thrown when a picture can't be saved encrypted; it is never stored unencrypted. */
class PhotoNotEncryptedException : Exception("The picture can't be encrypted for this child yet")

/**
 * A child's profile picture, chosen by a parent in Watch Dog.
 *
 * Firestore layout: `children/{childId}/settings/photo`, holding only the JPEG
 * sealed with the child's end-to-end data key (`e`, `enc = true`): the server
 * and anyone without the family's keys see ciphertext. Unlike other settings
 * there is no plaintext fallback; a picture that can't be sealed isn't saved.
 */
interface ChildPhotoRepository {
    /** The picture's JPEG bytes, or null when there is none (or it can't be opened yet). */
    fun observe(childId: String): Flow<ByteArray?>

    /** Saves [jpeg] for every phone of the child. */
    suspend fun save(childId: String, jpeg: ByteArray): AppResult<Unit>

    /** Removes the picture from every phone of the child. */
    suspend fun remove(childId: String): AppResult<Unit>
}

class FirebaseChildPhotoRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val e2ee: E2eeManager,
    private val authRepository: AuthRepository,
    private val kids: KidDirectory,
) : ChildPhotoRepository {

    override fun observe(childId: String): Flow<ByteArray?> =
        e2ee.keyedFlow(childId, authRepository::currentUserIdOrNull) { viewerUid ->
            listenFlow {
                val registration = doc(childId).addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        close(error); return@addSnapshotListener
                    }
                    val sealed = snapshot?.takeIf { it.exists() && it.getBoolean("enc") == true }?.getString("e")
                    val jpeg = sealed
                        ?.let { e2ee.openStringCached(childId, viewerUid, it, slot = SLOT) }
                        ?.let { runCatching { Base64.decode(it, Base64.NO_WRAP) }.getOrNull() }
                    trySend(jpeg)
                }
                awaitClose { registration.remove() }
            }
        }

    override suspend fun save(childId: String, jpeg: ByteArray): AppResult<Unit> = runCatchingResult {
        require(jpeg.size <= MAX_CHILD_PHOTO_BYTES) { "Picture too large" }
        Diag.action("childPhoto.save", "childId=$childId bytes=${jpeg.size}")
        val uid = authRepository.currentUserIdOrNull()
        val plain = Base64.encodeToString(jpeg, Base64.NO_WRAP)
        kids.phonesOf(childId).forEach { phone ->
            // Each phone has its own data key, so the picture is sealed once per phone.
            val sealed = e2ee.sealString(phone, uid, plain, slot = SLOT) ?: throw PhotoNotEncryptedException()
            doc(phone).set(mapOf("e" to sealed, "enc" to true, "updatedAtMillis" to System.currentTimeMillis())).await()
        }
    }

    override suspend fun remove(childId: String): AppResult<Unit> = runCatchingResult {
        Diag.action("childPhoto.remove", "childId=$childId")
        kids.phonesOf(childId).forEach { doc(it).delete().await() }
    }

    private fun doc(childId: String) =
        firestore.collection("children").document(childId).collection("settings").document("photo")

    private companion object {
        const val SLOT = "settings/photo"
    }
}
