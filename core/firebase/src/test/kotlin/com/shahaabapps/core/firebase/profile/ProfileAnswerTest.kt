package com.shahaabapps.core.firebase.profile

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileAnswerTest {
    @Test fun aProfileCountsWhereverItCameFrom() {
        assertTrue(profileAnswerTrusted(exists = true, fromCache = true))
        assertTrue(profileAnswerTrusted(exists = true, fromCache = false))
    }

    @Test fun onlyTheServerCanSayThereIsNoProfile() {
        assertFalse(profileAnswerTrusted(exists = false, fromCache = true))
        assertTrue(profileAnswerTrusted(exists = false, fromCache = false))
    }
}
