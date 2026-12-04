package com.shahaabapps.watchdog.feature.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthValidationTest {

    @Test
    fun emptyPasswordScoresZero() {
        assertEquals(0, passwordStrengthScore(""))
    }

    @Test
    fun eachRuleAddsAPoint() {
        assertEquals(1, passwordStrengthScore("abc1"))
        assertEquals(1, passwordStrengthScore("abcdefghij"))
        assertEquals(2, passwordStrengthScore("Abcdefghij"))
        assertEquals(3, passwordStrengthScore("Abcdefghij1"))
        assertEquals(4, passwordStrengthScore("Abcdefghij1!"))
    }

    @Test
    fun fourteenCharactersCountLikeASymbol() {
        assertEquals(2, passwordStrengthScore("abcdefghijklmn"))
        assertEquals(4, passwordStrengthScore("Abcdefghijklm1"))
    }

    @Test
    fun mfaNeedsAllSixDigits() {
        assertFalse(mfaCodeReady(useBackupCode = false, backupCode = "", mfaCode = ""))
        assertFalse(mfaCodeReady(useBackupCode = false, backupCode = "ABCDE-12345", mfaCode = "12345"))
        assertTrue(mfaCodeReady(useBackupCode = false, backupCode = "", mfaCode = "123456"))
    }

    @Test
    fun backupCodeNeedsSomeText() {
        assertFalse(mfaCodeReady(useBackupCode = true, backupCode = "  ", mfaCode = "123456"))
        assertTrue(mfaCodeReady(useBackupCode = true, backupCode = "ABCDE-12345", mfaCode = ""))
    }
}
