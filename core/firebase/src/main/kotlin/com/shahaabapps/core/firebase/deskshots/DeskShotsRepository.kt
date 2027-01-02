package com.shahaabapps.core.firebase.deskshots

import com.google.firebase.firestore.FirebaseFirestore
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.common.Diag
import com.shahaabapps.core.common.runCatchingResult
import com.shahaabapps.core.firebase.listenFlow
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

/**
 * Whether a desktop/laptop takes a regular screenshot of the whole screen, and how
 * often. It is on by default; a parent changes it from Watch Dog, and the Windows
 * child (okiddo-agent) reads it to drive its capture schedule. Phones ignore it.
 */
data class DeskShotsConfig(
    val on: Boolean = true,
    val everyMinutes: Int = DEFAULT_EVERY_MINUTES,
) {
    companion object {
        /** The interval used when a parent has chosen none (kept in step with the Windows agent). */
        const val DEFAULT_EVERY_MINUTES = 5

        /** The intervals a parent may pick, in minutes. */
        val CHOICES = listOf(1, 5, 10, 15, 30)
    }
}

/**
 * Firestore layout: `children/{childId}/settings/deskShots` { on, everyMinutes }.
 * The parent writes it from Watch Dog; the Windows child reads it. Absent means on
 * with the default interval.
 */
interface DeskShotsRepository {
    fun observe(childId: String): Flow<DeskShotsConfig>
    suspend fun set(childId: String, config: DeskShotsConfig): AppResult<Unit>
}

class FirebaseDeskShotsRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
) : DeskShotsRepository {

    override fun observe(childId: String): Flow<DeskShotsConfig> = listenFlow {
        val registration = doc(childId).addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error); return@addSnapshotListener
            }
            if (snapshot == null || !snapshot.exists()) {
                trySend(DeskShotsConfig())
                return@addSnapshotListener
            }
            val on = snapshot.getBoolean("on") ?: true
            val every = (snapshot.getLong("everyMinutes") ?: DeskShotsConfig.DEFAULT_EVERY_MINUTES.toLong())
                .toInt()
                .coerceAtLeast(1)
            trySend(DeskShotsConfig(on = on, everyMinutes = every))
        }
        awaitClose { registration.remove() }
    }

    override suspend fun set(childId: String, config: DeskShotsConfig): AppResult<Unit> =
        runCatchingResult {
            Diag.action("deskShots.set", "childId=$childId on=${config.on} every=${config.everyMinutes}")
            doc(childId).set(
                mapOf(
                    "on" to config.on,
                    "everyMinutes" to config.everyMinutes.toLong(),
                    "updatedAtMillis" to System.currentTimeMillis(),
                ),
            ).await()
            Unit
        }

    private fun doc(childId: String) =
        firestore.collection("children").document(childId)
            .collection("settings").document("deskShots")
}
