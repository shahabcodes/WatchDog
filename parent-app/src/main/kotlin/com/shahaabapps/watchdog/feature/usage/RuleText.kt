package com.shahaabapps.watchdog.feature.usage

import com.shahaabapps.core.model.ChildAccount
import com.shahaabapps.core.model.DeviceKind
import com.shahaabapps.core.ui.text.LockWords
import com.shahaabapps.core.ui.text.shortDuration
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.kids.kindOf
import com.shahaabapps.watchdog.feature.overview.phoneOf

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
    /** What their one device is; null when it has not said. */
    val kind: DeviceKind? = null,
)

fun ChildAccount.toChildLabel(): ChildLabel = ChildLabel(
    name = kid?.name?.trim()?.ifBlank { null } ?: profile.name.trim().ifBlank { str(R.string.p_your_child) },
    kidKey = kidKey,
    photoUrl = profile.photoUrl,
    phones = kid?.phones?.size?.coerceAtLeast(1) ?: 1,
    kind = kindOf(this),
)

/** "a, b, c" with the comma of the app's language (Arabic has its own). */
fun Iterable<String>.commaJoined(): String = reduceOrNull { all, next -> str(R.string.pz_x_comma_x, all, next) }.orEmpty()

/** "Emma's phone", or "Emma's phones" when the rules reach several. */
fun phoneOf(child: ChildLabel?): String =
    if (child == null) str(R.string.p_your_childs_phone)
    else if (child.phones > 1) str(R.string.pa_x_s_phones, child.name)
    else phoneOf(child.name, child.kind)

/** "1h 30m" / "45m" / "2h". */
fun formatDuration(minutes: Int): String = shortDuration(minutes)

/**
 * What a saved change to [app]'s rule did, in a few words: "YouTube is closed", "YouTube: 15 min a day",
 * "YouTube: hours saved", or for anything smaller "Saved on Emma's phone" ([phone]).
 */
internal fun ruleChangeNote(app: String, before: RuleDraft, after: RuleDraft, phone: String): String {
    val open = after.access != Access.BLOCKED
    val hoursChanged = after.spans != before.spans || (after.spans.isNotEmpty() && after.scheduleBlocks != before.scheduleBlocks)
    return when {
        open != (before.access != Access.BLOCKED) -> str(if (open) R.string.pu_x_is_open else R.string.qs_x_is_closed, app)
        after.limit != before.limit ->
            after.limit?.let { str(R.string.qs_x_x_a_day, app, LockWords.minutes(it)) } ?: str(R.string.qs_x_no_limit, app)
        hoursChanged -> str(if (after.spans.isEmpty()) R.string.qs_x_open_all_day else R.string.qs_x_hours_saved, app)
        else -> str(R.string.qs_saved_on_x, phone)
    }
}
