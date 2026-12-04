package com.shahaabapps.shield.enforcement

import com.shahaabapps.core.model.RequestKind
import com.shahaabapps.core.model.RequestStatus
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.shield.MILLIS_PER_MINUTE

/**
 * Temporary parent-approved exceptions, recomputed from the requests feed.
 * [appGrantUntil]: per-package "allow until" (approved unlock / more-time /
 * use-in-school). [focusGrantUntil]: suspend ALL focus-window blocking until
 * this time (approved bedtime extension / general more-time).
 */
internal data class GrantWindows(
    val appGrantUntil: Map<String, Long> = emptyMap(),
    /** When each app's active grant was approved (its `respondedAtMillis` anchor). */
    val appGrantSince: Map<String, Long> = emptyMap(),
    val focusGrantUntil: Long = 0L,
) {
    /**
     * A grant only counts while it is at least as new as the app's last rule
     * change, so re-blocking an app (which bumps updatedAtMillis) immediately
     * voids a lingering approval.
     */
    fun appAllowed(packageName: String, now: Long, ruleUpdatedAt: Long): Boolean =
        (appGrantUntil[packageName] ?: 0L) > now &&
            (appGrantSince[packageName] ?: 0L) >= ruleUpdatedAt

    fun focusSuppressed(now: Long): Boolean = focusGrantUntil > now

    companion object {
        val NONE = GrantWindows()

        /**
         * Rebuilds the grant windows from the current requests. Windows are anchored to
         * each approval's `respondedAtMillis`, so applying is idempotent and naturally
         * stale-safe (an old approval whose window has passed grants nothing), and it
         * survives a service restart since the feed simply re-emits.
         */
        fun from(requests: List<TimeRequest>): GrantWindows {
            val apps = HashMap<String, Long>()
            val since = HashMap<String, Long>()
            var focusUntil = 0L
            for (r in requests) {
                val (base, until) = timeGrantOf(r) ?: continue
                val pkg = r.appPackage
                when {
                    // Bedtime extension (and general "more time" with no app) lifts the
                    // whole focus window for everyone.
                    r.kind == RequestKind.EXTEND_BEDTIME || pkg.isBlank() ->
                        focusUntil = maxOf(focusUntil, until)
                    // Keep the longest-running grant for the app, remembering when it
                    // was approved so a later rule change can override it.
                    until > (apps[pkg] ?: 0L) -> { apps[pkg] = until; since[pkg] = base }
                }
            }
            return GrantWindows(apps, since, focusUntil)
        }

        /**
         * The time-boxed exception an approved ask gives, as (approved at, until), or
         * null when it gives none. Approving supervised access changes the app's rule
         * instead (Supervised), lifting hours changes the rule too, and allowing an
         * install changes the install guard instead (no time grant).
         */
        private fun timeGrantOf(r: TimeRequest): Pair<Long, Long>? {
            if (r.status != RequestStatus.APPROVED || r.kind in RULE_CHANGING_KINDS) return null
            val base = if (r.respondedAtMillis > 0) r.respondedAtMillis else r.createdAtMillis
            if (base <= 0L) return null
            // The parent can set an explicit end when approving; otherwise use the
            // default window for this kind.
            val until = if (r.grantUntilMillis > 0L) r.grantUntilMillis else base + grantDurationMs(r)
            return base to until
        }

        private val RULE_CHANGING_KINDS =
            setOf(RequestKind.SUPERVISED_ACCESS, RequestKind.LIFT_HOURS, RequestKind.ALLOW_INSTALL)

        /** An approved "more time" / bedtime extension without minutes lasts this long. */
        private const val DEFAULT_EXTRA_MINUTES = 15

        /** An approved unlock / school use without minutes lasts this long. */
        private const val DEFAULT_UNLOCK_MINUTES = 60

        /** How long an approved ask stays in effect, from when the parent approved it. */
        private fun grantDurationMs(r: TimeRequest): Long {
            val minutes = when (r.kind) {
                RequestKind.MORE_TIME, RequestKind.EXTEND_BEDTIME -> if (r.minutes > 0) r.minutes else DEFAULT_EXTRA_MINUTES
                RequestKind.UNLOCK_APP, RequestKind.USE_IN_SCHOOL, RequestKind.SUPERVISED_ACCESS,
                RequestKind.LIFT_HOURS, RequestKind.ALLOW_INSTALL -> if (r.minutes > 0) r.minutes else DEFAULT_UNLOCK_MINUTES
            }
            return minutes * MILLIS_PER_MINUTE
        }
    }
}
