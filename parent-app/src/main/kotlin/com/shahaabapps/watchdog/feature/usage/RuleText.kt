package com.shahaabapps.watchdog.feature.usage

import com.shahaabapps.core.model.AppRule
import com.shahaabapps.core.model.ChildAccount
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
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
    name = kid?.name?.trim()?.ifBlank { null } ?: profile.name.trim().ifBlank { str(R.string.p_your_child) },
    kidKey = kidKey,
    photoUrl = profile.photoUrl,
    phones = kid?.phones?.size?.coerceAtLeast(1) ?: 1,
)

/** "Emma's" — for titles like "Emma's apps". */
fun possessive(name: String): String = "$name's"

/** "Emma's phone", or "Emma's phones" when the rules reach several. */
fun phoneOf(child: ChildLabel?): String =
    if (child == null) str(R.string.p_your_childs_phone)
    else str(if (child.phones > 1) R.string.pa_x_s_phones else R.string.p_x_s_phone, child.name)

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
    val who = childName?.ifBlank { null } ?: str(R.string.pa_your_child)
    if (rule.blocked) return str(R.string.p_x_closed_for_x, app, who)
    val parts = buildList {
        if (rule.watchEverySeconds > 0) add(str(R.string.pa_with_screenshots))
        rule.dailyLimitMinutes?.let { add(str(R.string.p_limited_to_x_a_day, formatDuration(it))) }
        if (rule.schedule.isNotEmpty()) add(if (rule.scheduleBlocks) str(R.string.p_off_at_set_times) else str(
            R.string.p_allowed_only_at_set_times,
        ))
        if (rule.noFloating) add(str(R.string.p_floating_player_off))
        if (rule.checkPictures) add(str(R.string.pa_pictures_checked))
        if (rule.closeWhenHidden) add(str(R.string.p_no_private_browsing))
    }
    return if (parts.isEmpty()) str(R.string.p_x_allowed_for_x, app, who) else str(R.string.pa_x_x_for_x, app, joinParts(parts), who)
}

private fun joinParts(parts: List<String>): String = when (parts.size) {
    1 -> parts[0]
    else -> str(R.string.pa_x_and_x, parts.dropLast(1).joinToString(", "), parts.last())
}
