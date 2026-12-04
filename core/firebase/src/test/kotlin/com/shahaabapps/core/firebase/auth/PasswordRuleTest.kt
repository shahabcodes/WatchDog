package com.shahaabapps.core.firebase.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PasswordRuleTest {

    @Test fun meetsTheRule() {
        assertNull(PasswordRule.problem("abcdefgh12"))
        assertNull(PasswordRule.problem("Correct horse 9 battery"))
    }

    @Test fun tooShort() = assertEquals("Use at least 10 characters.", PasswordRule.problem("abc12"))

    @Test fun needsLowercase() = assertEquals("Add a lowercase letter.", PasswordRule.problem("ABCDEFGH12"))

    @Test fun needsNumber() = assertEquals("Add a number.", PasswordRule.problem("abcdefghij"))

    @Test fun mapsServerRefusal() {
        assertNotNull(PasswordRule.friendlyError(Exception("PASSWORD_DOES_NOT_MEET_REQUIREMENTS : Missing password requirements")))
        assertNotNull(PasswordRule.friendlyError(Exception("wrapped", Exception("WEAK_PASSWORD"))))
        assertNull(PasswordRule.friendlyError(Exception("network error")))
    }

    @Test fun signInErrorReadsTheServerText() {
        assertEquals(
            "There's already an account with this email. Sign in instead.",
            PasswordRule.signInError(Exception("EMAIL_EXISTS")),
        )
        assertEquals("That email address doesn't look right.", PasswordRule.signInError(Exception("INVALID_EMAIL")))
        assertEquals(
            "Too many tries. Wait a few minutes, then try again.",
            PasswordRule.signInError(Exception("wrapped", Exception("TOO_MANY_ATTEMPTS_TRY_LATER"))),
        )
        assertEquals("That email or password isn't right.", PasswordRule.signInError(Exception("INVALID_LOGIN_CREDENTIALS")))
    }

    @Test fun signInErrorPrefersThePasswordRule() =
        assertEquals("That password is too weak. ${PasswordRule.HINT}", PasswordRule.signInError(Exception("WEAK_PASSWORD")))

    @Test fun signInErrorFallsBack() {
        assertEquals("Couldn't sign in. Try again.", PasswordRule.signInError(Exception("boom")))
        assertEquals("Couldn't create the account. Try again.", PasswordRule.signInError(Exception("boom"), signUp = true))
    }
}
