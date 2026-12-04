package com.shahaabapps.core.firebase.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionVerdictTest {

    @Test fun rejectedTokenCodesEndTheSession() {
        listOf("INVALID_REFRESH_TOKEN", "TOKEN_EXPIRED", "USER_NOT_FOUND", "USER_DISABLED").forEach { code ->
            assertTrue(code, SessionVerdict.isRejectedToken("An internal error has occurred. [ $code ]"))
            assertEquals(false, SessionVerdict.of(IllegalStateException("[ $code ]")))
        }
    }

    @Test fun otherFailuresAreUnknown() {
        assertFalse(SessionVerdict.isRejectedToken(null))
        assertFalse(SessionVerdict.isRejectedToken("network error"))
        assertNull(SessionVerdict.of(IllegalStateException("network error")))
        assertNull(SessionVerdict.of(RuntimeException("boom")))
    }
}
