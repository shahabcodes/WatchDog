package com.shahaabapps.core.model

/**
 * What the child is asking their parent for. SUPERVISED_ACCESS: use a blocked app
 * with supervision; approving makes the app Supervised (a lasting rule change).
 * LIFT_HOURS: remove an app's allowed/blocked hours; approving clears the rule's
 * schedule (a lasting rule change, no time grant). ALLOW_INSTALL: let an app the
 * install guard stops be installed from outside the Play Store; approving changes
 * the install guard (a lasting policy change, no time grant).
 */
enum class RequestKind { MORE_TIME, UNLOCK_APP, EXTEND_BEDTIME, USE_IN_SCHOOL, SUPERVISED_ACCESS, LIFT_HOURS, ALLOW_INSTALL }

/** Where the request stands. */
enum class RequestStatus { PENDING, APPROVED, DENIED }

/**
 * A child's "ask" to their parent (e.g. more screen time, or to unlock an app).
 * The child (Shield) creates it; a linked parent (Watch Dog) approves or denies.
 *
 * Firestore: `children/{childId}/requests/{id}`.
 */
data class TimeRequest(
    val id: String = "",
    val kind: RequestKind = RequestKind.MORE_TIME,
    /** For UNLOCK_APP / USE_IN_SCHOOL / SUPERVISED_ACCESS: which app. Blank otherwise. */
    val appPackage: String = "",
    val appLabel: String = "",
    /** Extra minutes requested (MORE_TIME / EXTEND_BEDTIME). */
    val minutes: Int = 0,
    val status: RequestStatus = RequestStatus.PENDING,
    val createdAtMillis: Long = 0L,
    val respondedAtMillis: Long = 0L,
    /**
     * When the parent's approval expires (absolute wall-clock millis). Set by the
     * parent when approving to control how long the app stays available; 0 means
     * "use the default window for this kind".
     */
    val grantUntilMillis: Long = 0L,
    /** Watch Dog only: which of the child's phones asked, and its label ("" for one phone). */
    val childId: String = "",
    val phone: String = "",
) {
    /** A short child-facing summary of the ask. */
    val summary: String
        get() = when (kind) {
            RequestKind.MORE_TIME ->
                if (appLabel.isNotBlank()) "$minutes more minutes of $appLabel" else "$minutes more minutes"
            RequestKind.UNLOCK_APP -> "to unlock ${appLabel.ifBlank { "an app" }}"
            RequestKind.EXTEND_BEDTIME -> "to stay up $minutes more minutes"
            RequestKind.USE_IN_SCHOOL -> "to use ${appLabel.ifBlank { "an app" }} during school"
            RequestKind.SUPERVISED_ACCESS -> "to use ${appLabel.ifBlank { "an app" }} with supervision (you get screenshots)"
            RequestKind.LIFT_HOURS -> "to remove the set hours on ${appLabel.ifBlank { "an app" }}"
            RequestKind.ALLOW_INSTALL -> "to install ${appLabel.ifBlank { "an app" }} from outside the Play Store"
        }
}

/**
 * Apps the parent let through for now: approved asks for an app whose
 * [TimeRequest.grantUntilMillis] is still after [nowMillis], by package, to the
 * latest such time.
 */
fun activeGrants(requests: List<TimeRequest>, nowMillis: Long): Map<String, Long> =
    requests.filter {
        it.status == RequestStatus.APPROVED && it.appPackage.isNotBlank() && it.grantUntilMillis > nowMillis
    }.groupBy { it.appPackage }.mapValues { (_, r) -> r.maxOf { it.grantUntilMillis } }
