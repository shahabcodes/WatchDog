package com.shahaabapps.core.firebase.messaging

import android.content.Context
import com.google.firebase.firestore.FirebaseFirestore
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.common.runCatchingResult
import com.shahaabapps.core.firebase.RecentWrites
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

/**
 * Stores a parent's FCM registration tokens so the geofence Cloud Function can
 * push enter/exit alerts to their devices.
 *
 * Firestore layout: `users/{userId}/fcmTokens/{token}`.
 */
interface MessagingTokenRepository {
    suspend fun registerToken(userId: String, token: String): AppResult<Unit>
    suspend fun removeToken(userId: String, token: String): AppResult<Unit>
}

class FirebaseMessagingTokenRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    @ApplicationContext context: Context,
) : MessagingTokenRepository {

    // The same token was re-registered at every start; now only a new one (or once a day).
    private val recent = RecentWrites(context, "fcm_token_writes")

    override suspend fun registerToken(userId: String, token: String): AppResult<Unit> {
        if (recent.isFresh(userId, token)) return AppResult.Success(Unit)
        return runCatchingResult {
            firestore.collection("users").document(userId)
                .collection("fcmTokens").document(token)
                .set(
                    mapOf(
                        "platform" to "android",
                        "updatedAtMillis" to System.currentTimeMillis(),
                    ),
                )
                .await()
            recent.remember(userId, token)
            Unit
        }
    }

    override suspend fun removeToken(userId: String, token: String): AppResult<Unit> =
        runCatchingResult {
            recent.forget(userId)
            firestore.collection("users").document(userId)
                .collection("fcmTokens").document(token)
                .delete()
                .await()
            Unit
        }
}
