package com.shahaabapps.shield.feature.rules

import com.shahaabapps.core.model.AlertSettings
import com.shahaabapps.core.model.AppRule
import com.shahaabapps.core.model.ChildLock
import com.shahaabapps.core.model.ChildLocks
import com.shahaabapps.core.model.Geofence
import com.shahaabapps.core.model.InstallGuard
import com.shahaabapps.core.model.MultiWindowBlock
import com.shahaabapps.core.model.ProtectionSettings
import com.shahaabapps.core.model.TimeWindow
import com.shahaabapps.core.model.TrackingMode
import com.shahaabapps.core.ui.text.AppText
import com.shahaabapps.core.ui.text.LockWords
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.DAYS_PER_WEEK
import com.shahaabapps.shield.R
import com.shahaabapps.shield.feature.kid.MyApp
import com.shahaabapps.shield.feature.kid.MyAppsState
import com.shahaabapps.shield.feature.kid.longDur
import com.shahaabapps.shield.feature.kid.shortClock

// What each row of "All my rules" says, in one plain sentence. Words only: nothing here changes a rule.

/** One app on "All my rules" and every rule on it. */
internal class AppRuleRow(val app: MyApp, val text: String)

/**
 * Every app that has a rule, once, by name. [apps] says which apps those are (the same lists
 * "My apps" has); [rules] has each one's rule, the child's own parts included. An app with no
 * rule of its own yet (a new one, waiting for a parent) keeps the line it already has.
 */
internal fun appRuleRows(apps: MyAppsState, rules: Map<String, AppRule>, locks: List<ChildLock>): List<AppRuleRow> {
    val mine = locks.filter { ChildLocks.onAppPage(it) }.map { it.packageName }.toSet()
    return (apps.blocked + apps.restricted + apps.supervised).groupBy { it.packageName }.values.map { same ->
        val app = same.first()
        val said = rules[app.packageName]?.let(::appRuleText).orEmpty().ifBlank { listText(same.map { it.detail }.distinct()) }
        AppRuleRow(app, if (app.packageName in mine) str(R.string.kt_x_you_added_part, said) else said)
    }.sortedBy { it.app.label.lowercase() }
}

/** An app's whole rule: "Closed", or "1 h a day, open 4 PM to 8 PM, no floating video". */
internal fun appRuleText(rule: AppRule): String {
    if (rule.blocked) return str(R.string.k_closed)
    val parts = buildList {
        if (rule.watched) add(str(R.string.kt_screenshots_x, LockWords.watch(rule.watchEverySeconds)))
        rule.dailyLimitMinutes?.let { add(str(R.string.kt_x_a_day, longDur(it))) }
        if (rule.schedule.isNotEmpty()) {
            add(str(if (rule.scheduleBlocks) R.string.kt_closed_x else R.string.kt_open_x, windowsText(rule.schedule)))
        }
        // Each of these is a limit of its own: the app opens only when all of them let it.
        rule.lockedAllowedHours.forEach { add(str(R.string.kt_open_x, windowText(it))) }
        if (rule.lockedHours.isNotEmpty()) add(str(R.string.kt_closed_x, windowsText(rule.lockedHours)))
        if (rule.checkPictures) add(str(R.string.kt_pictures_checked))
        if (rule.noFloating) add(str(R.string.kt_no_floating_video))
        if (rule.closeWhenHidden) add(str(R.string.kt_no_private_tabs))
    }
    return capitalised(listText(parts))
}

private fun capitalised(text: String): String = text.replaceFirstChar { it.titlecase(AppText.locale()) }

private fun windowsText(windows: List<TimeWindow>): String = listText(windows.map(::windowText))

/** "4 PM to 8 PM", with the days when it is not every day. */
internal fun windowText(w: TimeWindow): String {
    val from = shortClock(w.startMinuteOfDay)
    val to = shortClock(w.endMinuteOfDay)
    return if (w.daysOfWeek.size == DAYS_PER_WEEK) {
        str(R.string.kt_x_to_x, from, to)
    } else {
        str(R.string.kv_x_to_x_days, from, to, daysLabel(w.daysOfWeek).lowercase(AppText.locale()))
    }
}

internal fun newAppsText(p: ProtectionSettings): String = str(
    when (newAppsChoice(p)) {
        0 -> R.string.kx_newly_installed_apps_stay_blocked
        1 -> R.string.kx_they_work_with_a_screenshot_every_minute
        else -> R.string.kx_they_work_with_no_review
    },
)

/** Which apps may come from outside the Play Store, with the ones a rule names. */
internal fun installsText(guard: InstallGuard, label: (String) -> String): String {
    val named = listText(guard.packages.map(label).sortedBy { it.lowercase() })
    return when {
        !guard.enabled -> str(R.string.kt_allowed)
        guard.allowlist && named.isEmpty() -> str(R.string.kt_only_from_the_play_store)
        guard.allowlist -> str(R.string.kt_only_these_x, named)
        named.isEmpty() -> str(R.string.kt_checked_none_stopped)
        else -> str(R.string.kt_all_but_these_x, named)
    }
}

internal fun popupsText(block: MultiWindowBlock): String = str(
    when (block) {
        MultiWindowBlock.OFF -> R.string.kt_allowed
        MultiWindowBlock.FOCUS -> R.string.kt_closed_at_rest_times
        MultiWindowBlock.ALWAYS -> R.string.kt_always_closed_calls_work
    },
)

/** Each place and when the parent is told about it, one to a line. */
internal fun placesText(places: List<Geofence>): String =
    if (places.isEmpty()) {
        str(R.string.kx_your_parent_hasnt_saved_any_places)
    } else {
        places.joinToString("\n") {
            str(R.string.kx_x_colon_x, it.name.ifBlank { str(R.string.kx_place) }, placeDetail(it.active, it.trigger))
        }
    }

/** What the parent is told about, and under it what they are not. */
internal fun alertsText(a: AlertSettings): String {
    val all = listOf(
        a.protectionOff to R.string.kt_alert_switched_off,
        a.clockChanged to R.string.kt_alert_clock,
        a.fakeGps to R.string.kt_alert_fake_location,
        a.travel to R.string.kt_alert_time_zone,
        a.noCheckIn to R.string.kt_alert_goes_quiet,
        a.blockedApps to R.string.kt_alert_closed_app,
    )
    val (on, off) = all.partition { it.first }
    val told = if (on.isEmpty()) str(R.string.kt_nothing_right_now) else capitalised(listText(on.map { str(it.second) }))
    return if (off.isEmpty()) told else told + "\n" + str(R.string.kt_not_told_when_x, listText(off.map { str(it.second) }))
}

/** That the parent sees where the phone is, and how closely. */
internal fun locationText(mode: TrackingMode): String {
    val (name, detail) = when (mode) {
        TrackingMode.SAVER -> R.string.kx_saver to R.string.kx_lowest_battery_use
        TrackingMode.ADAPTIVE -> R.string.kx_balanced to R.string.kx_precise_while_moving
        TrackingMode.HIGH -> R.string.kx_high to R.string.kx_most_precise_everywhere
    }
    return str(R.string.kt_location_x_x, str(name), str(detail))
}
