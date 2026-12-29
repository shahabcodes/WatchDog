package com.shahaabapps.core.firebase.request

import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.model.RequestStatus
import com.shahaabapps.core.model.TimeRequest
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ActiveGrantsFlowTest {

    private class FakeRequests(private val list: List<TimeRequest>) : RequestRepository {
        var observed: Pair<String, Long>? = null
        override suspend fun create(childId: String, request: TimeRequest): AppResult<Unit> = AppResult.Success(Unit)
        override fun observe(childId: String, limit: Long): Flow<List<TimeRequest>> {
            observed = childId to limit
            return flowOf(list)
        }
        override suspend fun respond(childId: String, requestId: String, approved: Boolean, grantUntilMillis: Long) =
            AppResult.Success(Unit)
        override suspend fun give(childId: String, appPackage: String, appLabel: String, minutes: Int): AppResult<Unit> =
            AppResult.Success(Unit)
        override suspend fun openAtBedtime(childId: String, minutes: Int): AppResult<Unit> = AppResult.Success(Unit)
        override suspend fun shorten(childId: String, appPackage: String, minutes: Int): AppResult<Int> = AppResult.Success(0)
        override suspend fun cancel(childId: String, requestId: String): AppResult<Unit> = AppResult.Success(Unit)
    }

    private fun grant(pkg: String, until: Long) =
        TimeRequest(appPackage = pkg, status = RequestStatus.APPROVED, grantUntilMillis = until)

    @Test fun readsTheChildsLatestRequests() = runTest {
        val repo = FakeRequests(listOf(grant("a", 500), grant("b", 50)))
        assertEquals(mapOf("a" to 500L), repo.observeActiveGrants("kid", nowMillis = { 100 }).first())
        assertEquals("kid" to 30L, repo.observed)
    }

    @Test fun grantsDropOutAsTimePasses() = runTest {
        val repo = FakeRequests(listOf(grant("a", 45_000), grant("b", 100_000)))
        val seen = repo.observeActiveGrants("kid", refreshMs = 30_000, nowMillis = { currentTime }).take(3).toList()
        assertEquals(
            listOf(mapOf("a" to 45_000L, "b" to 100_000L), mapOf("a" to 45_000L, "b" to 100_000L), mapOf("b" to 100_000L)),
            seen,
        )
    }
}
