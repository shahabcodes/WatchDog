package com.shahaabapps.shield.enforcement

import com.shahaabapps.core.model.ChildLocks
import com.shahaabapps.core.model.RequestKind
import com.shahaabapps.core.model.RequestStatus
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.core.ui.text.LockWords
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.R

/** Minutes the block screen asks for (more time, or staying up past bedtime). */
private const val ASK_MINUTES = 15

/** Blocked by the app's allowed/blocked hours (RuleEvaluator's HOURS reasons). */
internal fun isHoursBlock(reason: String): Boolean =
    reason.startsWith("Blocked at this time") || reason.startsWith(OUTSIDE_HOURS_REASON)

/** RuleEvaluator's reason outside an app's allowed hours. */
internal const val OUTSIDE_HOURS_REASON = "Outside allowed hours"

/** BlockDecider's reason for a new app that waits for a parent. */
private const val NEW_APP_REASON = "This new app"

// Shared with the pop-up / split-screen cover (WindowGuard) so both say the same.
internal enum class BlockVariant { TIMESUP, BEDTIME, SCHOOL, BLOCKED, CLOSED_NOW, QUIET }

/** The reason during a quiet time the child added on this phone. It has the word "bedtime" in it: see [variantFor]. */
internal const val QUIET_REASON = "Quiet time you set, like bedtime 😴"

/** The start of the reason while a parent's "Close apps" is on; the time it ends follows. */
internal const val CLOSED_NOW_REASON = "Closed by your parent until "

/** The reason while a parent's "Close apps" is on, ending at [untilMillis]: "… until 6:30 PM". */
internal fun closedNowReason(untilMillis: Long): String =
    CLOSED_NOW_REASON + java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date(untilMillis))

/** RuleEvaluator's reason when the app's daily limit is used up. */
internal const val DAILY_LIMIT_REASON = "Daily time limit reached"

/**
 * Which block screen a reason gets. Only the daily limit is "Time's up": matching
 * loose words ("time", "up") gave set-hours blocks ("Blocked at this time") a
 * Time's up screen and an "Ask for 15 more minutes" that doesn't fit them.
 */
internal fun variantFor(reason: String): BlockVariant {
    val r = reason.lowercase()
    return when {
        reason.startsWith(CLOSED_NOW_REASON) -> BlockVariant.CLOSED_NOW
        // Before Bedtime: a quiet time's reason has the word "bedtime" in it, and its page has no ask.
        reason.startsWith(QUIET_REASON) -> BlockVariant.QUIET
        "bedtime" in r -> BlockVariant.BEDTIME
        "school" in r -> BlockVariant.SCHOOL
        reason.startsWith(DAILY_LIMIT_REASON) -> BlockVariant.TIMESUP
        else -> BlockVariant.BLOCKED
    }
}

/** The page's title. [reason] only chooses between titles of a plain block: outside its hours, new, a picture, a file. */
internal fun blockTitle(variant: BlockVariant, label: String, reason: String = ""): String = when (variant) {
    BlockVariant.TIMESUP -> str(R.string.kw_thats_all_your_x_for_today, label)
    BlockVariant.BEDTIME -> str(R.string.k_bedtime)
    BlockVariant.SCHOOL -> str(R.string.kw_school_time)
    BlockVariant.BLOCKED -> closedTitle(label, reason)
    BlockVariant.CLOSED_NOW -> str(R.string.kw_apps_are_closed_for_now)
    BlockVariant.QUIET -> str(R.string.kv_quiet_time)
}

private fun closedTitle(label: String, reason: String): String = when {
    reason.startsWith(PICTURE_REASON) -> str(R.string.kc3_x_closed_itself, label)
    isInstallBlock(reason) -> str(R.string.kc3_x_stays_closed, label)
    reason.startsWith(NEW_APP_REASON) -> str(R.string.kc3_x_is_new_here, label)
    isHoursBlock(reason) -> str(R.string.kc3_x_is_closed_right_now, label)
    else -> str(R.string.kw_x_is_closed, label)
}

/**
 * The line under the title, in plain words for the child. [reason] is the
 * enforcement reason (matched by [variantFor] / [isHoursBlock], so it isn't
 * shown as-is).
 */
internal fun blockMessage(variant: BlockVariant, label: String, reason: String): String = when {
    reason == HIDDEN_REASON -> str(R.string.kw_block_hidden_screen, label)
    isPictureBlock(reason) -> str(R.string.kv_block_picture) + pictureTail(reason)
    isInstallBlock(reason) -> str(R.string.kv_block_not_from_play_store)
    reason.startsWith(NEW_APP_REASON) -> str(R.string.kv_block_new_app)
    reason.startsWith("Blocked at this time") -> str(R.string.kw_block_at_this_time, label)
    reason.startsWith(OUTSIDE_HOURS_REASON) -> openHoursMessage(label, reason)
    variant == BlockVariant.TIMESUP -> timeUsedMessage(reason)
    variant == BlockVariant.QUIET -> quietMessage(reason)
    variant == BlockVariant.BEDTIME -> str(R.string.kv_block_bedtime)
    variant == BlockVariant.SCHOOL -> str(R.string.kv_block_school)
    variant == BlockVariant.CLOSED_NOW ->
        str(R.string.kv_block_closed_until, reason.removePrefix(CLOSED_NOW_REASON))
    else -> str(R.string.kv_block_closed)
}

/** The ask button's words; null where the page has no ask (a quiet time the child set). */
internal fun askLabelFor(variant: BlockVariant, reason: String = ""): String? = when (variant) {
    BlockVariant.TIMESUP -> str(R.string.kw_ask_for_x_more_minutes, ASK_MINUTES)
    BlockVariant.BEDTIME -> str(R.string.kw_ask_to_stay_up_x_minutes, ASK_MINUTES)
    BlockVariant.SCHOOL -> str(R.string.kv_ask_to_use_it_at_school)
    // Closed by its hours: it opens later by itself, so the ask is for now.
    BlockVariant.BLOCKED -> str(if (isHoursBlock(reason)) R.string.kc5_ask_to_open_it_now else R.string.kv_ask_to_open_it)
    BlockVariant.CLOSED_NOW -> str(R.string.kw_ask_to_use_this_app)
    BlockVariant.QUIET -> null
}

/** Why the install guard stops a sideloaded app (EnforcementService's block reason). */
internal const val INSTALL_GUARD_REASON = "This app isn't allowed to be installed from outside the Play Store."

internal fun isInstallBlock(reason: String?): Boolean = reason == INSTALL_GUARD_REASON

/** Why "Check pictures" closed an app (EnforcementService's block reason). */
internal const val PICTURE_REASON = "A picture on screen isn't allowed."

private const val MS_PER_MINUTE = 60_000L

/** [PICTURE_REASON] with how long the app stays closed (whole minutes, rounded up). */
internal fun pictureReason(leftMs: Long): String {
    val minutes = ((leftMs + MS_PER_MINUTE - 1) / MS_PER_MINUTE).toInt().coerceAtLeast(1)
    return "$PICTURE_REASON You can open it again in ${ChildLocks.minutesLabel(minutes)}."
}

/**
 * The end of a picture block's message, " It opens again in 5 min. …", in the app's
 * language. The reason itself stays English because it is also written to diagnostics, so
 * the minutes are read back out of it; a reason that can't be read is shown as it is.
 */
private fun pictureTail(reason: String): String {
    val tail = reason.removePrefix(PICTURE_REASON)
    val hours = HOURS_IN_REASON.find(tail)?.groupValues?.get(1)?.toIntOrNull() ?: 0
    val mins = MINUTES_IN_REASON.find(tail)?.groupValues?.get(1)?.toIntOrNull() ?: 0
    val total = hours * MINUTES_PER_HOUR + mins
    return if (total > 0) " " + str(R.string.kv_opens_again_in_x, LockWords.minutes(total)) else tail
}

private val HOURS_IN_REASON = Regex("""(\d+) h""")
private val MINUTES_IN_REASON = Regex("""(\d+) min""")
private const val MINUTES_PER_HOUR = 60

/** Why "Close when the screen is hidden" closed an app. */
internal const val HIDDEN_REASON = "This app's screen is hidden from Okiddo Kids."

/** Closed by something Shield saw (a picture, a hidden screen): there is nothing to ask a parent for. */
internal fun isPictureBlock(reason: String?): Boolean = reason == HIDDEN_REASON || reason?.startsWith(PICTURE_REASON) == true

/** The request the "Ask…" button sends to the parent for this kind of block; null where there is no ask. */
internal fun askRequestFor(variant: BlockVariant, pkg: String, label: String, reason: String? = null): TimeRequest? = when {
    // Stopped by the install guard: a time grant can't lift it, so ask to allow the app.
    isInstallBlock(reason) -> TimeRequest(kind = RequestKind.ALLOW_INSTALL, appPackage = pkg, appLabel = label)
    else -> timeAsk(variant, pkg, label)
}

private fun timeAsk(variant: BlockVariant, pkg: String, label: String): TimeRequest? = when (variant) {
    BlockVariant.TIMESUP ->
        TimeRequest(kind = RequestKind.MORE_TIME, appPackage = pkg, appLabel = label, minutes = ASK_MINUTES)
    BlockVariant.BEDTIME -> TimeRequest(kind = RequestKind.EXTEND_BEDTIME, minutes = ASK_MINUTES)
    BlockVariant.SCHOOL -> TimeRequest(kind = RequestKind.USE_IN_SCHOOL, appPackage = pkg, appLabel = label)
    BlockVariant.BLOCKED, BlockVariant.CLOSED_NOW ->
        TimeRequest(kind = RequestKind.UNLOCK_APP, appPackage = pkg, appLabel = label)
    // A quiet time the child set has nothing to ask for, and never sends a stay-up ask.
    BlockVariant.QUIET -> null
}

/** The optional second ask on the block screen: its texts and the request kind it sends. */
internal data class SecondAskSpec(val title: String, val subtitle: String, val kind: RequestKind)

/**
 * Hours blocks can ask to remove the hours; plain blocks can ask for supervised use; others have none.
 * A new app has none either: a grown-up looks at it first, and the first ask is still there.
 */
internal fun secondAskFor(variant: BlockVariant, pkg: String, reason: String): SecondAskSpec? = when {
    pkg.isBlank() || isInstallBlock(reason) || isPictureBlock(reason) -> null
    reason.startsWith(NEW_APP_REASON) -> null
    isHoursBlock(reason) ->
        SecondAskSpec(
            str(R.string.kw_ask_to_remove_the_set_hours),
            str(R.string.kw_so_you_can_use_it_at_any_time),
            RequestKind.LIFT_HOURS,
        )
    variant == BlockVariant.BLOCKED ->
        SecondAskSpec(
            str(R.string.k_ask_to_use_it_with_screenshots),
            str(R.string.kw_parent_would_see_screenshots),
            RequestKind.SUPERVISED_ACCESS,
        )
    else -> null
}

/**
 * Whether [request] was answered after the screen for [pkg] appeared at [shownAt] and concerns it.
 * [stayUp] is false on a quiet-time page: an answer about staying up is not about that page.
 */
internal fun isForBlockScreen(request: TimeRequest, pkg: String, shownAt: Long, stayUp: Boolean = true): Boolean =
    request.respondedAtMillis >= shownAt &&
        (request.appPackage == pkg && pkg.isNotBlank() || stayUp && request.kind == RequestKind.EXTEND_BEDTIME)

/**
 * The parent approved an ask for this screen (hours lifted only changes the rule, so
 * it doesn't count). An app approval older than the app's last rule change
 * ([ruleUpdatedAt]) was voided by it (as in GrantWindows.appAllowed): without this,
 * an approval from just before a re-block closed the block screen again and again.
 * An approval that gives time only counts while that time lasts ([now]): otherwise a
 * short grant that just ended closed the block screen it had caused.
 * With [stayUp] false (a quiet-time page) a stay-up approval never counts.
 */
internal fun approvedForBlockScreen(
    requests: List<TimeRequest>,
    pkg: String,
    shownAt: Long,
    now: Long,
    ruleUpdatedAt: Long = 0L,
    stayUp: Boolean = true,
): Boolean =
    requests.any { r ->
        r.status == RequestStatus.APPROVED && isForBlockScreen(r, pkg, shownAt, stayUp) && r.kind != RequestKind.LIFT_HOURS &&
            grantStillOpen(r, pkg, now, ruleUpdatedAt)
    }

private fun grantStillOpen(r: TimeRequest, pkg: String, now: Long, ruleUpdatedAt: Long): Boolean {
    val grants = GrantWindows.from(listOf(r))
    return when {
        r.kind == RequestKind.EXTEND_BEDTIME -> grants.focusSuppressed(now)
        // Supervised access and installs change a rule rather than give time.
        r.kind == RequestKind.SUPERVISED_ACCESS || r.kind == RequestKind.ALLOW_INSTALL ->
            r.respondedAtMillis >= ruleUpdatedAt
        else -> grants.appAllowed(pkg, now, ruleUpdatedAt)
    }
}

/** The newest ask for this screen's app (or bedtime) still waiting for the parent. */
internal fun waitingForBlockScreen(requests: List<TimeRequest>, pkg: String, bedtime: Boolean): TimeRequest? =
    requests.firstOrNull { r ->
        r.status == RequestStatus.PENDING &&
            if (bedtime) r.kind == RequestKind.EXTEND_BEDTIME else r.appPackage == pkg && pkg.isNotBlank()
    }

/** When the parent last said "Not now" to an ask for this screen, or null if they haven't. */
internal fun lastDeniedForBlockScreen(requests: List<TimeRequest>, pkg: String, shownAt: Long, stayUp: Boolean = true): Long? =
    requests.filter { it.status == RequestStatus.DENIED && isForBlockScreen(it, pkg, shownAt, stayUp) }
        .maxOfOrNull { it.respondedAtMillis }
