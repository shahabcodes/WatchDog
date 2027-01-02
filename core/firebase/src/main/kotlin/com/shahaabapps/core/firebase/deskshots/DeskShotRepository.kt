package com.shahaabapps.core.firebase.deskshots

import kotlinx.coroutines.flow.Flow

/**
 * Captured whole-screen screenshots of a child's desktop/laptop (see the Windows
 * agent's DeskShots scheduler). The config lives in [DeskShotsRepository]; these
 * are the pictures it produces.
 *
 * Firestore layout: children/{childId}/deskShots/{shotId} =
 * {enc: true, data: sealed JPEG (base64, "" when the screen was hidden),
 * h: true when hidden, capturedAtMillis, expireAt}. The image is sealed; there is
 * no per-app metadata (unlike watchShots — the whole screen is one picture).
 * Nothing deletes a shot on download, so every parent gets each one; a TTL policy
 * on `expireAt` removes them after [KEEP_DAYS].
 */
interface DeskShotRepository {

    /**
     * Parent: the newest [limit] shots, live, newest first. Images are inline, so a
     * small page shows the latest quickly; older ones come through [fetchOlder].
     */
    fun observeNewest(childId: String, limit: Long): Flow<List<DeskShotRecord>>

    /** Parent: up to [limit] shots before [beforeMillis], newest first. */
    suspend fun fetchOlder(childId: String, beforeMillis: Long, limit: Long): List<DeskShotRecord>

    /** Parent: decrypt one record; null when it can't be opened yet. */
    suspend fun open(childId: String, record: DeskShotRecord): DeskShot?

    companion object {
        const val KEEP_DAYS = 3
    }
}

/** A stored, still-sealed desktop shot. */
data class DeskShotRecord(
    val id: String,
    val capturedAtMillis: Long,
    val hidden: Boolean,
    val sealedImage: String,
)

/** A decrypted desktop shot; [image] null when the screen was hidden. */
class DeskShot(
    val capturedAtMillis: Long,
    val image: ByteArray?,
)
