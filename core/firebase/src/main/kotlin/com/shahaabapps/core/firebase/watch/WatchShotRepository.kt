package com.shahaabapps.core.firebase.watch

import com.shahaabapps.core.common.AppResult
import kotlinx.coroutines.flow.Flow

/**
 * Screenshots of "Supervised" apps (see AppRule.watchEverySeconds).
 *
 * Firestore layout: children/{childId}/watchShots/{shotId} =
 * {enc: true, e: sealed {p, l, h}, data: sealed JPEG (base64, "" when the app hid
 * its screen), capturedAtMillis, expireAt}. Both the app and the image are sealed.
 * Unlike on-demand screenshots, nothing deletes a shot on download, so every
 * parent gets each one; a TTL policy on `expireAt` removes them after [KEEP_DAYS].
 */
interface WatchShotRepository {

    /**
     * Child: send one capture of [packageName] taken at [capturedAtMillis]. [image]
     * null records that the app hid its screen (a secure window). Fails when the
     * encryption key isn't ready (never written in plaintext).
     */
    suspend fun upload(
        childId: String,
        packageName: String,
        label: String,
        image: ByteArray?,
        capturedAtMillis: Long,
    ): AppResult<Unit>

    /**
     * Parent: the newest [limit] shots, live, newest first. Images are inline, so a
     * small page shows the latest quickly; older ones come through [fetchOlder].
     *
     * The query never changes (no "newer than" time in it), and that matters: the
     * phone's local database answers a query it has seen from what it remembers of
     * it, but a new one by reading every stored shot of the child, images and all.
     * With the time of the last shot in the query it was new after every shot, and
     * that read held up everything else the app was loading for many seconds.
     */
    fun observeNewest(childId: String, limit: Long): Flow<List<WatchShotRecord>>

    /**
     * Parent: up to [limit] shots before [beforeMillis], newest first. Each page is
     * a new query (see [observeNewest]), so ask only when the newest page didn't
     * reach back to what this phone already has.
     */
    suspend fun fetchOlder(childId: String, beforeMillis: Long, limit: Long): List<WatchShotRecord>

    /**
     * Parent: the newest [limit] shots after [sinceMillis], times only, asked of the
     * server directly so nothing is read from or stored in the local database (see
     * [observeNewest]).
     */
    suspend fun listNewer(childId: String, sinceMillis: Long, limit: Int): WatchShotList

    /** Parent: one shot from [listNewer], still sealed; null when it couldn't be read. */
    suspend fun fetchRecord(childId: String, id: String): WatchShotRecord?

    /** Parent: decrypt one record; null when it can't be opened yet. */
    suspend fun open(childId: String, record: WatchShotRecord): WatchShot?

    companion object {
        const val KEEP_DAYS = 3
    }
}

/** A stored shot by its id and time, without its contents. */
data class WatchShotStub(val id: String, val capturedAtMillis: Long)

/** The server's answer to "what is new". */
sealed interface WatchShotList {
    data class Shots(val shots: List<WatchShotStub>) : WatchShotList

    /** No connection just now: ask again later. */
    data object Offline : WatchShotList

    /** The server won't answer this way (no sign-in token, or it said no). */
    data object Refused : WatchShotList
}

/** A stored, still-sealed shot. */
data class WatchShotRecord(
    val id: String,
    val capturedAtMillis: Long,
    val sealedMeta: String,
    val sealedImage: String,
)

/** A decrypted shot; [image] null when the app hid its screen. */
class WatchShot(
    val packageName: String,
    val label: String,
    val capturedAtMillis: Long,
    val image: ByteArray?,
)
