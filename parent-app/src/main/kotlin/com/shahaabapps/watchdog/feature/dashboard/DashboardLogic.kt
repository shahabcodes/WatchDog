package com.shahaabapps.watchdog.feature.dashboard

import com.shahaabapps.core.model.PairingData
import com.shahaabapps.watchdog.util.MINUTE_MS

/** Pure decisions behind [DashboardViewModel] and [ChildRestore]. */

/**
 * Why a re-scanned QR can't verify an already-linked child's key, or null when it
 * can. [expectedChildId], when given, guards against scanning the wrong device's code.
 */
internal fun verifyQrProblem(pairing: PairingData?, expectedChildId: String?): String? = when {
    pairing == null -> "That isn't a valid pairing code."
    expectedChildId != null && pairing.childId != expectedChildId -> "That code is for a different device."
    pairing.childPublicKey == null -> "This device's app is out of date — update Okiddo Kids, then try again."
    else -> null
}

/** What a link waiting on the child's phone ends as: true = approved, false = Deny, null = no answer in time. */
internal fun approvalOutcome(answer: Boolean?, childId: String): LinkState = when (answer) {
    true -> LinkState.Success(null, childId)
    false -> LinkState.Error("Your child's phone said no. If that was a mistake, scan a fresh code from Okiddo Kids.")
    null -> LinkState.Error("The child's phone didn't approve in time. Scan a fresh code to try again.")
}

/**
 * Minutes a restore waits for the other parents, from the `restoreChild` reply
 * ([response]'s `pendingUntilMillis`): 0 when it doesn't wait, else at least 1.
 */
internal fun restoreWaitMinutes(response: Any?, nowMillis: Long): Int {
    val until = ((response as? Map<*, *>)?.get("pendingUntilMillis") as? Number)?.toLong() ?: 0L
    return if (until > 0) ((until - nowMillis) / MINUTE_MS).toInt().coerceAtLeast(1) else 0
}

/** The [ids] whose matching [flags] entry is true. */
internal fun flaggedIds(ids: List<String>, flags: Array<Boolean>): Set<String> =
    ids.filterIndexed { i, _ -> flags[i] }.toSet()
