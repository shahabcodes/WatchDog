package com.shahaabapps.core.firebase.auth

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.common.Diag
import com.shahaabapps.core.common.runCatchingResult
import com.shahaabapps.core.firebase.callSafely
import javax.inject.Inject

/**
 * Deletes the signed-in account and everything kept for it (the deleteAccount
 * Cloud Function), then signs out. A parent must have just confirmed their
 * password ([AuthRepository.reauthenticate]). A supervised Shield phone is
 * refused by the server: only a parent can remove it.
 */
class AccountDeleter @Inject constructor(
    private val auth: FirebaseAuth,
) {
    private val functions get() = FirebaseFunctions.getInstance()

    suspend fun delete(): AppResult<Unit> =
        runCatchingResult {
            Diag.action("auth.deleteAccount")
            functions.getHttpsCallable("deleteAccount").callSafely(name = "deleteAccount")
            // The account is gone on the server: clear this phone too.
            runCatching { auth.signOut() }
            Unit
        }
}
