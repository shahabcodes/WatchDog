package com.shahaabapps.core.model

/**
 * A website a browser on the child's computer looked up. Gathered by Okiddo Kids
 * for Windows from the system's own DNS look-ups (so it catches private windows
 * too) and sent sealed, since which sites a child visits is end-to-end encrypted.
 */
data class VisitedSite(
    val host: String = "",
    val browser: String = "",
    val times: Int = 1,
    val lastAtMillis: Long = 0L,
    val concern: SiteConcern? = null,
)

/**
 * A flagged look-up — a proxy or an anonymiser — the parent is alerted about.
 * The host and browser are sealed; only the [concern] word reaches the server.
 *
 * Firestore layout: children/{childId}/siteAlerts/{alertId}, holding
 * {enc, e, kind, atMillis}.
 */
data class SiteAlert(
    val id: String = "",
    val host: String = "",
    val browser: String = "",
    val concern: SiteConcern = SiteConcern.PROXY,
    val atMillis: Long = 0L,
)

/** Why a visited site is worth telling a parent about. */
enum class SiteConcern {
    /** A web proxy or "unblocker": the child loads other, blocked sites through it. */
    PROXY,

    /** A VPN, Tor gateway or other tool made to hide where the child goes. */
    ANONYMIZER,
    ;

    companion object {
        /** The server's plaintext word (see Okiddo Kids' `Concern::word`), or null. */
        fun of(word: String?): SiteConcern? = when (word) {
            "proxy" -> PROXY
            "anonymizer" -> ANONYMIZER
            else -> null
        }
    }
}
