package com.shahaabapps.core.firebase.sites

import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.model.SiteAlert
import com.shahaabapps.core.model.VisitedSite
import kotlinx.coroutines.flow.Flow

/**
 * The sites a child's browsers looked up, for the parent to see, and the flagged
 * look-ups (proxy/anonymiser) they are alerted about.
 *
 * Firestore layout:
 *  - children/{childId}/sites/recent  — {enc, e, updatedAtMillis}: the newest report,
 *    a sealed list of recent sites (host, browser, count, last seen, concern tag).
 *  - children/{childId}/siteAlerts/{alertId} — {enc, e, kind, atMillis}: one flagged
 *    look-up; the host/browser are sealed, only the concern word is plaintext.
 */
interface SitesRepository {

    /** The latest sealed report of recent sites, decrypted; empty until one arrives. */
    fun observeRecentSites(childId: String): Flow<List<VisitedSite>>

    /** The flagged look-ups, newest first, decrypted. */
    fun observeAlerts(childId: String): Flow<List<SiteAlert>>

    /** Fetch and decrypt one alert (for the parent's notification); null if missing. */
    suspend fun getAlert(childId: String, alertId: String): SiteAlert?

    /** Parent clears one alert. */
    suspend fun clearAlert(childId: String, alertId: String): AppResult<Unit>

    /** Parent deletes alerts recorded before [cutoffMillis], to keep the list small. */
    suspend fun deleteAlertsOlderThan(childId: String, cutoffMillis: Long): AppResult<Unit>
}
