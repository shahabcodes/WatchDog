package com.shahaabapps.watchdog.feature.security

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeleteAccountTest {
    @Test
    fun `only the word confirms`() {
        assertTrue(DeleteAccount.confirmed("DELETE"))
        assertTrue(DeleteAccount.confirmed(" delete "))
        assertFalse(DeleteAccount.confirmed(""))
        assertFalse(DeleteAccount.confirmed("DELET"))
    }

    @Test
    fun `needs both the password and the word`() {
        assertFalse(DeleteAccountUiState(password = "x").canSubmit)
        assertFalse(DeleteAccountUiState(typed = "DELETE").canSubmit)
        assertTrue(DeleteAccountUiState(password = "x", typed = "DELETE").canSubmit)
        assertFalse(DeleteAccountUiState(password = "x", typed = "DELETE", busy = true).canSubmit)
    }
}
