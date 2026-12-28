package com.shahaabapps.watchdog.feature.usage

import com.shahaabapps.core.model.AppRule
import com.shahaabapps.core.model.ChildAccount
import com.shahaabapps.watchdog.util.MINUTES_PER_HOUR

/**
 * Who a per-child screen is about: the name parents know them by (a merged
 * child's own name before the phone's profile name), the key their avatar colour
 * is seeded with, and how many phones a saved rule reaches.
 */
data class ChildLabel(
    val name: String,
    val kidKey: String,
    val photoUrl: String? = null,
    val phones: Int = 1,
)

fun ChildAccount.toChildLabel(): ChildLabel = ChildLabel(
    name = kid?.name?.trim()?.ifBlank { null } ?: profile.name.trim().ifBlank { "Your child" },
    kidKey = kidKey,
    photoUrl = profile.photoUrl,
    phones = kid?.phones?.size?.coerceAtLeast(1) ?: 1,
)

/** "Emma's" — for titles like "Emma's apps". */
fun possessive(name: String): String = "$name's"

/** "Emma's phone", or "Emma's phones" when the rules reach several. */
fun phoneOf(child: ChildLabel?): String =
    if (child == null) "your child's phone"
    else "${possessive(child.name)} ${if (child.phones > 1) "phones" else "phone"}"

/** "1h 30m" / "45m" / "2h". */
fun formatDuration(minutes: Int): String {
    val h = minutes / MINUTES_PER_HOUR
    val m = minutes % MINUTES_PER_HOUR
    return when {
        h > 0 && m > 0 -> "${h}h ${m}m"
        h > 0 -> "${h}h"
        else -> "${m}m"
    }
}

/**
 * The snackbar line after a rule save, saying what changed and for whom, e.g.
 * "YouTube limited to 15m a day for Emma".
 */
fun ruleSavedMessage(appLabel: String, rule: AppRule, childName: String?): String {
    val app = appLabel.ifBlank { rule.packageName }
    val who = childName?.ifBlank { null } ?: "your child"
    if (rule.blocked) return "$app closed for $who"
    val parts = buildList {
        if (rule.watchEverySeconds > 0) add("with screenshots")
        rule.dailyLimitMinutes?.let { add("limited to ${formatDuration(it)} a day") }
        if (rule.schedule.isNotEmpty()) add(if (rule.scheduleBlocks) "off at set times" else "allowed only at set times")
        if (rule.noFloating) add("floating player off")
        if (rule.checkPictures) add("pictures checked")
        if (rule.closeWhenHidden) add("no private browsing")
    }
    return if (parts.isEmpty()) "$app allowed for $who" else "$app ${joinParts(parts)} for $who"
}

private fun joinParts(parts: List<String>): String = when (parts.size) {
    1 -> parts[0]
    else -> parts.dropLast(1).joinToString(", ") + " and " + parts.last()
}
