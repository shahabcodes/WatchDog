package com.shahaabapps.watchdog.feature.usage

import androidx.annotation.StringRes
import com.shahaabapps.core.ui.text.LockWords
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.util.HOURS_PER_HALF_DAY
import com.shahaabapps.watchdog.util.MINUTES_PER_HOUR
import java.util.Locale

// What an app's rule says in plain words: the sentence at the top of its page and
// the one or two words on each tile (no Compose, so they can be unit tested).

private const val NOON = HOURS_PER_HALF_DAY * MINUTES_PER_HOUR

/** "9 pm", "7:30 am", "noon", "midnight" from minutes after midnight. */
internal fun spokenTime(minuteOfDay: Int): String {
    val minutes = ((minuteOfDay % (2 * NOON)) + 2 * NOON) % (2 * NOON)
    if (minutes == 0) return str(R.string.time_midnight)
    if (minutes == NOON) return str(R.string.time_noon)
    val h = minutes / MINUTES_PER_HOUR
    val m = minutes % MINUTES_PER_HOUR
    val h12 = if (h % HOURS_PER_HALF_DAY == 0) HOURS_PER_HALF_DAY else h % HOURS_PER_HALF_DAY
    val half = str(if (h < HOURS_PER_HALF_DAY) R.string.time_am_small else R.string.time_pm_small)
    return if (m == 0) "$h12 $half" else "%d:%02d %s".format(Locale.US, h12, m, half)
}

/** "15 minutes", "1 hour", "1 hour 30 minutes". */
internal fun spokenDuration(minutes: Int): String {
    val h = minutes / MINUTES_PER_HOUR
    val m = minutes % MINUTES_PER_HOUR
    val hours = if (h == 1) str(R.string.pa_t_1_hour) else str(R.string.pa_x_hours, h)
    val mins = if (m == 1) str(R.string.pa_t_1_minute) else str(R.string.pa_x_minutes, m)
    return when {
        h > 0 && m > 0 -> str(R.string.pa_hours_and_minutes, hours, mins)
        h > 0 -> hours
        else -> mins
    }
}

/** The windows that count: an empty one (from and until the same) is never saved. */
private fun List<Pair<Int, Int>>.real(): List<Pair<Int, Int>> = filter { it.first != it.second }

private fun spokenWindow(window: Pair<Int, Int>): String =
    str(R.string.pa_x_to_x, spokenTime(window.first), spokenTime(window.second))

/** "9 pm to 7 am", "8 am to 11 am and 3 pm to 5 pm", "a, b and c"; [last] is the "%1$s and %2$s" that joins the final one. */
private fun spokenWindows(windows: List<Pair<Int, Int>>, @StringRes last: Int): String {
    val parts = windows.map(::spokenWindow)
    return if (parts.size == 1) parts[0] else str(last, parts.dropLast(1).commaJoined(), parts.last())
}

/** The set times in a sentence: "not from 9 pm to 7 am", "only from 8 am to 11 am"; null with none. */
internal fun spokenTimes(windows: List<Pair<Int, Int>>, blocks: Boolean): String? {
    val real = windows.real()
    return when {
        real.isEmpty() -> null
        blocks -> str(R.string.pa_not_from_x, spokenWindows(real, R.string.pa_x_or_x))
        else -> str(R.string.pa_only_from_x, spokenWindows(real, R.string.pa_x_and_x))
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
    return if (phoneHours.isBlank() || draft.access == Access.BLOCKED) sentence else str(R.string.p_x_on_the_phone_x, sentence, phoneHours)
}

private fun parentSentence(appLabel: String, draft: RuleDraft, reviewing: Boolean): String {
    val app = appLabel.ifBlank { str(R.string.p_this_app) }
    if (reviewing) {
        val held = if (draft.access == Access.BLOCKED) str(R.string.pa_closed) else str(R.string.p_open_with_screenshots)
        return str(R.string.p_x_is_new_its_x_until_you_choose, app, held)
    }
    if (draft.access == Access.BLOCKED) return str(R.string.p_x_is_closed_it_cant_be_opened_at, app)
    // Times that are not the same every day are not read out as if they were.
    val times = if (draft.everyDay) spokenTimes(draft.windows, draft.scheduleBlocks) else str(R.string.ph_hours_that_change_by_day)
    val parts = sentenceParts(draft, times)
    return if (parts.size == 1 && draft.limit == null && times == null) {
        str(R.string.p_x_is_open_all_day_with_no_limit, app)
    } else {
        str(R.string.pa_x_colon_x, app, parts.commaJoined())
    }
}

/** What an open app's sentence lists after its name: the limit, the hours, then each extra that is on. */
private fun sentenceParts(draft: RuleDraft, times: String?): List<String> = buildList {
    draft.limit?.let { add(str(R.string.pa_x_a_day, spokenDuration(it))) }
    times?.let { add(it) }
    if (isEmpty()) add(str(R.string.p_open_all_day))
    if (draft.access == Access.WATCHED) add(str(R.string.pa_with_screenshots))
    if (draft.noFloating) add(str(R.string.py_no_floating_video_lc))
    if (draft.closeWhenHidden) add(str(R.string.py_no_private_tabs_lc))
    if (draft.checkPictures) add(str(R.string.pa_pictures_checked))
}

/** The Daily limit tile: "No limit", "15 min", "1 hour", "1h 30m". */
internal fun limitTileValue(limit: Int?): String = when {
    limit == null -> str(R.string.p_no_limit)
    limit < MINUTES_PER_HOUR -> str(R.string.pa_x_min, limit)
    limit % MINUTES_PER_HOUR == 0 -> spokenDuration(limit)
    else -> formatDuration(limit)
}

/** The Times tile: "Any time", "Not after 9 pm", "Not 3 pm – 5 pm", "Only 8 am – 11 am", "2 blocked times". */
internal fun timesTileValue(windows: List<Pair<Int, Int>>, blocks: Boolean): String {
    val real = windows.real()
    val one = real.singleOrNull()
    return when {
        real.isEmpty() -> str(R.string.p_any_time)
        one == null -> str(if (blocks) R.string.pa_x_closed_times else R.string.pa_x_open_times, real.size)
        // Off overnight, back on in the morning: said the way parents say it.
        blocks && one.first > one.second && one.second <= NOON -> str(R.string.p_not_after_x, spokenTime(one.first))
        blocks -> str(R.string.p_not_x_x, spokenTime(one.first), spokenTime(one.second))
        else -> str(R.string.p_only_x_x, spokenTime(one.first), spokenTime(one.second))
    }
}

/** The Check pictures tile: "Off", or "On · 5 min" (how long the app then stays closed). */
internal fun picturesTileValue(on: Boolean, holdMinutes: Int): String =
    if (on) str(R.string.p_on_x, LockWords.minutes(holdMinutes)) else str(R.string.p_off)

/** The Screenshots tile while it is on: "One every minute", "One twice a minute". */
internal fun screenshotsValue(watchEverySeconds: Int): String = when {
    watchEverySeconds <= 0 || watchEverySeconds == ONE_MINUTE -> str(R.string.qs_one_every_minute)
    watchEverySeconds > ONE_MINUTE -> str(R.string.qs_one_every_x_minutes, watchEverySeconds / ONE_MINUTE)
    ONE_MINUTE / watchEverySeconds == 2 -> str(R.string.qs_one_twice_a_minute)
    else -> str(R.string.qs_one_x_times_a_minute, ONE_MINUTE / watchEverySeconds)
}

/** The button that ends a new app's review as it stands. */
internal fun keepReviewLabel(access: Access): String = when (access) {
    Access.BLOCKED -> str(R.string.p_keep_it_closed)
    Access.WATCHED -> str(R.string.p_keep_screenshots_on)
    Access.ALLOWED -> str(R.string.p_allow_it)
}
