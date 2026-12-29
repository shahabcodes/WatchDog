package com.shahaabapps.shield.enforcement

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import com.shahaabapps.core.model.BlockAttemptReason
import com.shahaabapps.core.model.MultiWindowBlock
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.R
import com.shahaabapps.shield.minuteOfDay
import java.util.Calendar
import java.util.TimeZone

/**
 * Why an app must be blocked right now: the name to show, the child-facing
 * reason, and the [kind] the parent's blocked-app alert reports.
 */
internal data class BlockDecision(val label: String, val reason: String?, val kind: BlockAttemptReason)

/**
 * Decides whether an app must be blocked now: focus windows, install guard,
 * new-app review and app rules, plus what covers an app's pop-up / split / PiP
 * window. No side effects.
 */
internal class BlockDecider(
    private val context: Context,
    private val inputs: EnforcementInputs,
    private val usageTracker: UsageTracker,
    private val installGuardKeepsClosed: (String) -> Boolean,
) {
    private val packageManager get() = context.packageManager

    /**
     * Whether [packageName] must be blocked now, and why (null = allowed). No side
     * effects, so it serves the app in front and any other visible window alike.
     */
    fun decide(packageName: String): BlockDecision? {
        if (!inputs.supervised) return null // device no longer supervised — no restrictions
        if (packageName == context.packageName) return null
        // Keyboards and the system UI are never "apps" to block, whatever the rule.
        if (packageName in TRANSIENT_PACKAGES) return null

        pictureHold(packageName)?.let { return it }

        val now = TrustedClock.now()
        // Parent-approved temporary exceptions. A grant only counts while it is at
        // least as new as the app's last rule change, so re-blocking an app (which
        // bumps updatedAtMillis) immediately voids a lingering approval.
        val ruleUpdatedAt = inputs.rulesByPackage[packageName]?.updatedAtMillis ?: 0L
        val grants = inputs.grants
        val appAllowed = grants.appAllowed(packageName, now, ruleUpdatedAt)
        val focusSuppressed = grants.focusSuppressed(now)

        // A parent's "Close apps" is lifted only by an approval for this app given after
        // it was pressed: an older approval, or a bedtime extension, does not reopen it.
        val focus = inputs.focus
        val lifted = if (focus.closedAt(now)) {
            grants.appAllowed(packageName, now, maxOf(ruleUpdatedAt, focus.closedSinceMillis))
        } else {
            focusSuppressed || appAllowed
        }
        return focusBlock(packageName, lifted)
            ?: installGuardBlock(packageName)
            ?: ruleBlock(packageName, appAllowed)
    }

    /**
     * The apps the child can open right now, for a closed screen's "Still open
     * for you": every app with an icon on the home screen that [decide] would let
     * through, except [except] (the one just closed). Reads only; changes nothing.
     */
    fun stillOpen(except: String): List<OpenApp> {
        if (!inputs.supervised) return emptyList()
        val launch = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val used = usageTracker.todayUsageByPackage()
        val open = packageManager.queryIntentActivities(launch, 0)
            .mapNotNull { it.activityInfo?.packageName }
            .distinct()
            .filter { it != except && it != context.packageName && it !in TRANSIENT_PACKAGES && decide(it) == null }
            .map { pkg ->
                val left = inputs.rulesByPackage[pkg]?.dailyLimitMinutes?.let { it - (used[pkg] ?: 0) }
                OpenApp(pkg, appLabelFor(pkg), StillOpen.line(left)) to (used[pkg] ?: 0)
            }
        return StillOpen.pick(open)
    }

    /** "Check pictures" closed the app a moment ago: it stays closed for a short while. */
    private fun pictureHold(packageName: String): BlockDecision? {
        // any() first: unit tests run without Android's clock.
        if (!PictureHolds.any()) return null
        val left = PictureHolds.remainingMs(packageName, SystemClock.elapsedRealtime())
        if (left <= 0) return null
        if (PictureHolds.forHiddenScreen(packageName)) {
            return BlockDecision(appLabelFor(packageName), HIDDEN_REASON, BlockAttemptReason.HIDDEN)
        }
        return BlockDecision(appLabelFor(packageName), pictureReason(left), BlockAttemptReason.PICTURE)
    }

    /**
     * Focus windows (Bedtime / School) block everything except essentials and the
     * apps the parent allowlisted for the active window. A parent approval (this
     * app, or a bedtime extension) [lifted] it temporarily.
     */
    private fun focusBlock(packageName: String, lifted: Boolean): BlockDecision? {
        val focusReason = activeFocusReason() ?: return null
        if (lifted || packageName in inputs.focusExempt || packageName in activeFocusAllowed()) return null
        val kind = when (variantFor(focusReason)) {
            // A quiet time is still told to the parents as bedtime, as it was before it had a page of its own.
            BlockVariant.BEDTIME, BlockVariant.QUIET -> BlockAttemptReason.BEDTIME
            BlockVariant.CLOSED_NOW -> BlockAttemptReason.BLOCKED
            else -> BlockAttemptReason.SCHOOL
        }
        return BlockDecision(appLabelFor(packageName), focusReason, kind)
    }

    /**
     * Install guard: a blocked app that was sideloaded stays closed. With "only
     * listed apps" that is just the ones installed since it came on, never the
     * apps the phone already had (InstallGuardLaunch).
     */
    private fun installGuardBlock(packageName: String): BlockDecision? {
        if (!installGuardKeepsClosed(packageName)) return null
        return BlockDecision(appLabelFor(packageName), INSTALL_GUARD_REASON, BlockAttemptReason.INSTALL_GUARD)
    }

    /** The app's own rule (hard block, daily limit, hours), or new-app review when it has none. */
    private fun ruleBlock(packageName: String, appAllowed: Boolean): BlockDecision? {
        val rule = inputs.rulesByPackage[packageName] ?: return newAppBlock(packageName, appAllowed)
        // A parent-approved unlock / more-time lets this app through its rule
        // (hard block or daily limit) until the grant expires.
        if (appAllowed) return null
        val usedMinutes = usageTracker.todayForegroundMinutes(packageName)
        val decision = RuleEvaluator.evaluate(
            rule,
            usedMinutes,
            Calendar.getInstance(TimeZone.getTimeZone(ChildZone.zone()))
                .apply { timeInMillis = TrustedClock.now() },
        )
        if (!decision.block) return null
        // The numbers the closed page says (the limit, today's hours) are added to the words only.
        val reason = reasonWithFacts(decision.reason, rule, ChildZone.now().dayOfWeek.value)
        return BlockDecision(rule.appLabel.ifBlank { packageName }, reason, decision.kind ?: BlockAttemptReason.BLOCKED)
    }

    /**
     * A new app awaiting review, while the parent chose to block new apps: blocked
     * until they decide (an approved ask lets it through meanwhile).
     */
    private fun newAppBlock(packageName: String, appAllowed: Boolean): BlockDecision? {
        if (packageName !in inputs.pendingPackages || !newAppsBlocked() || appAllowed) return null
        return BlockDecision(
            appLabelFor(packageName),
            "This new app is waiting for your parent to allow it.",
            BlockAttemptReason.REVIEW,
        )
    }

    /**
     * What covers [pkg]'s pop-up / split / PiP window: its normal block (same
     * wording and "Ask…" as BlockActivity), else the parent's "Block pop-up and
     * split-screen view" when it applies now, else (for a floating player, [pip])
     * the app's own "no floating player" rule. Null = may stay open.
     */
    fun coverFor(pkg: String, pip: Boolean): WindowGuard.Cover? =
        blockCover(pkg) ?: multiWindowCover(pkg) ?: if (pip) floatingCover(pkg) else null

    private fun blockCover(pkg: String): WindowGuard.Cover? {
        decide(pkg)?.let { d ->
            val reason = d.reason ?: "It's off-limits right now."
            val variant = variantFor(reason)
            return WindowGuard.Cover(
                pkg = pkg,
                title = blockTitle(variant, d.label, reason),
                message = blockMessage(variant, d.label, reason),
                reason = reason,
                label = d.label,
                kind = d.kind,
                dark = variant == BlockVariant.BEDTIME,
                askLabel = askLabelFor(variant)?.takeUnless { isPictureBlock(reason) },
                ask = askRequestFor(variant, pkg, d.label, reason)?.takeUnless { isPictureBlock(reason) },
            )
        }
        return null
    }

    private fun multiWindowCover(pkg: String): WindowGuard.Cover? {
        if (!multiWindowBlockedNow()) return null
        // Calls (and the essentials kept during focus windows) always stay usable,
        // and only real apps count, not system components without a launcher entry.
        if (pkg in inputs.focusExempt || pkg in CALL_PACKAGES || packageManager.getLaunchIntentForPackage(pkg) == null) return null
        return WindowGuard.Cover(
            pkg = pkg,
            title = str(R.string.kw_x_cant_open_here, appLabelFor(pkg)),
            message = str(R.string.kw_popup_and_split_screen_off),
            reason = "multi-window off",
            label = appLabelFor(pkg),
            kind = BlockAttemptReason.MULTI_WINDOW,
            dark = false,
            askLabel = null,
            ask = null,
        )
    }

    /** The app's floating player is switched off for it (by a parent, or on this phone). */
    private fun floatingCover(pkg: String): WindowGuard.Cover? {
        if (!inputs.supervised || inputs.rulesByPackage[pkg]?.noFloating != true || pkg in CALL_PACKAGES) return null
        return WindowGuard.Cover(
            pkg = pkg,
            title = str(R.string.kw_floating_player_is_off),
            message = str(R.string.kw_x_still_opens_full_screen, appLabelFor(pkg)),
            reason = "floating player off",
            label = appLabelFor(pkg),
            kind = BlockAttemptReason.MULTI_WINDOW,
            dark = false,
            askLabel = null,
            ask = null,
        )
    }

    /** Held-for-review apps are blocked, not supervised (parent's choice). */
    fun newAppsBlocked(): Boolean =
        ProtectionLocalStore.isBlockNewApps(context) && ProtectionLocalStore.isNewAppsBlocked(context)

    fun appLabelFor(packageName: String): String {
        inputs.rulesByPackage[packageName]?.appLabel?.takeIf { it.isNotBlank() }?.let { return it }
        return runCatching {
            packageManager.getApplicationInfo(packageName, 0).loadLabel(packageManager).toString()
        }.getOrDefault(packageName)
    }

    /** The parent's pop-up / split-screen block applies right now. */
    private fun multiWindowBlockedNow(): Boolean {
        if (!inputs.supervised) return false
        return when (inputs.multiWindowBlock) {
            MultiWindowBlock.OFF -> false
            MultiWindowBlock.ALWAYS -> true
            // A bedtime extension lifts it along with the rest of the focus window.
            MultiWindowBlock.FOCUS -> activeFocusReason() != null && inputs.grants.focusGrantUntil <= TrustedClock.now()
        }
    }

    /** Returns a child-facing reason when a focus window is active now, else null. */
    private fun activeFocusReason(): String? {
        val now = ChildZone.now()
        val minute = minuteOfDay(now.hour, now.minute)
        val iso = now.dayOfWeek.value // 1=Mon..7=Sun
        val focus = inputs.focus
        return when {
            // "Close apps" from a parent: on until the time they chose, whatever the day's schedule says.
            focus.closedAt(TrustedClock.now()) -> closedNowReason(focus.closedUntilMillis)
            focus.bedtime.activeAt(minute, iso) -> "Bedtime — time to wind down 😴"
            focus.school.activeAt(minute, iso) -> "School time — stay focused 📚"
            // Added on this phone; shown (and alerted) like bedtime.
            focus.schoolTimes.any { it.activeAt(minute, iso) } -> "School time — stay focused 📚"
            // The same quiet times as before; the reason also carries when this one ends, for the page's words.
            else -> focus.quietTimes.firstOrNull { it.activeAt(minute, iso) }?.let { quietReason(it.endMinute) }
        }
    }

    /** Packages the parent allowlisted for whichever focus window is active now. */
    private fun activeFocusAllowed(): Set<String> {
        val now = ChildZone.now()
        val minute = minuteOfDay(now.hour, now.minute)
        val iso = now.dayOfWeek.value
        val focus = inputs.focus
        val allowed = mutableSetOf<String>()
        // While a parent's "Close apps" is on, a bedtime or school allow-list opens nothing.
        if (focus.closedAt(TrustedClock.now())) return allowed
        if (focus.bedtime.activeAt(minute, iso)) allowed += focus.bedtime.allowedPackages
        if (focus.school.activeAt(minute, iso)) allowed += focus.school.allowedPackages
        return allowed
    }

    companion object {
        /** Overlays that aren't "the app in front" (shade, keyboards). */
        val TRANSIENT_PACKAGES = setOf(
            "com.android.systemui",
            "com.google.android.inputmethod.latin",
            "com.samsung.android.honeyboard",
            "com.touchtype.swiftkey",
        )

        /** Phone, dialer and emergency apps are never blocked for being in a pop-up. */
        private val CALL_PACKAGES = setOf(
            "com.android.phone",
            "com.android.dialer",
            "com.google.android.dialer",
            "com.samsung.android.dialer",
            "com.samsung.android.incallui",
            "com.android.server.telecom",
            "com.android.emergency",
            "com.google.android.apps.safetyhub",
            "com.samsung.android.emergency",
        )
    }
}
