package com.shahaabapps.watchdog.messaging

import com.shahaabapps.core.model.RequestKind
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.util.MINUTES_PER_HOUR

/**
 * How an ask reads on the notification, the bell and the Requests widget, so the
 * three say the same thing. The app being asked about leads: a long child's
 * name must never push it out of a collapsed notification.
 */
object AskText {

    /** Asks that are about one app (the app's name leads the title). */
    fun isAboutApp(kind: RequestKind, appLabel: String): Boolean =
        appLabel.isNotBlank() && kind != RequestKind.EXTEND_BEDTIME

    /** Notification title: "YouTube · Leo", or just "Leo" when no app is involved. */
    fun notificationTitle(kind: RequestKind, appLabel: String, childName: String): String =
        if (isAboutApp(kind, appLabel)) "${appLabel.trim()} · $childName" else childName

    /** Notification text, the ask itself: "Asks to use it with supervision". */
    fun notificationText(kind: RequestKind, appLabel: String, minutes: Int): String {
        val app = isAboutApp(kind, appLabel)
        return when (kind) {
            RequestKind.MORE_TIME -> when {
                minutes <= 0 -> if (app) str(R.string.p_asks_for_more_time_on_it) else str(R.string.p_asks_for_more_time_on_all_apps)
                app -> str(R.string.p_asks_for_x_more_minutes_on_it, minutes)
                else -> str(R.string.p_asks_for_x_more_minutes_on_all, minutes)
            }
            RequestKind.EXTEND_BEDTIME -> if (minutes > 0) str(
                R.string.p_asks_to_stay_up_x_more_minutes,
                minutes,
            ) else str(R.string.p_asks_to_stay_up_later)
            else -> appAskText(kind, app)
        }
    }

    /** [notificationText] for the asks about one app's rule: "it" when the title names the app. */
    private fun appAskText(kind: RequestKind, app: Boolean): String = when (kind) {
        RequestKind.UNLOCK_APP -> if (app) str(R.string.p_asks_to_unlock_it) else str(R.string.p_asks_to_unlock_an_app)
        RequestKind.USE_IN_SCHOOL -> if (app) str(R.string.p_asks_to_use_it_during_school) else str(
            R.string.p_asks_to_use_an_app_during_school,
        )
        RequestKind.SUPERVISED_ACCESS -> if (app) str(
            R.string.p_asks_to_use_it_with_screenshots,
        ) else str(R.string.p_asks_to_use_an_app_with)
        RequestKind.LIFT_HOURS -> if (app) str(R.string.p_asks_to_remove_its_set_hours) else str(
            R.string.p_asks_to_remove_an_apps_set_hours,
        )
        else -> if (app) str(R.string.p_asks_to_install_it_from_outside) else str(R.string.p_asks_to_install_an_app_from)
    }

    /** The bell card's title: "YouTube — supervised", "Stay up 15 more min". */
    fun cardTitle(kind: RequestKind, appLabel: String, minutes: Int): String {
        val app = appLabel.trim().ifBlank { str(R.string.p_an_app) }
        return when (kind) {
            RequestKind.MORE_TIME -> when {
                // Not about one app: say so, or the parent can't tell what it's for.
                appLabel.isBlank() -> if (minutes > 0) str(
                    R.string.p_x_more_minutes_all_apps,
                    minutes,
                ) else str(R.string.p_more_time_all_apps)
                minutes > 0 -> str(R.string.p_x_x_more_min, app, minutes)
                else -> str(R.string.p_x_more_time, app)
            }
            RequestKind.UNLOCK_APP -> str(R.string.p_x_unlock, app)
            RequestKind.USE_IN_SCHOOL -> str(R.string.p_x_during_school, app)
            RequestKind.SUPERVISED_ACCESS -> str(R.string.p_x_with_screenshots, app)
            RequestKind.LIFT_HOURS -> str(R.string.p_x_remove_set_hours, app)
            RequestKind.ALLOW_INSTALL -> str(R.string.p_x_install, app)
            RequestKind.EXTEND_BEDTIME -> if (minutes > 0) str(R.string.p_stay_up_x_more_min, minutes) else str(R.string.p_stay_up_later)
        }
    }

    /** The widget's line under the child's name: "asks for 15 more minutes on YouTube". */
    fun asks(kind: RequestKind, appLabel: String, minutes: Int): String {
        val app = appLabel.trim().ifBlank { str(R.string.pc_an_app_lower) }
        return when (kind) {
            RequestKind.MORE_TIME -> when {
                minutes <= 0 -> if (appLabel.isBlank()) str(
                    R.string.p_asks_for_more_time_on_all_apps_2,
                ) else str(R.string.p_asks_for_more_time_on_x, app)
                appLabel.isBlank() -> str(R.string.p_asks_for_x_more_minutes_on_all_2, minutes)
                else -> str(R.string.p_asks_for_x_more_minutes_on_x, minutes, app)
            }
            RequestKind.UNLOCK_APP -> str(R.string.p_asks_to_unlock_x, app)
            RequestKind.USE_IN_SCHOOL -> str(R.string.p_asks_to_use_x_during_school, app)
            RequestKind.SUPERVISED_ACCESS -> str(R.string.p_asks_to_use_x_with_screenshots, app)
            RequestKind.LIFT_HOURS -> str(R.string.p_asks_to_remove_the_set_hours_on_x, app)
            RequestKind.ALLOW_INSTALL -> str(R.string.p_asks_to_install_x_from_outside_the, app)
            RequestKind.EXTEND_BEDTIME -> if (minutes > 0) str(
                R.string.p_asks_to_stay_up_x_more_minutes_2,
                minutes,
            ) else str(R.string.p_asks_to_stay_up_later_2)
        }
    }

    /**
     * What a one-tap Approve grants, in minutes from now: what the child asked
     * for, or half an hour. 0 for asks that change a rule for good (supervised,
     * set hours, installs): those always open their own confirm.
     */
    fun quickApproveMinutes(kind: RequestKind, minutes: Int): Int = when (kind) {
        RequestKind.SUPERVISED_ACCESS, RequestKind.LIFT_HOURS, RequestKind.ALLOW_INSTALL -> 0
        else -> if (minutes > 0) minutes else DEFAULT_APPROVE_MINUTES
    }

    /** "15 min", "1 hour", "1 h 30 min". */
    fun duration(minutes: Int): String = when {
        minutes < MINUTES_PER_HOUR -> str(R.string.pc_x_min_plain, minutes)
        minutes == MINUTES_PER_HOUR -> str(R.string.pc_1_hour)
        minutes % MINUTES_PER_HOUR == 0 -> str(R.string.pc_x_hours, minutes / MINUTES_PER_HOUR)
        else -> str(R.string.p_x_h_x_min, minutes / MINUTES_PER_HOUR, minutes % MINUTES_PER_HOUR)
    }

    /** What a one-tap Approve grants when the child didn't say how long. */
    private const val DEFAULT_APPROVE_MINUTES = 30
}
