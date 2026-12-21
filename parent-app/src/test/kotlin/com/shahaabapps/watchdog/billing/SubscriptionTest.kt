package com.shahaabapps.watchdog.billing

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SubscriptionTest {
    private fun locked(status: SubStatus, last: SubStatus? = null, required: Boolean = true) =
        Subscription.locked(required, status, last)

    @Test
    fun `a build that doesn't ask for a subscription never locks`() {
        SubStatus.entries.forEach { assertFalse(locked(it, SubStatus.NONE, required = false)) }
    }

    @Test
    fun `an active subscription opens Watch Dog whatever was known before`() {
        assertFalse(locked(SubStatus.ACTIVE))
        assertFalse(locked(SubStatus.ACTIVE, SubStatus.NONE))
    }

    @Test
    fun `no subscription locks`() {
        assertTrue(locked(SubStatus.NONE))
        assertTrue(locked(SubStatus.NONE, SubStatus.ACTIVE))
    }

    @Test
    fun `when Play doesn't answer its last answer counts`() {
        assertTrue(locked(SubStatus.UNKNOWN, SubStatus.NONE))
        assertFalse(locked(SubStatus.UNKNOWN, SubStatus.ACTIVE))
    }

    @Test
    fun `someone Play has never answered for isn't locked out`() {
        assertFalse(locked(SubStatus.UNKNOWN, null))
    }
}
