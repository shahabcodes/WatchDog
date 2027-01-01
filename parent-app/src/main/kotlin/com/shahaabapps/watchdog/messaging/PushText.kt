package com.shahaabapps.watchdog.messaging

import com.shahaabapps.core.model.BlockAttemptReason
import com.shahaabapps.core.model.RequestKind
import com.shahaabapps.core.model.SiteConcern
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R

/** Pure text for the pushes [WatchdogMessagingService] turns into notifications. */

private val PKG_RE = Regex("""[A-Za-z0-9_]+(\.[A-Za-z0-9_]+)+""")
private val LINK_RE = Regex("(https?://|www\\.)\\S+", RegexOption.IGNORE_CASE)

/** [raw] trimmed when it looks like an Android package name, else null. */
internal fun validPackageOrNull(raw: String?): String? = raw?.trim()?.takeIf { PKG_RE.matches(it) }

/** The notification's second line: why the app was blocked. */
internal fun blockReasonText(reason: BlockAttemptReason): String = when (reason) {
    BlockAttemptReason.BLOCKED -> str(R.string.p_closed_by_you)
    BlockAttemptReason.LIMIT -> str(R.string.p_daily_limit_reached)
    BlockAttemptReason.HOURS -> str(R.string.p_not_allowed_at_this_time)
    BlockAttemptReason.BEDTIME -> str(R.string.p_bedtime)
    BlockAttemptReason.SCHOOL -> str(R.string.p_school)
    BlockAttemptReason.REVIEW -> str(R.string.p_waiting_for_your_review)
    BlockAttemptReason.INSTALL_GUARD -> str(R.string.p_not_installed_from_the_play_store)
    BlockAttemptReason.MULTI_WINDOW -> str(R.string.p_pop_up_split_screen_or_floating)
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
    val childName = data["childName"]?.let(::cleanPushLabel) ?: str(R.string.p_your_child)
    val title = if (kind != null) AskText.notificationTitle(kind, appLabel, childName)
    else data["title"]?.ifBlank { null } ?: str(R.string.p_a_new_request)
    val text = if (kind != null) AskText.notificationText(kind, appLabel, data["minutes"]?.toIntOrNull() ?: 0)
    else data["body"]?.ifBlank { null } ?: str(R.string.p_approve_it_or_tap_not_now)
    val body = if (phone.isNotEmpty()) str(R.string.p_x_on_x, text, phone) else text
    return title to body
}

/** Title and body for a place alert: "[childName] left [place]" / "arrived at". */
internal fun geofencePushText(childName: String, left: Boolean, place: String): Pair<String, String> {
    return if (left) {
        str(R.string.pc_x_left_x, childName, place) to str(R.string.pc_x_just_left_x, childName, place)
    } else {
        str(R.string.pc_x_arrived_at_x, childName, place) to str(R.string.pc_x_just_arrived_at_x, childName, place)
    }
}

/**
 * Title and body for a flagged-site alert. The host and browser come from the
 * child's computer, so they are cleaned like an app label (one line, no links),
 * and when the host didn't decrypt the alert names only the kind.
 */
internal fun siteAlarmPushText(childName: String, concern: SiteConcern, host: String?, browser: String?): Pair<String, String> {
    val title = when (concern) {
        SiteConcern.PROXY -> str(R.string.pc_x_opened_a_proxy_site, childName)
        SiteConcern.ANONYMIZER -> str(R.string.pc_x_opened_a_vpn_or_anonymiser, childName)
    }
    val site = host?.let(::cleanPushLabel)
    val where = browser?.let(::cleanPushLabel)
    val body = when {
        site != null && where != null -> str(R.string.pc_x_in_x_tap_to_see, site, where)
        site != null -> str(R.string.pc_x_tap_to_see_their_websites, site)
        else -> str(R.string.pc_tap_to_see_their_websites)
    }
    return title to body
}

/** Title and body for a blocked-app alert whose app [label] is known. */
internal fun blockAttemptPushText(childName: String, label: String, reason: BlockAttemptReason, count: Int): Pair<String, String> {
    val tries = if (count > 1 && reason != BlockAttemptReason.SIDELOAD_UPDATED) str(R.string.p_tried_x_times_2, count) else ""
    // An update forced in from outside the Play Store happened; it wasn't just tried.
    val title = when (reason) {
        BlockAttemptReason.SIDELOAD_UPDATED -> str(R.string.pc_x_updated_x, childName, label)
        // The app was open and allowed: it wasn't a try.
        BlockAttemptReason.PICTURE -> str(R.string.p_x_explicit_picture_in_x, childName, label)
        BlockAttemptReason.HIDDEN -> str(R.string.p_x_private_screen_in_x, childName, label)
        else -> str(R.string.p_x_tried_to_open_x, childName, label)
    }
    return title to blockReasonText(reason) + tries
}
