package com.shahaabapps.core.firebase.child

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkedChildrenGateTest {
    @Test
    fun anEmptySavedCopyIsNotNoChildren() {
        assertFalse(LinkedChildrenGate.trust(count = 0, fromCache = true))
    }

    @Test
    fun theServerSayingNoChildrenIsBelieved() {
        assertTrue(LinkedChildrenGate.trust(count = 0, fromCache = false))
    }

    @Test
    fun childrenFromEitherSourceShowAtOnce() {
        assertTrue(LinkedChildrenGate.trust(count = 2, fromCache = true))
        assertTrue(LinkedChildrenGate.trust(count = 1, fromCache = false))
    }
}
