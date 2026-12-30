package com.shahaabapps.watchdog.feature.usage

import com.shahaabapps.core.model.AppRule
import com.shahaabapps.core.model.PictureCheck
import com.shahaabapps.core.model.TimeWindow
import com.shahaabapps.core.ui.text.AppText
import com.shahaabapps.core.ui.text.amPm
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.util.HOURS_PER_HALF_DAY
import com.shahaabapps.watchdog.util.MINUTES_PER_HOUR
import java.text.DateFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date

// Plain text and choices for the Apps screen and an app's rule page (no Compose),
// so they can be unit tested.

internal val LIMIT_OPTIONS = listOf(null, 15, 30, 60, 120, 180)

/** How often a supervised app is captured: seconds between shots, and its label. */
internal val WATCH_OPTIONS = listOf(300 to str(R.string.p_every_5_min), 60 to str(
    R.string.p_t_1_a_minute,
), 30 to str(R.string.p_t_2_a_minute), 15 to str(R.string.p_t_4_a_minute))
internal const val DEFAULT_WATCH_SECONDS = 60

/** Every day of the week, as stored on a [TimeWindow]. */
private val EVERY_DAY = setOf(1, 2, 3, 4, 5, 6, 7)

internal enum class Access { ALLOWED, WATCHED, BLOCKED }

/**
 * How often a supervised app is captured, in words: "about once a minute" for
 * the default. WatchCapturer takes one shot in each interval, only while the app
 * is on screen, so "about" is the honest word.
 */
internal fun watchRate(watchEverySeconds: Int): String = when {
    watchEverySeconds <= 0 || watchEverySeconds == SECONDS_PER_MINUTE -> str(R.string.p_about_once_a_minute)
    watchEverySeconds > SECONDS_PER_MINUTE -> str(R.string.p_about_every_x_minutes, watchEverySeconds / SECONDS_PER_MINUTE)
    SECONDS_PER_MINUTE / watchEverySeconds == 2 -> str(R.string.p_about_twice_a_minute)
    else -> str(R.string.p_about_x_times_a_minute, SECONDS_PER_MINUTE / watchEverySeconds)
}

/**
 * What "Supervised" means, said one way everywhere (the app's rule page, the guides
 * and Protection): "Allowed, and you get a screenshot about once a minute while
 * it's open. …" for the default rate.
 */
internal fun supervisedDescription(watchEverySeconds: Int = DEFAULT_WATCH_SECONDS): String =
    str(R.string.p_open_and_you_get_a_screenshot_x, watchRate(watchEverySeconds))

private const val SECONDS_PER_MINUTE = 60

/** The access an app's page opens on: a new app is supervised (or blocked) until a rule is saved. */
internal fun initialAccess(rule: AppRule?, newApp: Boolean, newAppBlocked: Boolean): Access = when {
    rule?.blocked == true || newAppBlocked -> Access.BLOCKED
    (rule?.watchEverySeconds ?: 0) > 0 || newApp -> Access.WATCHED
    else -> Access.ALLOWED
}

internal fun initialWatchEvery(rule: AppRule?): Int =
    rule?.watchEverySeconds?.takeIf { it > 0 } ?: DEFAULT_WATCH_SECONDS

/** One app's rule as its page shows and changes it; [toRule] is what a change saves. */
internal data class RuleDraft(
    val access: Access,
    val watchEvery: Int,
    val limit: Int?,
    val windows: List<Pair<Int, Int>>,
    val scheduleBlocks: Boolean,
    val noFloating: Boolean = false,
    val checkPictures: Boolean = false,
    val pictureLevel: Int = PictureCheck.EXPLICIT,
    val pictureHold: Int = PictureCheck.DEFAULT_HOLD,
    val closeWhenHidden: Boolean = false,
    /** The days of each of [windows], in the same order (1 = Monday). A window with none here is on every day. */
    val windowDays: List<Set<Int>> = emptyList(),
    /** While closed: the app had screenshots when it was closed, so opening it brings them back. */
    val reopenWatched: Boolean = false,
) {
    /**
     * This rule with the app opened or closed by its one switch. Closing remembers that the app had
     * screenshots; opening brings them back, so an app is never opened with less than it was closed with.
     */
    fun opened(open: Boolean): RuleDraft = when {
        open == (access != Access.BLOCKED) -> this
        open -> copy(access = if (reopenWatched) Access.WATCHED else Access.ALLOWED, reopenWatched = false)
        else -> copy(access = Access.BLOCKED, reopenWatched = access == Access.WATCHED)
    }

    /** The set hours with their days, as the "Hours" control shows and changes them. */
    val spans: List<HourSpan>
        get() = windows.mapIndexed { index, window -> HourSpan(window.first, window.second, daysOf(index)) }

    /** Whether every set time is on all seven days. */
    val everyDay: Boolean get() = windows.indices.all { daysOf(it).size == EVERY_DAY.size }

    private fun daysOf(index: Int): Set<Int> = windowDays.getOrNull(index)?.takeIf { it.isNotEmpty() } ?: EVERY_DAY

    /** This rule with [hours] as its set hours. They are open hours: what the control shows is what is stored. */
    fun withHours(hours: List<HourSpan>): RuleDraft =
        copy(windows = hours.map { it.from to it.to }, windowDays = hours.map { it.days }, scheduleBlocks = false)

    /** The picture settings as they'd be saved: the level and time only count with "Check pictures". */
    private val pictures get() = if (checkPictures) Triple(true, pictureLevel, pictureHold) else null

    /** The floating player, picture check and hidden screen settings together. */
    private val screen get() = Triple(noFloating, pictures, closeWhenHidden)

    /** True when saving this would change the rule (a rate only counts while Supervised; a mode only with times). */
    fun differsFrom(start: RuleDraft): Boolean =
        access != start.access ||
            (access == Access.WATCHED && watchEvery != start.watchEvery) ||
            limit != start.limit ||
            spans != start.spans ||
            (windows.isNotEmpty() && scheduleBlocks != start.scheduleBlocks) ||
            (access != Access.BLOCKED && screen != start.screen)

    /**
     * The rule to save. The limit and times are kept while Blocked, so allowing the
     * app again brings them back (Shield ignores them while it's blocked). The
     * picture settings only count with "Check pictures".
     */
    fun toRule(packageName: String, appLabel: String) = AppRule(
        packageName = packageName,
        appLabel = appLabel,
        dailyLimitMinutes = limit,
        blocked = access == Access.BLOCKED,
        schedule = scheduleOf(windows, windowDays),
        // Kept while closed for an app that had screenshots (Shield takes none of a closed app): see [opened].
        watchEverySeconds = if (access == Access.WATCHED || (access == Access.BLOCKED && reopenWatched)) watchEvery else 0,
        scheduleBlocks = scheduleBlocks,
        noFloating = noFloating,
        checkPictures = checkPictures,
        pictureLevel = if (checkPictures) PictureCheck.level(pictureLevel) else PictureCheck.EXPLICIT,
        pictureHoldMinutes = if (checkPictures) PictureCheck.hold(pictureHold) else PictureCheck.DEFAULT_HOLD,
        closeWhenHidden = closeWhenHidden,
    )

    companion object {
        /** The page as it opens on [rule]. */
        fun of(rule: AppRule?, newApp: Boolean, newAppBlocked: Boolean) = RuleDraft(
            access = initialAccess(rule, newApp, newAppBlocked),
            watchEvery = initialWatchEvery(rule),
            limit = rule?.dailyLimitMinutes,
            windows = rule?.schedule?.map { it.startMinuteOfDay to it.endMinuteOfDay }.orEmpty(),
            // Hours that are on every day carry no days, as a rule first made on the page does.
            windowDays = rule?.schedule?.map { it.daysOfWeek }?.takeIf { days -> days.any { it.size != EVERY_DAY.size } }.orEmpty(),
            scheduleBlocks = rule?.scheduleBlocks == true,
            noFloating = rule?.noFloating == true,
            checkPictures = rule?.checkPictures == true,
            pictureLevel = rule?.pictureLevel ?: PictureCheck.EXPLICIT,
            pictureHold = rule?.pictureHoldMinutes ?: PictureCheck.DEFAULT_HOLD,
            closeWhenHidden = rule?.closeWhenHidden == true,
            reopenWatched = rule?.blocked == true && rule.watchEverySeconds > 0,
        )
    }
}

/** A limit that isn't one of the preset chips. */
internal fun isCustomLimit(limit: Int?): Boolean = limit != null && limit !in LIMIT_OPTIONS

/** The schedule to save: every non-empty window, on its [days] (every day for a window that has none). */
internal fun scheduleOf(windows: List<Pair<Int, Int>>, days: List<Set<Int>> = emptyList()): List<TimeWindow> =
    windows.mapIndexedNotNull { index, window ->
        if (window.first == window.second) null
        else TimeWindow(window.first, window.second, days.getOrNull(index)?.takeIf { it.isNotEmpty() } ?: EVERY_DAY)
    }

/** "8:00 AM – 11:00 AM, 3:00 PM – 5:00 PM". */
internal fun hoursText(windows: List<Pair<Int, Int>>): String =
    windows.map { "${formatMinutes(it.first)} – ${formatMinutes(it.second)}" }.commaJoined()

internal fun hoursAskBody(hours: String, blocks: Boolean, phone: String = ""): String =
    listOfNotNull(
        if (hours.isNotBlank()) (if (blocks) str(R.string.p_closed_x, hours) else str(R.string.p_open_only_x, hours)) else null,
        if (phone.isNotBlank()) str(R.string.p_added_on_the_phone_x, phone) else null,
    ).joinToString(" ") + str(R.string.p_removing_them_lets_the_app_work_at)

/**
 * The set hours the child added to the app in Shield, or "" for none:
 * "closed 4:00 PM – 6:00 PM; open only 8:00 AM – 11:00 AM".
 */
internal fun phoneHoursText(rule: AppRule?): String {
    fun text(windows: List<TimeWindow>) = hoursText(windows.map { it.startMinuteOfDay to it.endMinuteOfDay })
    return listOfNotNull(
        rule?.lockedHours?.takeIf { it.isNotEmpty() }?.let { str(R.string.pa_closed_x, text(it)) },
        rule?.lockedAllowedHours?.takeIf { it.isNotEmpty() }?.let { str(R.string.p_open_only_x_2, text(it)) },
    ).joinToString("; ")
}

/** "8:05 AM" from minutes after midnight. */
internal fun formatMinutes(min: Int): String {
    val h = min / MINUTES_PER_HOUR
    val m = min % MINUTES_PER_HOUR
    val ampm = amPm(h)
    val h12 = when {
        h == 0 -> HOURS_PER_HALF_DAY
        h > HOURS_PER_HALF_DAY -> h - HOURS_PER_HALF_DAY
        else -> h
    }
    return "%d:%02d %s".format(h12, m, ampm)
}

internal fun limitLabel(minutes: Int?): String = if (minutes == null) str(R.string.p_no_limit) else formatDuration(minutes)

/** The row's usage figure: "4m of 15m" against a daily limit, else "4m"; "Not used" when idle. */
internal fun usageLabel(minutes: Int, limit: Int?): String = when {
    limit != null -> "${formatDuration(minutes.coerceAtLeast(0))} of ${formatDuration(limit)}"
    minutes <= 0 -> str(R.string.p_not_used)
    else -> formatDuration(minutes)
}

internal fun usedTodayLabel(minutesToday: Int): String =
    if (minutesToday <= 0) str(R.string.p_not_used_today) else str(R.string.p_used_x_today, formatDuration(minutesToday))

/** "12 apps" above the list (blank while the apps load). */
internal fun appCountLabel(loading: Boolean, count: Int, rulesLoading: Boolean = false): String = when {
    loading -> ""
    // The rules are still on their way: an app without a chip isn't one without a rule yet.
    rulesLoading -> str(R.string.pa_x_loading_rules, appsCount(count))
    else -> appsCount(count)
}

private fun appsCount(count: Int): String = if (count == 1) str(R.string.pa_t_1_app) else str(R.string.pa_x_apps, count)

/** "2 apps · 14 screenshots today". */
internal fun watchedSubtitle(apps: Int, shotsToday: Int): String =
    "${appsCount(apps)} · " +
        if (shotsToday == 1) str(R.string.p_t_1_screenshot_today) else str(R.string.p_x_screenshots_today, shotsToday)

/** Why a filtered or searched list is empty, and what to do (null with no filter or search). */
internal fun emptyAppsMessage(filter: AppFilter, query: String): Pair<String, String>? = when {
    query.isNotBlank() -> str(R.string.p_no_apps_called_x, query.trim()) to
        str(R.string.p_check_the_spelling_or_clear_the)
    filter == AppFilter.ALL -> null
    filter == AppFilter.SUPERVISED -> str(R.string.p_no_apps_with_screenshots_yet) to
        str(R.string.p_tap_any_app_and_turn_on_with)
    filter == AppFilter.BLOCKED -> str(R.string.p_no_closed_apps) to
        str(R.string.p_tap_any_app_and_turn_open_off_to)
    else -> str(R.string.p_no_apps_have_limits_yet) to
        str(R.string.p_tap_any_app_to_set_a_daily_limit)
}

private fun shortClock(millis: Long): String = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(millis))

private val dateFormatter: DateTimeFormatter get() = DateTimeFormatter.ofPattern("MMM d, yyyy", AppText.locale())
internal fun dateLabel(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate().format(dateFormatter)

/**
 * The line under an app's name in the list: what its rule is doing now, then
 * today's use. "New, blocked until you look", "Blocked", "42m today, 18m left,
 * set hours". [usage] off until today's use has arrived.
 */
internal fun appRowLine(
    row: AppRow,
    allowedUntilMillis: Long,
    showInstalled: Boolean = false,
    clock: (Long) -> String = ::shortClock,
): String {
    val allowed = allowedUntilMillis > 0L && (row.blocked || row.restricted)
    val limit = row.rule?.dailyLimitMinutes.takeIf { !row.blocked }
    val state = when {
        row.reviewing -> if (row.blocked) str(R.string.p_new_closed_until_you_look) else str(R.string.p_new_with_screenshots_until_you)
        allowed -> str(R.string.p_allowed_until_x, clock(allowedUntilMillis))
        row.blocked -> str(R.string.p_closed)
        else -> null
    }
    val installed = str(R.string.pa_installed_x, dateLabel(row.app.installedAtMillis))
        .takeIf { showInstalled && row.app.installedAtMillis > 0 }
    return (listOfNotNull(state) + usedToday(row, limit.takeIf { !allowed }) + listOfNotNull(installed)).commaJoined()
}

/** "42m today", "18m left", "set hours": today's use of an app that is not blocked, against its [limit]. */
private fun usedToday(row: AppRow, limit: Int?): List<String> {
    if (row.blocked) return emptyList()
    val used = when {
        !row.usageKnown -> null
        row.minutes <= 0 -> str(R.string.p_not_used_today)
        else -> str(R.string.pa_x_today, formatDuration(row.minutes))
    }
    val left = when {
        limit == null || !row.usageKnown -> null
        row.minutes >= limit -> str(R.string.p_time_is_up_2)
        else -> str(R.string.pa_x_left, formatDuration(limit - row.minutes))
    }
    val hours = str(R.string.pa_set_hours).takeIf { row.rule?.schedule?.isNotEmpty() == true || row.rule?.hasPhoneHours == true }
    return listOfNotNull(used, left, hours)
}

/**
 * The slices of the day's usage bar: minutes of the apps used, most first. At
 * most [MAX_SLICES]; the last then holds every app after the others.
 */
internal fun usageSlices(minutes: List<Int>): List<Int> {
    val used = minutes.filter { it > 0 }.sortedDescending()
    return if (used.size <= MAX_SLICES) used else used.take(MAX_SLICES - 1) + used.drop(MAX_SLICES - 1).sum()
}

internal const val MAX_SLICES = 7
