package com.shahaabapps.watchdog.messaging

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerErrorsTest {

    // Reasons from functions/test/push.test.js (ERROR_REASONS) that only Okiddo Kids can meet.
    private val childOnly = setOf(
        "account.supervised", "pairing.cooloffAdd", "pairing.cooloffRemove", "pairing.removalExpired",
        "pairing.requestExpired", "pairing.requestGone", "pin.locked", "pin.none", "pin.notSetUp", "pin.wrong",
        "restore.nothingToFinish",
    )

    @Test fun everyReasonHasWords() {
        assertTrue(serverErrors.keys.none { it in childOnly })
        serverErrors.keys.forEach { reason ->
            val text = serverWords(mapOf("reason" to reason, "max" to "4", "minutes" to "15"))
            assertTrue(reason, !text.isNullOrBlank() && !text.contains('%'))
        }
    }

    @Test fun saysTheSameAsTheServer() {
        assertEquals("A child can have up to 4 phones.", serverWords(mapOf("reason" to "kids.tooMany", "max" to 4)))
        assertEquals("Wrong password or backup code.", serverWords(mapOf("reason" to "mfa.wrong")))
    }

    @Test fun anythingElseKeepsTheErrorsOwnMessage() {
        assertNull(serverWords(mapOf("reason" to "something.new")))
        assertNull(serverWords(mapOf("reason" to "kids.tooMany")))
        assertNull(serverWords(emptyMap<String, Any>()))
        assertNull(serverWords(IllegalStateException("x")))
        assertNull(serverWords(null as Throwable?))
    }
}
