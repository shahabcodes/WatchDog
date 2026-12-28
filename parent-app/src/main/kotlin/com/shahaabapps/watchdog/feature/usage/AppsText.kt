package com.shahaabapps.watchdog.feature.usage

import com.shahaabapps.core.model.AppRule
import com.shahaabapps.core.model.PictureCheck
import com.shahaabapps.core.model.TimeWindow
import com.shahaabapps.watchdog.util.HOURS_PER_HALF_DAY
import com.shahaabapps.watchdog.util.MINUTES_PER_HOUR
import java.text.DateFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

// Plain text and choices for the Apps screen and an app's rule page (no Compose),
// so they can be unit tested.

internal val LIMIT_OPTIONS = listOf(null, 15, 30, 60, 120, 180)

/** How often a supervised app is captured: seconds between shots, and its label. */
internal val WATCH_OPTIONS = listOf(300 to "Every 5 min", 60 to "1 a minute", 30 to "2 a minute", 15 to "4 a minute")
internal const val DEFAULT_WATCH_SECONDS = 60

/** The times a new "Add times" row starts with: 8:00 AM – 11:00 AM. */
internal val NEW_WINDOW = 8 * 60 to 11 * 60

/** Every day of the week, as stored on a [TimeWindow]. */
private val EVERY_DAY = setOf(1, 2, 3, 4, 5, 6, 7)

internal enum class Access { ALLOWED, WATCHED, BLOCKED }

/**
 * How often a supervised app is captured, in words: "about once a minute" for
 * the default. WatchCapturer takes one shot in each interval, only while the app
 * is on screen, so "about" is the honest word.
 */
internal fun watchRate(watchEverySeconds: Int): String = when {
    watchEverySeconds <= 0 || watchEverySeconds == SECONDS_PER_MINUTE -> "about once a minute"
    watchEverySeconds > SECONDS_PER_MINUTE -> "about every ${watchEverySeconds / SECONDS_PER_MINUTE} minutes"
    SECONDS_PER_MINUTE / watchEverySeconds == 2 -> "about twice a minute"
    else -> "about ${SECONDS_PER_MINUTE / watchEverySeconds} times a minute"
}

/**
 * What "Supervised" means, said one way everywhere (the app's rule page, the guides
 * and Protection): "Allowed, and you get a screenshot about once a minute while
 * it's open. …" for the default rate.
 */
internal fun supervisedDescription(watchEverySeconds: Int = DEFAULT_WATCH_SECONDS): String =
    "Open, and you get a screenshot ${watchRate(watchEverySeconds)} while it's open. " +
        "Your child sees a notice when it opens."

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
) {
    /** The picture settings as they'd be saved: the level and time only count with "Check pictures". */
    private val pictures get() = if (checkPictures) Triple(true, pictureLevel, pictureHold) else null

    /** The floating player, picture check and hidden screen settings together. */
    private val screen get() = Triple(noFloating, pictures, closeWhenHidden)

    /** True when saving this would change the rule (a rate only counts while Supervised; a mode only with times). */
    fun differsFrom(start: RuleDraft): Boolean =
        access != start.access ||
            (access == Access.WATCHED && watchEvery != start.watchEvery) ||
            limit != start.limit ||
            windows != start.windows ||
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
        schedule = scheduleOf(windows),
        watchEverySeconds = if (access == Access.WATCHED) watchEvery else 0,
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
            scheduleBlocks = rule?.scheduleBlocks == true,
            noFloating = rule?.noFloating == true,
            checkPictures = rule?.checkPictures == true,
            pictureLevel = rule?.pictureLevel ?: PictureCheck.EXPLICIT,
            pictureHold = rule?.pictureHoldMinutes ?: PictureCheck.DEFAULT_HOLD,
            closeWhenHidden = rule?.closeWhenHidden == true,
        )
    }
}

/** A limit that isn't one of the preset chips. */
internal fun isCustomLimit(limit: Int?): Boolean = limit != null && limit !in LIMIT_OPTIONS

/** The schedule to save: every non-empty window, on every day. */
internal fun scheduleOf(windows: List<Pair<Int, Int>>): List<TimeWindow> =
    windows.filter { it.first != it.second }
        .map { TimeWindow(it.first, it.second, EVERY_DAY) }

/** [windows] with the start (or end) of the one at [index] moved to [minutes]. */
internal fun withWindowEdge(windows: List<Pair<Int, Int>>, index: Int, isStart: Boolean, minutes: Int): List<Pair<Int, Int>> =
    windows.mapIndexed { idx, w ->
        if (idx != index) w
        else if (isStart) minutes to w.second
        else w.first to minutes
    }

/** "8:00 AM – 11:00 AM, 3:00 PM – 5:00 PM". */
internal fun hoursText(windows: List<Pair<Int, Int>>): String =
    windows.joinToString(", ") { "${formatMinutes(it.first)} – ${formatMinutes(it.second)}" }

internal fun hoursAskBody(hours: String, blocks: Boolean, phone: String = ""): String =
    listOfNotNull(
        if (hours.isNotBlank()) (if (blocks) "Closed $hours." else "Open only $hours.") else null,
        if (phone.isNotBlank()) "Added on the phone: $phone." else null,
    ).joinToString(" ") + " Removing them lets the app work at any time; its daily limit stays."

/**
 * The set hours the child added to the app in Shield, or "" for none:
 * "closed 4:00 PM – 6:00 PM; open only 8:00 AM – 11:00 AM".
 */
internal fun phoneHoursText(rule: AppRule?): String {
    fun text(windows: List<TimeWindow>) = hoursText(windows.map { it.startMinuteOfDay to it.endMinuteOfDay })
    return listOfNotNull(
        rule?.lockedHours?.takeIf { it.isNotEmpty() }?.let { "closed ${text(it)}" },
        rule?.lockedAllowedHours?.takeIf { it.isNotEmpty() }?.let { "open only ${text(it)}" },
    ).joinToString("; ")
}

/** "8:05 AM" from minutes after midnight. */
internal fun formatMinutes(min: Int): String {
    val h = min / MINUTES_PER_HOUR
    val m = min % MINUTES_PER_HOUR
    val ampm = if (h < HOURS_PER_HALF_DAY) "AM" else "PM"
    val h12 = when {
        h == 0 -> HOURS_PER_HALF_DAY
        h > HOURS_PER_HALF_DAY -> h - HOURS_PER_HALF_DAY
        else -> h
    }
    return "%d:%02d %s".format(h12, m, ampm)
}

internal fun limitLabel(minutes: Int?): String = if (minutes == null) "No limit" else formatDuration(minutes)

/** The row's usage figure: "4m of 15m" against a daily limit, else "4m"; "Not used" when idle. */
internal fun usageLabel(minutes: Int, limit: Int?): String = when {
    limit != null -> "${formatDuration(minutes.coerceAtLeast(0))} of ${formatDuration(limit)}"
    minutes <= 0 -> "Not used"
    else -> formatDuration(minutes)
}

internal fun usedTodayLabel(minutesToday: Int): String =
    if (minutesToday <= 0) "Not used today" else "Used ${formatDuration(minutesToday)} today"

/** "12 apps" above the list (blank while the apps load). */
internal fun appCountLabel(loading: Boolean, count: Int, rulesLoading: Boolean = false): String = when {
    loading -> ""
    // The rules are still on their way: an app without a chip isn't one without a rule yet.
    rulesLoading -> "${if (count == 1) "1 app" else "$count apps"} · Loading rules…"
    else -> if (count == 1) "1 app" else "$count apps"
}

/** "2 apps · 14 screenshots today". */
internal fun watchedSubtitle(apps: Int, shotsToday: Int): String =
    "${if (apps == 1) "1 app" else "$apps apps"} · " +
        if (shotsToday == 1) "1 screenshot today" else "$shotsToday screenshots today"

/** Why a filtered or searched list is empty, and what to do (null with no filter or search). */
internal fun emptyAppsMessage(filter: AppFilter, query: String): Pair<String, String>? = when {
    query.isNotBlank() -> "No apps called “${query.trim()}”" to
        "Check the spelling, or clear the search to see every app."
    filter == AppFilter.ALL -> null
    filter == AppFilter.SUPERVISED -> "No apps with screenshots yet" to
        "Tap any app and turn on With screenshots to get screenshots while it's in use."
    filter == AppFilter.BLOCKED -> "No closed apps" to
        "Tap any app and turn Open off to keep it closed."
    else -> "No apps have limits yet" to
        "Tap any app to set a daily limit or the times it can be used."
}

private fun shortClock(millis: Long): String = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(millis))

private val dateFormatter: DateTimeFormatter get() = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())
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
        row.reviewing -> if (row.blocked) "New, closed until you look" else "New, with screenshots until you look"
        allowed -> "Allowed until ${clock(allowedUntilMillis)}"
        row.blocked -> "Closed"
        else -> null
    }
    val installed = "installed ${dateLabel(row.app.installedAtMillis)}".takeIf { showInstalled && row.app.installedAtMillis > 0 }
    return (listOfNotNull(state) + usedToday(row, limit.takeIf { !allowed }) + listOfNotNull(installed)).joinToString(", ")
}

/** "42m today", "18m left", "set hours": today's use of an app that is not blocked, against its [limit]. */
private fun usedToday(row: AppRow, limit: Int?): List<String> {
    if (row.blocked) return emptyList()
    val used = when {
        !row.usageKnown -> null
        row.minutes <= 0 -> "Not used today"
        else -> "${formatDuration(row.minutes)} today"
    }
    val left = when {
        limit == null || !row.usageKnown -> null
        row.minutes >= limit -> "time is up"
        else -> "${formatDuration(limit - row.minutes)} left"
    }
    val hours = "set hours".takeIf { row.rule?.schedule?.isNotEmpty() == true || row.rule?.hasPhoneHours == true }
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
