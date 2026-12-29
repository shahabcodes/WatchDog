package com.shahaabapps.core.ui.text

import com.shahaabapps.core.model.ChildLock
import com.shahaabapps.core.model.ChildLockKind
import com.shahaabapps.core.model.FocusName
import com.shahaabapps.core.model.IsoDays
import com.shahaabapps.core.model.PictureCheck
import com.shahaabapps.core.model.ProtectionLock
import com.shahaabapps.core.ui.R
import java.time.DayOfWeek
import java.time.format.TextStyle

/**
 * A child's own rules in words, in the app's language. The same sentences as
 * `ChildLocks.describe` in the model, which stays English for logs and tests.
 */
object LockWords {
    private const val MINUTES_PER_HOUR = 60
    private const val SECONDS_PER_MINUTE = 60
    private const val HALF_DAY = 12
    private const val HOURS_PER_DAY = 24

    /** A rule's title and the line under it: "Limit YouTube" and "30 min a day". */
    fun describe(lock: ChildLock): Pair<String, String> {
        val app = lock.appLabel.ifBlank { lock.packageName }
        val hours = hours(lock)
        return when (lock.kind) {
            ChildLockKind.APP_BLOCK -> str(R.string.ul_block_x, app) to str(R.string.ul_always_blocked)
            ChildLockKind.APP_LIMIT -> str(R.string.ul_limit_x, app) to str(R.string.ul_x_a_day, minutes(lock.dailyLimitMinutes))
            ChildLockKind.APP_HOURS -> str(R.string.ul_block_x_at_set_hours, app) to hours
            ChildLockKind.APP_ALLOWED_HOURS -> str(R.string.ul_x_only_at_set_hours, app) to str(R.string.ul_open_x, hours)
            ChildLockKind.APP_SUPERVISE ->
                str(R.string.ul_supervise_x, app) to str(R.string.ul_screenshots_x_while_used, watch(lock.watchEverySeconds))
            ChildLockKind.APP_NO_FLOATING -> str(R.string.ul_no_floating_x, app) to str(R.string.ul_still_opens_full_screen)
            ChildLockKind.APP_CHECK_PICTURES -> str(R.string.ul_check_pictures_in_x, app) to
                str(R.string.ul_x_closed_for_x_after_picture, level(lock.pictureLevel).first, minutes(PictureCheck.hold(lock.holdMinutes)))
            ChildLockKind.APP_NO_HIDDEN -> str(R.string.ul_no_private_in_x, app) to str(R.string.ul_closes_when_hidden)
            ChildLockKind.QUIET_TIME -> focus(lock.focusName) to str(R.string.ul_all_apps_pause_x, hours)
            ChildLockKind.INSTALL_BLOCK -> str(R.string.ul_block_installing_x, app) to str(R.string.ul_not_from_outside_play)
            ChildLockKind.INSTALL_ALL -> str(R.string.ul_stop_new_apps_outside_play) to str(R.string.ul_no_app_outside_play)
            ChildLockKind.PROTECTION -> protection(lock.protection)
        }
    }

    private fun hours(lock: ChildLock): String {
        val w = lock.window
        return str(R.string.ul_x_to_x_on_x, clock(w.startMinuteOfDay), clock(w.endMinuteOfDay), days(w.daysOfWeek))
    }

    private fun focus(name: FocusName): String = str(
        when (name) {
            FocusName.BEDTIME -> R.string.ul_bedtime
            FocusName.SCHOOL -> R.string.ul_school
            FocusName.QUIET -> R.string.ul_quiet_time
        },
    )

    private fun protection(protection: ProtectionLock): Pair<String, String> = when (protection) {
        ProtectionLock.PREVENT_UNINSTALL -> str(R.string.ul_prevent_uninstall) to str(R.string.ul_prevent_uninstall_detail)
        ProtectionLock.LOCK_SETTINGS -> str(R.string.ul_lock_settings) to str(R.string.ul_lock_settings_detail)
        ProtectionLock.BLOCK_POPUPS -> str(R.string.ul_block_popups) to str(R.string.ul_always_any_app)
        ProtectionLock.BLOCK_POPUPS_FOCUS -> str(R.string.ul_block_popups) to str(R.string.ul_during_bedtime_and_school)
        ProtectionLock.BLOCK_NEW_APPS -> str(R.string.ul_block_new_apps) to str(R.string.ul_block_new_apps_detail)
        ProtectionLock.SUPERVISE_NEW_APPS -> str(R.string.ul_supervise_new_apps) to str(R.string.ul_supervise_new_apps_detail)
    }

    /** How often a screenshot is taken: "every 5 min", "once a minute", "2 a minute". */
    fun watch(seconds: Int): String = when {
        seconds >= 2 * SECONDS_PER_MINUTE -> str(R.string.ul_every_x_min, seconds / SECONDS_PER_MINUTE)
        seconds >= SECONDS_PER_MINUTE -> str(R.string.ul_once_a_minute)
        else -> str(R.string.ul_x_a_minute, SECONDS_PER_MINUTE / seconds.coerceAtLeast(1))
    }

    /** "45 min", "2 h", "1 h 30 min". */
    fun minutes(minutes: Int): String = when {
        minutes < MINUTES_PER_HOUR -> str(R.string.ul_x_min, minutes)
        minutes % MINUTES_PER_HOUR == 0 -> str(R.string.ul_x_h, minutes / MINUTES_PER_HOUR)
        else -> str(R.string.ul_x_h_x_min, minutes / MINUTES_PER_HOUR, minutes % MINUTES_PER_HOUR)
    }

    /** "8:05 AM" from minutes after midnight. */
    fun clock(minuteOfDay: Int): String {
        val h = (minuteOfDay / MINUTES_PER_HOUR) % HOURS_PER_DAY
        val m = minuteOfDay % MINUTES_PER_HOUR
        val h12 = if (h % HALF_DAY == 0) HALF_DAY else h % HALF_DAY
        return "$h12:${m.toString().padStart(2, '0')} ${amPm(h)}"
    }

    /** "every day", "weekdays", "weekends" or the days by name. */
    fun days(days: Set<Int>): String = when {
        days.size == IsoDays.DAYS_PER_WEEK -> str(R.string.ul_every_day)
        days == IsoDays.WEEKDAYS -> str(R.string.ul_weekdays)
        days == IsoDays.WEEKEND -> str(R.string.ul_weekends)
        else -> days.sorted()
            .mapNotNull { runCatching { DayOfWeek.of(it).getDisplayName(TextStyle.SHORT, AppText.locale()) }.getOrNull() }
            .reduceOrNull { all, next -> str(R.string.ul_x_comma_x, all, next) }
            .orEmpty()
    }

    /** A picture-check level: its name, and what it closes the app on. */
    fun level(value: Int): Pair<String, String> = when (PictureCheck.level(value)) {
        PictureCheck.EXPLICIT -> str(R.string.ul_level_explicit) to str(R.string.ul_level_explicit_detail)
        PictureCheck.SUGGESTIVE -> str(R.string.ul_level_suggestive) to str(R.string.ul_level_suggestive_detail)
        else -> str(R.string.ul_level_strictest) to str(R.string.ul_level_strictest_detail)
    }
}
