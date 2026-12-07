package com.shahaabapps.watchdog.feature.alerts

import com.shahaabapps.core.model.GeofenceEvent
import com.shahaabapps.core.model.RequestStatus
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.watchdog.messaging.BellLog
import org.junit.Assert.assertEquals
import org.junit.Test

class MergeHistoryTest {
    private val now = 10 * 24 * 60 * 60 * 1000L

    private fun place(at: Long) = AlertItem(GeofenceEvent(id = "e$at", timestampMillis = at), placeName = "Home", known = true)
    private fun answered(at: Long, status: RequestStatus = RequestStatus.APPROVED) =
        TimeRequest(id = "r$at", status = status, respondedAtMillis = at)
    private fun blocked(at: Long) = BellLog.Attempt("c", "com.app", "App", "Blocked by you", at, 1)

    @Test fun mergesAllKindsNewestFirst() {
        val rows = mergeHistory(listOf(place(now - 300)), listOf(answered(now - 100)), listOf(blocked(now - 200)), 0, now)
        assertEquals(listOf(now - 100, now - 200, now - 300), rows.map { it.atMillis })
        assertEquals(listOf(FeedRow.Answered::class, FeedRow.Blocked::class, FeedRow.Place::class), rows.map { it::class })
    }

    @Test fun leavesOutPendingAsks() {
        val rows = mergeHistory(emptyList(), listOf(answered(now - 100, RequestStatus.PENDING)), emptyList(), 0, now)
        assertEquals(0, rows.size)
    }

    @Test fun keepsDeniedAsks() {
        val rows = mergeHistory(emptyList(), listOf(answered(now - 100, RequestStatus.DENIED)), emptyList(), 0, now)
        assertEquals(1, rows.size)
    }

    @Test fun dropsAsksOlderThanAWeek() {
        val rows = mergeHistory(emptyList(), listOf(answered(now - HISTORY_MS - 1), answered(now - HISTORY_MS + 1)), emptyList(), 0, now)
        assertEquals(listOf(now - HISTORY_MS + 1), rows.map { it.atMillis })
    }

    @Test fun dropsAsksAnsweredBeforeClearAll() {
        val rows = mergeHistory(
            emptyList(),
            listOf(answered(now - 500), answered(now - 50)),
            emptyList(),
            clearedAt = now - 100,
            nowMillis = now,
        )
        assertEquals(listOf(now - 50), rows.map { it.atMillis })
    }

    @Test fun foldsAnAttemptIntoTheAskThatFollowedIt() {
        val ask = TimeRequest(id = "r", appPackage = "com.app", childId = "c", createdAtMillis = now - 170, status = RequestStatus.PENDING)
        val rows = mergeHistory(emptyList(), listOf(ask), listOf(blocked(now - 200)), 0, now)
        assertEquals(0, rows.size)
        val later = ask.copy(createdAtMillis = now - 200 + 2 * ASK_FOLDS_ATTEMPT_MS)
        assertEquals(1, mergeHistory(emptyList(), listOf(later), listOf(blocked(now - 200)), 0, now).size)
    }

    @Test fun emptyInputsGiveEmptyHistory() {
        assertEquals(emptyList<FeedRow>(), mergeHistory(emptyList(), emptyList(), emptyList(), 0, now))
    }
}
