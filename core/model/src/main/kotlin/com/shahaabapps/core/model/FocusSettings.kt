package com.shahaabapps.core.model

// Default focus windows, in minutes from midnight.
private const val BEDTIME_START = 21 * DayTime.MINUTES_PER_HOUR
private const val BEDTIME_END = 7 * DayTime.MINUTES_PER_HOUR
private const val SCHOOL_START = 8 * DayTime.MINUTES_PER_HOUR
private const val SCHOOL_END = 15 * DayTime.MINUTES_PER_HOUR
/**
 * One recurring "focus" window during which apps are blocked on the child device
 * (e.g. Bedtime or School). [startMinute]/[endMinute] are minutes-of-day; a window
 * may cross midnight (start > end). [days] are ISO day-of-week values (1=Mon..7=Sun).
 */
data class FocusWindow(
    val enabled: Boolean = false,
    val startMinute: Int = 0,
    val endMinute: Int = 0,
    val days: Set<Int> = IsoDays.ALL,
    /** Package names that stay usable while this window is active (an allowlist). */
    val allowedPackages: Set<String> = emptySet(),
) {
    fun activeAt(minuteOfDay: Int, isoDayOfWeek: Int): Boolean {
        if (!enabled) return false
        if (isoDayOfWeek !in days) return false
        return if (startMinute <= endMinute) {
            minuteOfDay in startMinute until endMinute
        } else {
            // Crosses midnight.
            minuteOfDay >= startMinute || minuteOfDay < endMinute
        }
    }
}

/**
 * Per-child focus schedules. [quietTimes] are all-app quiet times added on the
 * child's phone ([ChildLock]); Shield applies them, they're never saved here.
 */
data class FocusSettings(
    val bedtime: FocusWindow = FocusWindow(startMinute = BEDTIME_START, endMinute = BEDTIME_END),
    val school: FocusWindow = FocusWindow(startMinute = SCHOOL_START, endMinute = SCHOOL_END, days = IsoDays.WEEKDAYS),
    val quietTimes: List<FocusWindow> = emptyList(),
    /** School times added on the child's phone (shown as School). Never saved. */
    val schoolTimes: List<FocusWindow> = emptyList(),
) {
    fun anyActiveAt(minuteOfDay: Int, isoDayOfWeek: Int): Boolean =
        bedtime.activeAt(minuteOfDay, isoDayOfWeek) || school.activeAt(minuteOfDay, isoDayOfWeek) ||
            quietTimes.any { it.activeAt(minuteOfDay, isoDayOfWeek) } ||
            schoolTimes.any { it.activeAt(minuteOfDay, isoDayOfWeek) }
}
