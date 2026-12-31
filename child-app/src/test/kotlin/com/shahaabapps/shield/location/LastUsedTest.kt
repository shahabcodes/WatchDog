package com.shahaabapps.shield.location

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LastUsedTest {
    @Test fun anAppInFrontOrLeavingItIsUse() {
        assertTrue(LastUsed.isUse(1, "com.example.Game"))
        assertTrue(LastUsed.isUse(2, "com.example.Game"))
        assertTrue(LastUsed.isUse(1, null))
    }

    @Test fun aLitScreenANotificationAndTheRingAreNot() {
        assertFalse(LastUsed.isUse(15, null)) // the screen came on
        assertFalse(LastUsed.isUse(16, null)) // the screen went off
        assertFalse(LastUsed.isUse(12, null)) // a notification was shown
        assertFalse(LastUsed.isUse(1, RingActivity::class.java.name))
    }
}
