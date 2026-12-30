package com.shahaabapps.watchdog.messaging

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RingStopMemoryTest {

    @Test
    fun aNoticeWithNoStopBeforeItIsTheChilds() {
        assertFalse(RingStopMemory().isOwn(nowMs = 1_000L))
    }

    @Test
    fun aNoticeSoonAfterThisPhoneStoppedTheRingIsItsOwn() {
        val memory = RingStopMemory()
        memory.stopped(nowMs = 1_000L)
        assertTrue(memory.isOwn(nowMs = 4_000L))
    }

    @Test
    fun oneStopAnswersForOneNotice() {
        val memory = RingStopMemory()
        memory.stopped(nowMs = 1_000L)
        assertTrue(memory.isOwn(nowMs = 2_000L))
        // The next ring was stopped by the child: that one is told.
        assertFalse(memory.isOwn(nowMs = 3_000L))
    }

    @Test
    fun aStopIsForgottenAfterHalfAMinute() {
        val memory = RingStopMemory()
        memory.stopped(nowMs = 1_000L)
        assertFalse(memory.isOwn(nowMs = 31_001L))
        // And it stays forgotten.
        assertFalse(memory.isOwn(nowMs = 31_002L))
    }

    @Test
    fun aStopStillCountsAtTheEndOfItsHalfMinute() {
        val memory = RingStopMemory()
        memory.stopped(nowMs = 1_000L)
        assertTrue(memory.isOwn(nowMs = 31_000L))
    }

    @Test
    fun twoDevicesStoppedAnswerForTwoNotices() {
        val memory = RingStopMemory()
        memory.stopped(nowMs = 1_000L)
        memory.stopped(nowMs = 1_100L)
        assertTrue(memory.isOwn(nowMs = 2_000L))
        assertTrue(memory.isOwn(nowMs = 2_500L))
        assertFalse(memory.isOwn(nowMs = 3_000L))
    }

    @Test
    fun anOldStopDoesNotHideANewOne() {
        val memory = RingStopMemory()
        memory.stopped(nowMs = 1_000L)
        memory.stopped(nowMs = 40_000L)
        assertTrue(memory.isOwn(nowMs = 41_000L))
        assertFalse(memory.isOwn(nowMs = 42_000L))
    }
}
