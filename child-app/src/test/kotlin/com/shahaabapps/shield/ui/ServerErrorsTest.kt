package com.shahaabapps.shield.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerErrorsTest {

    // The reasons in functions/test/push.test.js (ERROR_REASONS) that the functions this app
    // calls can raise: startPairing, respondToParentRequest, respondToParentRemoval,
    // linkedParentInfo, verifyRemovalPin, completeRestore and deleteAccount.
    private val reasons = listOf(
        "account.reauth", "account.supervised", "auth.signIn", "child.notLinked", "input.invalid", "pairing.cooloffAdd",
        "pairing.cooloffRemove", "pairing.removalExpired", "pairing.requestExpired", "pairing.requestGone",
        "pairing.setUpFirst", "pin.locked", "pin.none", "pin.notSetUp", "pin.wrong", "rate.hour", "restore.nothingToFinish",
    )

    @Test fun everyReasonHasWords() {
        assertEquals(reasons.sorted(), serverErrors.keys.sorted())
        reasons.forEach { reason ->
            val text = serverWords(mapOf("reason" to reason, "left" to "3", "minutes" to "15"))
            assertTrue(reason, !text.isNullOrBlank() && !text.contains('%'))
        }
    }

    @Test fun saysTheSameAsTheServer() {
        assertEquals("Incorrect PIN. 3 tries left.", serverWords(mapOf("reason" to "pin.wrong", "left" to "3")))
        assertEquals("Incorrect PIN. 1 try left.", serverWords(mapOf("reason" to "pin.wrong", "left" to 1)))
        assertEquals("Incorrect PIN", serverWords(mapOf("reason" to "pin.wrong")))
        assertEquals("Too many wrong PINs. Try again in 1 minute.", serverWords(mapOf("reason" to "pin.locked", "minutes" to "1")))
        assertEquals("Too many wrong PINs. Try again in 30 minutes.", serverWords(mapOf("reason" to "pin.locked", "minutes" to "30")))
        assertEquals("That request is no longer pending.", serverWords(mapOf("reason" to "pairing.requestGone")))
    }

    @Test fun anythingElseKeepsTheErrorsOwnMessage() {
        assertNull(serverWords(mapOf("reason" to "something.new")))
        assertNull(serverWords(mapOf("reason" to "pin.locked")))
        assertNull(serverWords(emptyMap<String, Any>()))
        assertNull(serverWords(IllegalStateException("x")))
    }
}
