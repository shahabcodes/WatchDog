package com.shahaabapps.core.firebase.usage

import com.shahaabapps.core.common.AppResult
import kotlinx.coroutines.flow.Flow

/**
 * Per-day, per-app screen time.
 * Firestore: children/{childId}/usage/{yyyy-MM-dd} = { apps: {package: minutes} }
 */
interface UsageRepository {

    /** Child: report today's per-app usage (minutes). */
    suspend fun reportUsage(childId: String, date: String, usageMinutes: Map<String, Int>): AppResult<Unit>

    /** Parent: observe a day's usage (package -> minutes). */
    fun observeUsage(childId: String, date: String): Flow<Map<String, Int>>

    /**
     * Observe total screen-time minutes per day from [sinceDate] (inclusive,
     * yyyy-MM-dd) onward, as a map of date -> total minutes. Days with no data are
     * absent. Only [knownPackages] count (see [screenTimeMinutes]).
     */
    fun observeDailyTotals(childId: String, sinceDate: String, knownPackages: Set<String>): Flow<Map<String, Int>>

    /** Re-writes any still-plaintext day docs so they become E2E-encrypted. */
    suspend fun reencryptPlaintext(childId: String)
}
