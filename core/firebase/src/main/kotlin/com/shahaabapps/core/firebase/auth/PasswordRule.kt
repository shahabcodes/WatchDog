package com.shahaabapps.core.firebase.auth

/**
 * The password rule for new and changed passwords. It matches the project's
 * server password policy (Identity Platform), so the app can say what's missing
 * before the server refuses. Existing passwords still sign in.
 */
object PasswordRule {
    const val MIN_LENGTH = 10

    /** Shown under password fields. */
    const val HINT = "At least $MIN_LENGTH characters, with a lowercase letter and a number."

    /** What [password] still needs, or null when it meets the rule. */
    fun problem(password: String): String? = when {
        password.length < MIN_LENGTH -> "Use at least $MIN_LENGTH characters."
        password.none { it.isLowerCase() } -> "Add a lowercase letter."
        password.none { it.isDigit() } -> "Add a number."
        else -> null
    }

    /** A clear message when the server refused a password for not meeting the policy. */
    fun friendlyError(error: Throwable): String? {
        val text = generateSequence(error) { it.cause }.mapNotNull { it.message }.joinToString(" ")
        return when {
            "PASSWORD_DOES_NOT_MEET_REQUIREMENTS" in text || "WEAK_PASSWORD" in text ->
                "That password is too weak. $HINT"
            else -> null
        }
    }

    /** A sign-in or sign-up failure in plain words (Firebase's own text is technical). */
    fun signInError(error: Throwable, signUp: Boolean = false): String {
        friendlyError(error)?.let { return it }
        val code = (error as? com.google.firebase.auth.FirebaseAuthException)?.errorCode.orEmpty()
        val text = generateSequence(error) { it.cause }.mapNotNull { it.message }.joinToString(" ")
        return when {
            error is com.google.firebase.FirebaseNetworkException ->
                "No internet connection. Check it and try again."
            code == "ERROR_EMAIL_ALREADY_IN_USE" || "EMAIL_EXISTS" in text ->
                "There's already an account with this email. Sign in instead."
            code == "ERROR_INVALID_EMAIL" || "INVALID_EMAIL" in text -> "That email address doesn't look right."
            code == "ERROR_TOO_MANY_REQUESTS" || "TOO_MANY_ATTEMPTS" in text ->
                "Too many tries. Wait a few minutes, then try again."
            code == "ERROR_USER_DISABLED" -> "This account has been turned off."
            error is com.google.firebase.auth.FirebaseAuthInvalidCredentialsException ||
                error is com.google.firebase.auth.FirebaseAuthInvalidUserException ||
                "INVALID_LOGIN_CREDENTIALS" in text || "password is invalid" in text ->
                "That email or password isn't right."
            else -> if (signUp) "Couldn't create the account. Try again." else "Couldn't sign in. Try again."
        }
    }
}
