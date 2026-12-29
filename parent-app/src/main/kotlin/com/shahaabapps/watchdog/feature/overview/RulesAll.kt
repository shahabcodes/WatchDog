package com.shahaabapps.watchdog.feature.overview

import com.shahaabapps.core.model.AlertSettings
import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.core.model.FocusWindow
import com.shahaabapps.core.model.InstallGuard
import com.shahaabapps.core.model.InstalledApp
import com.shahaabapps.core.model.ProtectionSettings
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.focus.ChildZones
import com.shahaabapps.watchdog.feature.focus.FocusKind
import com.shahaabapps.watchdog.feature.focus.shortClock

/*
 * Rules for every child at once ("Both", "Everyone"): what is the same for all
 * of them, what is not, and what one change becomes for each child. Nothing
 * here reads or saves; RulesAllViewModel does, child by child.
 */

/** Rules shows two children as "Both"; from three it is "Everyone" and "for all". */
internal const val BOTH = 2

/**
 * One child's saved settings, as Rules reads them for every child at once.
 * [focus] is null when the saved times cannot be opened on this phone.
 */
internal data class AllChild(
    val id: String,
    val name: String,
    val focus: FocusSettings?,
    val protection: ProtectionSettings,
    val alerts: AlertSettings,
    val guard: InstallGuard,
    val zones: ChildZones,
)

/** True when there is a value and every child has the same one. */
internal fun <T> sameForAll(values: List<T>): Boolean = values.isNotEmpty() && values.all { it == values.first() }

/** The value every child has, or null when they differ (or there is no child). */
internal fun <T : Any> sharedOrNull(values: List<T>): T? = values.firstOrNull()?.takeIf { sameForAll(values) }

/** A switch for every child stands on only when it is on for each of them. */
internal fun allOn(values: List<Boolean>): Boolean = values.isNotEmpty() && values.all { it }

/** What a Bedtime or School row says for every child at once. */
internal sealed interface WindowSummary {
    /** Every child has this window: the same hours and days, or all of them off. */
    data class Same(val window: FocusWindow) : WindowSummary

    /** Two children, both on, at different times: each name with when it starts ("Leo 9 PM, Emma 8 PM"). */
    data class Starts(val each: List<Pair<String, Int>>) : WindowSummary

    /** Not the same, and not said in a line. */
    object Mixed : WindowSummary

    /** A child's times cannot be opened on this phone: nothing is said about them, and nothing is saved. */
    data class Unread(val names: List<String>) : WindowSummary
}

/** Two windows a row would show the same way: both off, or on with the same hours and days. */
internal fun shownAlike(one: FocusWindow, other: FocusWindow): Boolean =
    (!one.enabled && !other.enabled) ||
        (one.enabled == other.enabled && one.startMinute == other.startMinute && one.endMinute == other.endMinute && one.days == other.days)

/**
 * What the row of one window says for [windows], each child's name with their
 * window (null when it could not be opened). Apps that stay open are not
 * compared: every phone has its own apps.
 */
internal fun windowSummary(windows: List<Pair<String, FocusWindow?>>, bedtime: Boolean): WindowSummary {
    val unread = windows.filter { it.second == null }.map { it.first }
    if (unread.isNotEmpty() || windows.isEmpty()) return WindowSummary.Unread(unread)
    val read = windows.map { (name, window) -> name to checkNotNull(window) }
    val first = read.first().second
    return when {
        read.all { shownAlike(it.second, first) } -> WindowSummary.Same(first)
        // Said in a line only when it is the start that differs: "Leo 9 PM, Emma 9 PM" would say nothing.
        bedtime && read.size == BOTH && read.all { it.second.enabled } && first.startMinute != read.last().second.startMinute ->
            WindowSummary.Starts(read.map { it.first to it.second.startMinute })
        else -> WindowSummary.Mixed
    }
}

/** "Not the same for both", or "for all" from three children. */
internal fun notTheSame(children: Int): String =
    str(if (children == BOTH) R.string.pr_not_the_same_for_both else R.string.pr_not_the_same_for_all)

/** "both children", or "all children" from three: who a page for every child is for. */
internal fun allChildrenWords(children: Int): String =
    str(if (children == BOTH) R.string.pr_both_children else R.string.pr_all_children)

/** The line under Bedtime or School for every child at once. */
internal fun windowWords(summary: WindowSummary, children: Int): String = when (summary) {
    is WindowSummary.Same ->
        if (summary.window.enabled) {
            str(R.string.pa_x_to_x, shortClock(summary.window.startMinute), shortClock(summary.window.endMinute))
        } else {
            str(R.string.p_off)
        }
    is WindowSummary.Starts -> summary.each
        .map { (name, start) -> str(R.string.pr_x_at_x, name, shortClock(start)) }
        .reduce { said, next -> str(R.string.px_x_comma_x, said, next) }
    WindowSummary.Mixed -> notTheSame(children)
    is WindowSummary.Unread -> str(R.string.pr_x_times_cant_be_opened_here, joinNames(summary.names))
}

/** "Leo", "Leo and Emma", "Leo, Emma and Sam". */
internal fun joinNames(names: List<String>): String = when (names.size) {
    0 -> ""
    1 -> names.first()
    else -> str(
        R.string.pr_x_and_x,
        names.dropLast(1).reduce { said, next -> str(R.string.px_x_comma_x, said, next) },
        names.last(),
    )
}

/**
 * The window to save for one child after the page for every child was edited:
 * the hours, days and switch as [edited], and the child's [own] apps with only
 * the taps made on the page ([shown] is what the page started from). An app that
 * was not tapped stays as that child has it.
 */
internal fun windowFor(own: FocusWindow, shown: FocusWindow, edited: FocusWindow): FocusWindow {
    val opened = edited.allowedPackages - shown.allowedPackages
    val closed = shown.allowedPackages - edited.allowedPackages
    return edited.copy(allowedPackages = own.allowedPackages - closed + opened)
}

/** [own] with the one window [kind] names replaced as [windowFor] says; everything else of the child stays. */
internal fun focusFor(own: FocusSettings, kind: FocusKind, shown: FocusWindow, edited: FocusWindow): FocusSettings =
    if (kind == FocusKind.Bedtime) {
        own.copy(bedtime = windowFor(own.bedtime, shown, edited))
    } else {
        own.copy(school = windowFor(own.school, shown, edited))
    }

/** The alert switches for every child: one is on only when it is on for each of them. */
internal fun alertsOfAll(each: List<AlertSettings>): AlertSettings = AlertSettings(
    protectionOff = allOn(each.map { it.protectionOff }),
    clockChanged = allOn(each.map { it.clockChanged }),
    fakeGps = allOn(each.map { it.fakeGps }),
    travel = allOn(each.map { it.travel }),
    noCheckIn = allOn(each.map { it.noCheckIn }),
    blockedApps = allOn(each.map { it.blockedApps }),
)

/** [own] with only the switches that were turned between [shown] and [edited]; the others stay as the child has them. */
internal fun alertsFor(own: AlertSettings, shown: AlertSettings, edited: AlertSettings): AlertSettings = own.copy(
    protectionOff = if (shown.protectionOff != edited.protectionOff) edited.protectionOff else own.protectionOff,
    clockChanged = if (shown.clockChanged != edited.clockChanged) edited.clockChanged else own.clockChanged,
    fakeGps = if (shown.fakeGps != edited.fakeGps) edited.fakeGps else own.fakeGps,
    travel = if (shown.travel != edited.travel) edited.travel else own.travel,
    noCheckIn = if (shown.noCheckIn != edited.noCheckIn) edited.noCheckIn else own.noCheckIn,
    blockedApps = if (shown.blockedApps != edited.blockedApps) edited.blockedApps else own.blockedApps,
)

/**
 * The downloaded-files policy shown for every child: a switch is on only when it
 * is on for each, and an app is picked only when it is picked for each.
 */
internal fun guardOfAll(each: List<InstallGuard>): InstallGuard {
    val first = each.firstOrNull() ?: return InstallGuard()
    return InstallGuard(
        enabled = allOn(each.map { it.enabled }),
        allowlist = allOn(each.map { it.allowlist }),
        packages = first.packages.filter { pkg -> each.all { pkg in it.packages } },
    )
}

/** [guard] with [pkg] picked or not, as the page for one child does it. */
internal fun guardToggled(guard: InstallGuard, pkg: String, on: Boolean): InstallGuard {
    val picked = guard.packages.toMutableList()
    if (on) {
        if (pkg !in picked) picked.add(pkg)
    } else {
        picked.remove(pkg)
    }
    return guard.copy(packages = picked)
}

/** Every child's apps in one list, an app once however many phones have it, by name. */
internal fun unionApps(each: List<List<InstalledApp>>): List<InstalledApp> =
    each.flatten().distinctBy { it.packageName }.sortedBy { it.label.lowercase() }

/** The time zones shown for every child: a zone only when each child has the same one. */
internal fun zonesOfAll(each: List<ChildZones>): ChildZones = ChildZones(
    home = sharedOrNull(each.map { it.home }).orEmpty(),
    phone = sharedOrNull(each.map { it.phone }).orEmpty(),
)

/** How one change went, child by child: whose was saved and whose was not. */
internal data class AllOutcome(val saved: List<String>, val failed: List<String>) {
    /** True when a child's change was not saved. */
    val partial: Boolean get() = failed.isNotEmpty()
}

/** "Saved for Leo. Not saved for Emma.", or only the second when nothing was saved. */
internal fun outcomeWords(outcome: AllOutcome): String {
    val notSaved = str(R.string.pr_not_saved_for_x, joinNames(outcome.failed))
    return if (outcome.saved.isEmpty()) notSaved else str(R.string.pr_saved_for_x_then_x, joinNames(outcome.saved), notSaved)
}

/**
 * The switch of a Bedtime or School row for every child: on only when it is on
 * for each of them, and null (no switch) when a child's times could not be opened.
 */
internal fun windowSwitch(summary: WindowSummary, windows: List<FocusWindow?>): Boolean? =
    if (summary is WindowSummary.Unread) null else allOn(windows.map { it?.enabled == true })

/**
 * The day to draw at the top of Rules for every child: only when bedtime and
 * school are each the same for all of them. Otherwise null: no one day would be true.
 */
internal fun stripOfAll(bedtime: WindowSummary, school: WindowSummary): FocusSettings? =
    if (bedtime is WindowSummary.Same && school is WindowSummary.Same) {
        FocusSettings(bedtime = bedtime.window, school = school.window)
    } else {
        null
    }

/** Whether a PIN has to be typed before "Needs a PIN to remove" can go on for every child: one of them has none. */
internal fun pinNeededFirst(each: List<ProtectionSettings>): Boolean = each.any { !it.hasPin }
