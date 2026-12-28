package com.shahaabapps.watchdog.feature.usage

import com.shahaabapps.core.model.ChildLocks
import com.shahaabapps.watchdog.util.HOURS_PER_HALF_DAY
import com.shahaabapps.watchdog.util.MINUTES_PER_HOUR

// What an app's rule says in plain words: the sentence at the top of its page and
// the one or two words on each tile (no Compose, so they can be unit tested).

private const val NOON = HOURS_PER_HALF_DAY * MINUTES_PER_HOUR

/** "9 pm", "7:30 am", "noon", "midnight" from minutes after midnight. */
internal fun spokenTime(minuteOfDay: Int): String {
    val minutes = ((minuteOfDay % (2 * NOON)) + 2 * NOON) % (2 * NOON)
    if (minutes == 0) return "midnight"
    if (minutes == NOON) return "noon"
    val h = minutes / MINUTES_PER_HOUR
    val m = minutes % MINUTES_PER_HOUR
    val h12 = if (h % HOURS_PER_HALF_DAY == 0) HOURS_PER_HALF_DAY else h % HOURS_PER_HALF_DAY
    val half = if (h < HOURS_PER_HALF_DAY) "am" else "pm"
    return if (m == 0) "$h12 $half" else "%d:%02d %s".format(h12, m, half)
}

/** "15 minutes", "1 hour", "1 hour 30 minutes". */
internal fun spokenDuration(minutes: Int): String {
    val h = minutes / MINUTES_PER_HOUR
    val m = minutes % MINUTES_PER_HOUR
    val hours = if (h == 1) "1 hour" else "$h hours"
    val mins = if (m == 1) "1 minute" else "$m minutes"
    return when {
        h > 0 && m > 0 -> "$hours $mins"
        h > 0 -> hours
        else -> mins
    }
}

/** The windows that count: an empty one (from and until the same) is never saved. */
private fun List<Pair<Int, Int>>.real(): List<Pair<Int, Int>> = filter { it.first != it.second }

private fun spokenWindow(window: Pair<Int, Int>): String = "${spokenTime(window.first)} to ${spokenTime(window.second)}"

/** "9 pm to 7 am", "8 am to 11 am and 3 pm to 5 pm", "a, b and c". */
private fun spokenWindows(windows: List<Pair<Int, Int>>, last: String): String {
    val parts = windows.map(::spokenWindow)
    return if (parts.size == 1) parts[0] else parts.dropLast(1).joinToString(", ") + " $last " + parts.last()
}

/** The set times in a sentence: "not from 9 pm to 7 am", "only from 8 am to 11 am"; null with none. */
internal fun spokenTimes(windows: List<Pair<Int, Int>>, blocks: Boolean): String? {
    val real = windows.real()
    return when {
        real.isEmpty() -> null
        blocks -> "not from ${spokenWindows(real, "or")}"
        else -> "only from ${spokenWindows(real, "and")}"
    }
}

/**
 * The rule read back in one sentence, at the top of the app's page:
 * "YouTube: 1 hour a day, not from 9 pm to 7 am.", "Calculator is allowed all day,
 * with no limit.", "TikTok is blocked. It can't be opened at all."
 * [reviewing]: a new app with no rule yet, held as [draft] says until the parent chooses.
 */
internal fun ruleSentence(appLabel: String, draft: RuleDraft, reviewing: Boolean = false, phoneHours: String = ""): String {
    val sentence = parentSentence(appLabel, draft, reviewing)
    // Hours the child added in Shield apply as well, unless the app is blocked outright.
    return if (phoneHours.isBlank() || draft.access == Access.BLOCKED) sentence else "$sentence On the phone: $phoneHours."
}

private fun parentSentence(appLabel: String, draft: RuleDraft, reviewing: Boolean): String {
    val app = appLabel.ifBlank { "This app" }
    if (reviewing) {
        val held = if (draft.access == Access.BLOCKED) "closed" else "open with screenshots"
        return "$app is new. It's $held until you choose."
    }
    if (draft.access == Access.BLOCKED) return "$app is closed. It can't be opened at all."
    val times = spokenTimes(draft.windows, draft.scheduleBlocks)
    val parts = buildList {
        draft.limit?.let { add("${spokenDuration(it)} a day") }
        times?.let { add(it) }
        if (isEmpty()) add("open all day")
        if (draft.access == Access.WATCHED) add("with screenshots")
        if (draft.noFloating) add("no floating player")
        if (draft.closeWhenHidden) add("no private browsing")
        if (draft.checkPictures) add("pictures checked")
    }
    return if (parts.size == 1 && draft.limit == null && times == null) {
        "$app is open all day, with no limit."
    } else {
        "$app: ${parts.joinToString(", ")}."
    }
}

/** The Daily limit tile: "No limit", "15 min", "1 hour", "1h 30m". */
internal fun limitTileValue(limit: Int?): String = when {
    limit == null -> "No limit"
    limit < MINUTES_PER_HOUR -> "$limit min"
    limit % MINUTES_PER_HOUR == 0 -> spokenDuration(limit)
    else -> formatDuration(limit)
}

/** The Times tile: "Any time", "Not after 9 pm", "Not 3 pm – 5 pm", "Only 8 am – 11 am", "2 blocked times". */
internal fun timesTileValue(windows: List<Pair<Int, Int>>, blocks: Boolean): String {
    val real = windows.real()
    val one = real.singleOrNull()
    return when {
        real.isEmpty() -> "Any time"
        one == null -> "${real.size} ${if (blocks) "closed" else "open"} times"
        // Off overnight, back on in the morning: said the way parents say it.
        blocks && one.first > one.second && one.second <= NOON -> "Not after ${spokenTime(one.first)}"
        blocks -> "Not ${spokenTime(one.first)} – ${spokenTime(one.second)}"
        else -> "Only ${spokenTime(one.first)} – ${spokenTime(one.second)}"
    }
}

/** The Check pictures tile: "Off", or "On · 5 min" (how long the app then stays closed). */
internal fun picturesTileValue(on: Boolean, holdMinutes: Int): String =
    if (on) "On · ${ChildLocks.minutesLabel(holdMinutes)}" else "Off"

/** The Screenshots row under Access while Supervised: "About once a minute". */
internal fun screenshotsValue(watchEverySeconds: Int): String = watchRate(watchEverySeconds).replaceFirstChar { it.uppercase() }

/** The button that ends a new app's review as it stands. */
internal fun keepReviewLabel(access: Access): String = when (access) {
    Access.BLOCKED -> "Keep it closed"
    Access.WATCHED -> "Keep screenshots on"
    Access.ALLOWED -> "Allow it"
}
