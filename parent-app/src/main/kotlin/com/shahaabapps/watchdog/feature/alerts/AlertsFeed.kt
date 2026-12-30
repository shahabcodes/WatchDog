package com.shahaabapps.watchdog.feature.alerts

import com.shahaabapps.core.model.Geofence
import com.shahaabapps.core.model.GeofenceEvent
import com.shahaabapps.core.model.HomeMessage
import com.shahaabapps.core.model.InstallGuard
import com.shahaabapps.core.model.RequestKind
import com.shahaabapps.core.model.RequestStatus
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.core.ui.text.AppText
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.messaging.AskText
import com.shahaabapps.watchdog.messaging.BellLog
import com.shahaabapps.watchdog.util.DAYS_PER_WEEK
import com.shahaabapps.watchdog.util.DAY_MS
import com.shahaabapps.watchdog.util.MINUTE_MS
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.abs

/**
 * One alert row: the raw event plus the resolved place name and whether that
 * place is a currently-saved location (so unknown places read differently).
 */
data class AlertItem(
    val event: GeofenceEvent,
    val placeName: String?,
    val known: Boolean,
    /** Which of the child's phones it came from ("" when the child has one phone). */
    val phone: String = "",
    /** The id of that phone, whatever it is called: the Map opens that device's day from the row. "" when not known. */
    val phoneId: String = "",
)

/** How far back answered asks stay in the bell. */
internal const val HISTORY_MS = DAYS_PER_WEEK * DAY_MS

/** Most place alerts the bell lists. */
private const val MAX_PLACE_ALERTS = 80

/** Grants up to this long read "for 2 h"; longer ones read "until 9:00 PM". */
private const val MAX_DURATION_GRANT_MINUTES = 240

/**
 * The bell's history, newest first: place alerts, asks already answered in the
 * last week (and since "Clear all" at [clearedAt]), and blocked-app attempts.
 */
internal fun mergeHistory(
    places: List<AlertItem>,
    requests: List<TimeRequest>,
    blocked: List<BellLog.Attempt>,
    clearedAt: Long,
    nowMillis: Long,
    messages: List<HomeMessage> = emptyList(),
): List<FeedRow> {
    val weekAgo = nowMillis - HISTORY_MS
    val answered = requests.filter {
        it.status != RequestStatus.PENDING && it.respondedAtMillis > maxOf(clearedAt, weekAgo)
    }
    // An ask sent from the block screen is the same moment as its attempt: one row.
    val attempts = blocked.filterNot { attempt -> requests.any { foldsInto(attempt, it) } }
    val sent = messages.filter { it.createdAtMillis > maxOf(clearedAt, weekAgo) }
    val rows = places.map { FeedRow.Place(it) } + answered.map { FeedRow.Answered(it) } +
        attempts.map { FeedRow.Blocked(it) } + sent.map { FeedRow.Message(it) }
    return rows.sortedByDescending { it.atMillis }
}

/** How close an ask must follow a blocked attempt on the same app to stand for it. */
internal const val ASK_FOLDS_ATTEMPT_MS = MINUTE_MS

/** True when [request] was sent from the block screen of [attempt] (same phone and app, within a minute). */
internal fun foldsInto(attempt: BellLog.Attempt, request: TimeRequest): Boolean =
    attempt.appPackage.isNotBlank() &&
        attempt.appPackage == request.appPackage &&
        (request.childId.isBlank() || attempt.childId.isBlank() || attempt.childId == request.childId) &&
        abs(request.createdAtMillis - attempt.atMillis) <= ASK_FOLDS_ATTEMPT_MS

/** One row of the bell's history (place alerts, answered asks, blocked apps), newest first. */
sealed interface FeedRow {
    val atMillis: Long
    val key: String

    data class Place(val item: AlertItem) : FeedRow {
        override val atMillis get() = item.event.timestampMillis
        override val key get() = "p:${item.event.id}:${item.event.timestampMillis}"
    }

    /** An ask that was approved or turned down ("Not now"). */
    data class Answered(val request: TimeRequest) : FeedRow {
        override val atMillis get() = request.respondedAtMillis
        override val key get() = "r:${request.childId}:${request.id}"
    }

    /** A message home: "I'm on my way", or "Asked for help". */
    data class Message(val message: HomeMessage) : FeedRow {
        override val atMillis get() = message.createdAtMillis
        override val key get() = "m:${message.childId}:${message.id}"
    }

    /** "Leo tried to open Chrome". */
    data class Blocked(val attempt: BellLog.Attempt) : FeedRow {
        override val atMillis get() = attempt.atMillis
        override val key get() = "b:${attempt.childId}:${attempt.appPackage}:${attempt.atMillis}"
    }
}

/**
 * The app a history row is about, when its rule page can be opened from the row: the phone the
 * row came from and the app's package. Null for a row about no app, for one whose phone is not
 * known, and for an app that was only asked to be installed (it has no rule page yet).
 */
internal fun appOf(row: FeedRow): Pair<String, String>? = when (row) {
    is FeedRow.Answered -> row.request.takeIf {
        it.kind != RequestKind.ALLOW_INSTALL && AskText.isAboutApp(it.kind, it.appLabel)
    }?.let { it.childId to it.appPackage }
    is FeedRow.Blocked -> row.attempt.childId to row.attempt.appPackage
    else -> null
}?.takeIf { (phone, pkg) -> phone.isNotBlank() && pkg.isNotBlank() }

/**
 * The phone and the moment an arrival or a leaving row is about, to replay that day on the Map from it.
 * Null for any other row, and for a place row that does not know its phone or its time.
 */
internal fun placeMomentOf(row: FeedRow): Pair<String, Long>? =
    (row as? FeedRow.Place)?.item
        ?.takeIf { it.phoneId.isNotBlank() && it.event.timestampMillis > 0L }
        ?.let { it.phoneId to it.event.timestampMillis }

/**
 * The bell's place alerts: the newest 80 [events] (phone, event), each named after
 * its saved place in [geofences] (else the event's own name), and marked unknown
 * when it has neither. [phoneLabel] names the phone ("" for a child with one).
 */
internal fun alertItems(
    events: List<Pair<String, GeofenceEvent>>,
    geofences: List<Geofence>,
    phoneLabel: (String) -> String,
): List<AlertItem> {
    val byId = geofences.associateBy { it.id }
    return events.sortedByDescending { it.second.timestampMillis }.take(MAX_PLACE_ALERTS).map { (phone, e) ->
        val saved = byId[e.geofenceId]
        val name = saved?.name?.ifBlank { null } ?: e.geofenceName.ifBlank { null }
        AlertItem(
            event = e,
            placeName = name,
            known = saved != null || e.geofenceName.isNotBlank(),
            phone = phoneLabel(phone),
            phoneId = phone,
        )
    }
}

/** What to say after approving [request] until [grantUntilMillis] (0: the default window). */
internal fun approvedText(
    request: TimeRequest,
    grantUntilMillis: Long,
    childName: String,
    nowMillis: Long,
    zone: ZoneId = ZoneId.systemDefault(),
): String {
    val who = childName.ifBlank { str(R.string.p_your_child) }
    val what = request.appLabel.ifBlank { null }
    val mins = if (grantUntilMillis > 0) ((grantUntilMillis - nowMillis + MINUTE_MS / 2) / MINUTE_MS).toInt() else 0
    // A short grant reads "for 30 min"; a longer one "until 9:00 PM".
    val length = if (mins in 1..MAX_DURATION_GRANT_MINUTES) AskText.duration(mins) else null
    val clock = if (grantUntilMillis > 0 && length == null) {
        val short = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(AppText.locale())
        Instant.ofEpochMilli(grantUntilMillis).atZone(zone).format(short)
    } else null
    return when {
        request.kind == RequestKind.EXTEND_BEDTIME -> approvedStayUp(who, length, clock)
        what != null -> approvedUse(who, what, length, clock)
        else -> approvedFor(who, length, clock)
    }
}

private fun approvedStayUp(who: String, length: String?, clock: String?): String = when {
    length != null -> str(R.string.pb_approved_x_can_stay_up_for_x, who, length)
    clock != null -> str(R.string.pb_approved_x_can_stay_up_until_x, who, clock)
    else -> str(R.string.pb_approved_x_can_stay_up_later, who)
}

private fun approvedUse(who: String, what: String, length: String?, clock: String?): String = when {
    length != null -> str(R.string.pb_approved_x_can_use_x_for_x, who, what, length)
    clock != null -> str(R.string.pb_approved_x_can_use_x_until_x, who, what, clock)
    else -> str(R.string.p_approved_x_can_use_x, who, what)
}

private fun approvedFor(who: String, length: String?, clock: String?): String = when {
    length != null -> str(R.string.pb_approved_for_x_for_x, who, length)
    clock != null -> str(R.string.pb_approved_for_x_until_x, who, clock)
    else -> str(R.string.pb_approved_for_child_x, who)
}

/**
 * The install guard that lets [pkg] be installed (added to the allowed list, or
 * taken off the blocked one), or null when [guard] doesn't block it.
 */
internal fun guardAllowing(guard: InstallGuard, pkg: String): InstallGuard? = when {
    pkg.isBlank() || !guard.blocks(pkg) -> null
    guard.allowlist -> guard.copy(packages = guard.packages + pkg)
    else -> guard.copy(packages = guard.packages - pkg)
}
