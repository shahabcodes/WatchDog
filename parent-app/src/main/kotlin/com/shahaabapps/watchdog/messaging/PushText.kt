package com.shahaabapps.watchdog.messaging

import com.shahaabapps.core.model.BlockAttemptReason
import com.shahaabapps.core.model.RequestKind

/** Pure text for the pushes [WatchdogMessagingService] turns into notifications. */

private val PKG_RE = Regex("""[A-Za-z0-9_]+(\.[A-Za-z0-9_]+)+""")
private val LINK_RE = Regex("(https?://|www\\.)\\S+", RegexOption.IGNORE_CASE)

/** [raw] trimmed when it looks like an Android package name, else null. */
internal fun validPackageOrNull(raw: String?): String? = raw?.trim()?.takeIf { PKG_RE.matches(it) }

/** The notification's second line: why the app was blocked. */
internal fun blockReasonText(reason: BlockAttemptReason): String = when (reason) {
    BlockAttemptReason.BLOCKED -> "Closed by you"
    BlockAttemptReason.LIMIT -> "Daily limit reached"
    BlockAttemptReason.HOURS -> "Not allowed at this time"
    BlockAttemptReason.BEDTIME -> "Bedtime"
    BlockAttemptReason.SCHOOL -> "School"
    BlockAttemptReason.REVIEW -> "Waiting for your review"
    BlockAttemptReason.INSTALL_GUARD -> "Not installed from the Play Store"
    BlockAttemptReason.MULTI_WINDOW -> "Pop-up, split-screen or floating view is off"
    BlockAttemptReason.PICTURE -> PICTURE_CLOSED
    BlockAttemptReason.HIDDEN -> HIDDEN_CLOSED
    BlockAttemptReason.SIDELOAD_UPDATED -> WatchdogMessagingService.UPDATED_OUTSIDE
}

/** Why "Check pictures" closed an app, as the alert and the Notifications list say it. */
/** Why "Close when the screen is hidden" closed an app. */
internal const val HIDDEN_CLOSED = "Okiddo Kids closed it: the app hid its screen, as a private tab does"

internal const val PICTURE_CLOSED = "Okiddo Kids closed it: an explicit picture was on screen"

/** Longest app name shown in a push, ellipsis included. */
private const val MAX_PUSH_LABEL_LENGTH = 60

/**
 * The app's name comes from the child's phone: one line, no links, short, so
 * a tampered phone can't make the alert look like a sign-in prompt.
 */
internal fun cleanPushLabel(label: String): String? {
    val text = label.replace(LINK_RE, "").replace(Regex("\\s+"), " ").trim()
    if (text.isEmpty()) return null
    return if (text.length > MAX_PUSH_LABEL_LENGTH) text.take(MAX_PUSH_LABEL_LENGTH - 1) + "…" else text
}

/** Title and body for a child's ask, built from the push's [data]; [phone] names the asking phone, or is empty. */
internal fun requestPushText(data: Map<String, String>, phone: String): Pair<String, String> {
    val kind = runCatching { RequestKind.valueOf(data["kind"].orEmpty()) }.getOrNull()
    // Built here from the ask's parts, app first ("YouTube · Leo" / "Asks to
    // unlock it"), so a long name can't hide which app it's about.
    val appLabel = data["appLabel"]?.let(::cleanPushLabel)?.takeIf { it != "an app" }.orEmpty()
    val childName = data["childName"]?.let(::cleanPushLabel) ?: "Your child"
    val title = if (kind != null) AskText.notificationTitle(kind, appLabel, childName)
    else data["title"]?.ifBlank { null } ?: "A new request"
    val text = if (kind != null) AskText.notificationText(kind, appLabel, data["minutes"]?.toIntOrNull() ?: 0)
    else data["body"]?.ifBlank { null } ?: "Approve it or tap Not now."
    val body = if (phone.isNotEmpty()) "$text · on $phone" else text
    return title to body
}

/** Title and body for a place alert: "[childName] left [place]" / "arrived at". */
internal fun geofencePushText(childName: String, left: Boolean, place: String): Pair<String, String> {
    val verb = if (left) "left" else "arrived at"
    return "$childName $verb $place" to "$childName just $verb $place."
}

/** Title and body for a blocked-app alert whose app [label] is known. */
internal fun blockAttemptPushText(childName: String, label: String, reason: BlockAttemptReason, count: Int): Pair<String, String> {
    val tries = if (count > 1 && reason != BlockAttemptReason.SIDELOAD_UPDATED) " · tried $count times" else ""
    // An update forced in from outside the Play Store happened; it wasn't just tried.
    val title = when (reason) {
        BlockAttemptReason.SIDELOAD_UPDATED -> "$childName updated $label"
        // The app was open and allowed: it wasn't a try.
        BlockAttemptReason.PICTURE -> "$childName: explicit picture in $label"
        BlockAttemptReason.HIDDEN -> "$childName: private screen in $label"
        else -> "$childName tried to open $label"
    }
    return title to blockReasonText(reason) + tries
}
