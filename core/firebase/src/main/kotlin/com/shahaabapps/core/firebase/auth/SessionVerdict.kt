package com.shahaabapps.core.firebase.auth

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import kotlinx.coroutines.TimeoutCancellationException

/**
 * What a failed ID-token refresh says about the session: false when it is gone
 * (the account or its refresh token was rejected), null when it can't be told
 * (offline, timed out, or an unknown failure).
 */
internal object SessionVerdict {
    /** Server codes that mean the refresh token itself was rejected. */
    private val REJECTED_TOKEN_CODES = listOf("INVALID_REFRESH_TOKEN", "TOKEN_EXPIRED", "USER_NOT_FOUND", "USER_DISABLED")

    fun of(error: Exception): Boolean? = when (error) {
        is FirebaseNetworkException, is TimeoutCancellationException -> null
        is FirebaseAuthInvalidUserException, is FirebaseAuthInvalidCredentialsException -> false
        else -> if (isRejectedToken(error.message)) false else null
    }

    fun isRejectedToken(message: String?): Boolean {
        val m = message.orEmpty()
        return REJECTED_TOKEN_CODES.any { it in m }
    }
}
