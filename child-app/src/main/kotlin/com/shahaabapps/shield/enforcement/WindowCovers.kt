package com.shahaabapps.shield.enforcement

import com.shahaabapps.core.model.BlockAttemptReason
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.R
import com.shahaabapps.shield.enforcement.WindowGuard.Cover

// What a covered pop-up / split / floating window says. Nothing here decides whether a window is
// covered: BlockDecider does, and it asks for a closed app's cover first.

/**
 * Why a window is covered although its app is open: only the small window is not allowed.
 * A cover carries one of these only when it was built by [windowRuleCover].
 */
internal enum class WindowRule {
    /** The parent's "Block pop-up and split-screen view". */
    SMALL_WINDOW,

    /** The app's floating player is switched off. */
    FLOATING,
}

/**
 * The cover of an app that is closed right now ([decision] is BlockDecider's): the same words and
 * "Ask…" as the closed page. It never carries a [WindowRule], so it never offers "Open … full screen".
 */
internal fun closedAppCover(pkg: String, decision: BlockDecision): Cover {
    val reason = decision.reason ?: "It's off-limits right now."
    val variant = variantFor(reason)
    return Cover(
        pkg = pkg,
        title = blockTitle(variant, decision.label, reason),
        message = blockMessage(variant, decision.label, reason),
        reason = reason,
        label = decision.label,
        kind = decision.kind,
        dark = variant == BlockVariant.BEDTIME,
        askLabel = askLabelFor(variant, reason)?.takeUnless { isPictureBlock(reason) },
        ask = askRequestFor(variant, pkg, decision.label, reason)?.takeUnless { isPictureBlock(reason) },
        windowRule = null,
    )
}

/**
 * The cover of a small window whose app is open: "No small windows for YouTube" / "YouTube can't float".
 * Only words: the window is covered and closed like any other. [restTimesOnly]: the parent switched
 * small windows off for rest times, not for always.
 */
internal fun windowRuleCover(rule: WindowRule, pkg: String, label: String, restTimesOnly: Boolean = false): Cover {
    val floating = rule == WindowRule.FLOATING
    val message = when {
        floating -> str(R.string.kc4_small_video_is_off)
        restTimesOnly -> str(R.string.kc4_small_windows_off_at_rest_times)
        else -> str(R.string.kw_popup_and_split_screen_off)
    }
    return Cover(
        pkg = pkg,
        title = if (floating) str(R.string.kc4_x_cant_float, label) else str(R.string.kc4_no_small_windows_for_x, label),
        message = message,
        reason = if (floating) "floating player off" else "multi-window off",
        label = label,
        kind = BlockAttemptReason.MULTI_WINDOW,
        dark = false,
        askLabel = null,
        ask = null,
        windowRule = rule,
    )
}
