package com.shahaabapps.core.model

/**
 * An app-usage rule for a single package on the child device.
 *
 * @param packageName the target app's package.
 * @param appLabel human-readable app name.
 * @param dailyLimitMinutes total allowed minutes per day, or null for no total limit.
 * @param schedule time windows: the app's allowed hours (outside them it is
 *   blocked), or its blocked hours when [scheduleBlocks].
 * @param scheduleBlocks the [schedule] windows are blocked hours, not allowed hours.
 * @param blocked hard block regardless of schedule/limit.
 * @param updatedAtMillis when the parent last changed this rule; a parent-approved
 *   temporary unlock is only honoured while it is newer than this, so re-blocking
 *   an app immediately overrides any lingering approval.
 * @param watchEverySeconds "Supervised": while the app is in use, Shield takes one
 *   screenshot at a random moment in every interval of this many seconds and sends
 *   it (sealed) to the parents. 0 = not watched. Ignored while [blocked].
 * @param lockedHours blocked hours added on the child's phone (Shield only).
 */
data class AppRule(
    val packageName: String = "",
    val appLabel: String = "",
    val dailyLimitMinutes: Int? = null,
    val schedule: List<TimeWindow> = emptyList(),
    val blocked: Boolean = false,
    val updatedAtMillis: Long = 0L,
    val watchEverySeconds: Int = 0,
    val scheduleBlocks: Boolean = false,
    /**
     * Hours the app is blocked that were added on the child's phone
     * ([ChildLock]); applied on Shield on top of [schedule]. Never saved.
     */
    val lockedHours: List<TimeWindow> = emptyList(),
    /** Each is hours the app may only open in, added on the child's phone. Never saved. */
    val lockedAllowedHours: List<TimeWindow> = emptyList(),
    /**
     * The app may not run in a floating player (picture-in-picture): Shield closes
     * that window, and the app keeps working full screen. Ignored while [blocked].
     */
    val noFloating: Boolean = false,
    /**
     * While the app is on screen, Shield checks what it shows with an on-device
     * model and closes the app when it sees an explicit picture. Nothing leaves
     * the phone but the alert. Ignored while [blocked].
     */
    val checkPictures: Boolean = false,
    /** With [checkPictures]: how readily a picture counts ([PictureCheck.LEVELS]). */
    val pictureLevel: Int = PictureCheck.EXPLICIT,
    /** With [checkPictures]: minutes the app stays closed after a picture closed it. */
    val pictureHoldMinutes: Int = PictureCheck.DEFAULT_HOLD,
    /**
     * Shield closes the app while it hides its screen from screenshots (a secure
     * window), as a browser does for a private (incognito) tab. Meant for browsers:
     * video and banking apps hide their screens too. Ignored while [blocked].
     */
    val closeWhenHidden: Boolean = false,
) {
    val watched: Boolean get() = !blocked && watchEverySeconds > 0
}

/** The choices for "Check pictures" ([AppRule.checkPictures]), the same in Shield and Watch Dog. */
object PictureCheck {
    const val EXPLICIT = 0
    const val SUGGESTIVE = 1
    const val STRICTEST = 2
    const val DEFAULT_HOLD = 1
    private const val MAX_HOLD = DayTime.MINUTES_PER_DAY

    /** Each level: its name, and what it closes the app on. */
    val LEVELS = listOf(
        EXPLICIT to ("Explicit only" to "Nudity and sex."),
        SUGGESTIVE to ("Suggestive too" to "Also people in revealing clothes. Some ordinary pictures will close the app."),
        STRICTEST to ("Strictest" to "Anything that looks doubtful. Ordinary pictures of people will often close the app."),
    )

    /** Minutes the app can stay closed after a picture. */
    val HOLD_OPTIONS = listOf(1, 5, 15, 30, 60)

    fun level(value: Int): Int = value.coerceIn(EXPLICIT, STRICTEST)

    fun hold(minutes: Int): Int = minutes.coerceIn(DEFAULT_HOLD, MAX_HOLD)

    fun levelName(level: Int): String = LEVELS[level(level)].second.first
}

/**
 * A window within a day, in minutes from midnight (local time). An end before the
 * start runs overnight (22:00 – 07:00 is 22:00 to midnight, then midnight to 07:00).
 *
 * @param startMinuteOfDay inclusive start, 0..1439.
 * @param endMinuteOfDay exclusive end, 1..1440.
 * @param daysOfWeek ISO-8601 day numbers (1 = Monday .. 7 = Sunday) the window applies to.
 */
data class TimeWindow(
    val startMinuteOfDay: Int = 0,
    val endMinuteOfDay: Int = DayTime.MINUTES_PER_DAY,
    val daysOfWeek: Set<Int> = IsoDays.ALL,
) {
    /**
     * Whether [minuteOfDay] on ISO day [isoDayOfWeek] falls inside. An overnight
     * window's after-midnight part belongs to the day it started on.
     */
    fun contains(isoDayOfWeek: Int, minuteOfDay: Int): Boolean {
        if (startMinuteOfDay == endMinuteOfDay) return false
        if (startMinuteOfDay < endMinuteOfDay) {
            return isoDayOfWeek in daysOfWeek && minuteOfDay >= startMinuteOfDay && minuteOfDay < endMinuteOfDay
        }
        val previousDay = if (isoDayOfWeek == IsoDays.MONDAY) IsoDays.SUNDAY else isoDayOfWeek - 1
        return (isoDayOfWeek in daysOfWeek && minuteOfDay >= startMinuteOfDay) ||
            (previousDay in daysOfWeek && minuteOfDay < endMinuteOfDay)
    }
}
