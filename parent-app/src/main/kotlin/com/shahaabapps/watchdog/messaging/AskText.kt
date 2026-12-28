package com.shahaabapps.watchdog.messaging

import com.shahaabapps.core.model.RequestKind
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
                minutes <= 0 -> if (app) "Asks for more time on it" else "Asks for more time on all apps"
                app -> "Asks for $minutes more minutes on it"
                else -> "Asks for $minutes more minutes on all apps"
            }
            RequestKind.EXTEND_BEDTIME -> if (minutes > 0) "Asks to stay up $minutes more minutes" else "Asks to stay up later"
            else -> appAskText(kind, app)
        }
    }

    /** [notificationText] for the asks about one app's rule: "it" when the title names the app. */
    private fun appAskText(kind: RequestKind, app: Boolean): String = when (kind) {
        RequestKind.UNLOCK_APP -> if (app) "Asks to unlock it" else "Asks to unlock an app"
        RequestKind.USE_IN_SCHOOL -> if (app) "Asks to use it during school" else "Asks to use an app during school"
        RequestKind.SUPERVISED_ACCESS -> if (app) "Asks to use it with screenshots" else "Asks to use an app with screenshots"
        RequestKind.LIFT_HOURS -> if (app) "Asks to remove its set hours" else "Asks to remove an app's set hours"
        else -> if (app) "Asks to install it from outside the Play Store" else "Asks to install an app from outside the Play Store"
    }

    /** The bell card's title: "YouTube — supervised", "Stay up 15 more min". */
    fun cardTitle(kind: RequestKind, appLabel: String, minutes: Int): String {
        val app = appLabel.trim().ifBlank { "An app" }
        return when (kind) {
            RequestKind.MORE_TIME -> when {
                // Not about one app: say so, or the parent can't tell what it's for.
                appLabel.isBlank() -> if (minutes > 0) "$minutes more minutes · all apps" else "More time · all apps"
                minutes > 0 -> "$app — $minutes more min"
                else -> "$app — more time"
            }
            RequestKind.UNLOCK_APP -> "$app — unlock"
            RequestKind.USE_IN_SCHOOL -> "$app — during school"
            RequestKind.SUPERVISED_ACCESS -> "$app — with screenshots"
            RequestKind.LIFT_HOURS -> "$app — remove set hours"
            RequestKind.ALLOW_INSTALL -> "$app — install"
            RequestKind.EXTEND_BEDTIME -> if (minutes > 0) "Stay up $minutes more min" else "Stay up later"
        }
    }

    /** The widget's line under the child's name: "asks for 15 more minutes on YouTube". */
    fun asks(kind: RequestKind, appLabel: String, minutes: Int): String {
        val app = appLabel.trim().ifBlank { "an app" }
        return when (kind) {
            RequestKind.MORE_TIME -> when {
                minutes <= 0 -> if (appLabel.isBlank()) "asks for more time on all apps" else "asks for more time on $app"
                appLabel.isBlank() -> "asks for $minutes more minutes on all apps"
                else -> "asks for $minutes more minutes on $app"
            }
            RequestKind.UNLOCK_APP -> "asks to unlock $app"
            RequestKind.USE_IN_SCHOOL -> "asks to use $app during school"
            RequestKind.SUPERVISED_ACCESS -> "asks to use $app with screenshots"
            RequestKind.LIFT_HOURS -> "asks to remove the set hours on $app"
            RequestKind.ALLOW_INSTALL -> "asks to install $app from outside the Play Store"
            RequestKind.EXTEND_BEDTIME -> if (minutes > 0) "asks to stay up $minutes more minutes" else "asks to stay up later"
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
        minutes < MINUTES_PER_HOUR -> "$minutes min"
        minutes % MINUTES_PER_HOUR == 0 -> if (minutes == MINUTES_PER_HOUR) "1 hour" else "${minutes / MINUTES_PER_HOUR} hours"
        else -> "${minutes / MINUTES_PER_HOUR} h ${minutes % MINUTES_PER_HOUR} min"
    }

    /** What a one-tap Approve grants when the child didn't say how long. */
    private const val DEFAULT_APPROVE_MINUTES = 30
}
