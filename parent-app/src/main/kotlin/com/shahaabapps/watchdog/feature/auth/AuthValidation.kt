package com.shahaabapps.watchdog.feature.auth

import com.shahaabapps.core.firebase.auth.PasswordRule

/**
 * The sign-up strength meter's score, 0 to 4: one point each for the minimum
 * length, mixed case, a digit, and a symbol (or 14+ characters).
 */
internal fun passwordStrengthScore(pw: String): Int {
    var score = 0
    if (pw.length >= PasswordRule.MIN_LENGTH) score++
    if (pw.any { it.isUpperCase() } && pw.any { it.isLowerCase() }) score++
    if (pw.any { it.isDigit() }) score++
    if (pw.any { !it.isLetterOrDigit() } || pw.length >= 14) score++
    return score
}

/** The two-factor step can be submitted: a backup code typed, or all six digits. */
internal fun mfaCodeReady(useBackupCode: Boolean, backupCode: String, mfaCode: String): Boolean =
    if (useBackupCode) backupCode.isNotBlank() else mfaCode.length == 6
