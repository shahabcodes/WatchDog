package com.shahaabapps.watchdog.feature.usage

import com.shahaabapps.core.model.AppRule
import com.shahaabapps.core.model.InstalledApp
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R

// What the Apps tab and an app's rule page show, worked out from what has loaded
// so far (no Android, so it can be unit tested).

enum class AppSort(val label: String) {
    USED(str(R.string.px_time_used_today)),
    NAME(str(R.string.p_name)),
    INSTALLED(str(R.string.px_newest_first)),
}

/** Which apps the list shows. */
enum class AppFilter(val label: String) {
    ALL(str(R.string.p_all)),
    /** A daily limit or set times (not blocked outright). */
    RESTRICTED(str(R.string.p_with_limits)),
    SUPERVISED(str(R.string.p_with_screenshots)),
    BLOCKED(str(R.string.p_closed)),
}

/**
 * One app row: the app, today's usage minutes, and its rule (if any). [newApp]: just
 * installed and awaiting review, so Shield blocks it ([newAppsBlocked]) or
 * supervises it until the parent decides.
 */
data class AppRow(
    val app: InstalledApp,
    val minutes: Int,
    val rule: AppRule?,
    val newApp: Boolean = false,
    val newAppsBlocked: Boolean = false,
    /** Today's usage has arrived; until then [minutes] is 0 and shown as "–", not "Not used". */
    val usageKnown: Boolean = true,
) {
    /** Awaiting review with no rule of its own yet. */
    val reviewing: Boolean get() = rule == null && newApp
    val blocked: Boolean get() = rule?.blocked == true || (reviewing && newAppsBlocked)
    val supervised: Boolean get() = !blocked && (rule?.watched == true || reviewing)
    /** Today's time a day is used up (only once today's use is known). */
    val timeIsUp: Boolean get() = !blocked && usageKnown && rule?.dailyLimitMinutes?.let { minutes >= it } == true
    /** A daily limit or allowed / blocked hours (not blocked outright). */
    val restricted: Boolean get() = !blocked && rule != null &&
        (rule.dailyLimitMinutes != null || rule.schedule.isNotEmpty() || rule.hasPhoneHours)
}

data class UsageUiState(
    /** The app list hasn't arrived yet (the rest fills in as it comes). */
    val loading: Boolean = true,
    /** Today's usage hasn't arrived yet: no total to show (it was a made-up "0m"). */
    val usageLoading: Boolean = true,
    /**
     * The rules (with the phone's own restrictions and the apps awaiting review)
     * haven't all arrived: no row has a rule yet, which doesn't mean "no rule".
     */
    val rulesLoading: Boolean = true,
    val totalMinutes: Int = 0,
    val query: String = "",
    val sort: AppSort = AppSort.USED,
    val filter: AppFilter = AppFilter.ALL,
    val rows: List<AppRow> = emptyList(),
    /** Every app used today, the most used first, whatever the list is searched or filtered to. */
    val usedToday: List<AppRow> = emptyList(),
    /** How many apps are watched, and their screenshots on this phone from today. */
    val watchedApps: Int = 0,
    val watchShotsToday: Int = 0,
) {
    /**
     * The list can't be shown yet: no apps, or a filter that needs the rules while
     * they're still loading (an empty "Blocked" list then would be a guess).
     */
    val listLoading: Boolean get() = loading || (rulesLoading && filter != AppFilter.ALL)
}

/**
 * Everything the tab reads, each part null until it has really arrived (never an
 * empty stand-in: "not loaded" and "none" must not look alike).
 */
internal data class AppsData(
    val usage: Map<String, Int>? = null,
    val apps: List<InstalledApp>? = null,
    /** The parent's rules with the phones' own restrictions switched on in them. */
    val rules: List<AppRule>? = null,
    /** Packages awaiting the parent's review. */
    val pending: Set<String>? = null,
    /** New apps are held blocked (not supervised) until reviewed. */
    val newAppsBlocked: Boolean? = null,
) {
    /** All of what decides an app's rule is here. */
    val rulesLoaded: Boolean get() = rules != null && pending != null && newAppsBlocked != null

    fun ruleOf(packageName: String): AppRule? = rules?.firstOrNull { it.packageName == packageName }
}

/** How the parent has the list set. */
internal data class ListChoice(
    val query: String = "",
    val filter: AppFilter = AppFilter.ALL,
    val sort: AppSort = AppSort.USED,
)

/** The Apps tab from what has loaded so far. */
internal fun usageUiState(data: AppsData, choice: ListChoice, shotsToday: Int): UsageUiState {
    val apps = data.apps ?: return UsageUiState(query = choice.query, sort = choice.sort, filter = choice.filter)
    val usage = data.usage.orEmpty()
    val rulesLoaded = data.rulesLoaded
    val allRows = apps.map { app ->
        AppRow(
            app = app,
            minutes = usage[app.packageName] ?: 0,
            rule = if (rulesLoaded) data.ruleOf(app.packageName) else null,
            newApp = rulesLoaded && app.packageName in data.pending.orEmpty(),
            newAppsBlocked = rulesLoaded && data.newAppsBlocked == true,
            usageKnown = data.usage != null,
        )
    }
    return UsageUiState(
        loading = false,
        usageLoading = data.usage == null,
        rulesLoading = !rulesLoaded,
        totalMinutes = apps.sumOf { usage[it.packageName] ?: 0 },
        query = choice.query,
        sort = choice.sort,
        filter = choice.filter,
        rows = allRows.chosen(choice),
        usedToday = allRows.filter { it.minutes > 0 }.sortedByDescending { it.minutes },
        watchedApps = allRows.count { it.supervised },
        watchShotsToday = shotsToday,
    )
}

private fun List<AppRow>.chosen(choice: ListChoice): List<AppRow> {
    val filtered = when (choice.filter) {
        AppFilter.ALL -> this
        AppFilter.RESTRICTED -> filter { it.restricted }
        AppFilter.BLOCKED -> filter { it.blocked }
        AppFilter.SUPERVISED -> filter { it.supervised }
    }
    val found = if (choice.query.isBlank()) filtered else filtered.filter { it.app.label.contains(choice.query, ignoreCase = true) }
    // An app that waits for the parent comes first in every order.
    val waiting = compareByDescending<AppRow> { it.reviewing }
    return found.sortedWith(
        when (choice.sort) {
            AppSort.USED -> waiting.thenByDescending { it.minutes }.thenBy { it.app.label.lowercase() }
            AppSort.NAME -> waiting.thenBy { it.app.label.lowercase() }
            AppSort.INSTALLED -> waiting.thenByDescending { it.app.installedAtMillis }
        },
    )
}

/** One app's rule page: still loading, or everything it needs to show and change the rule. */
internal sealed interface RulePageState {
    /** The rules haven't all arrived: nothing to change yet. [app] is shown once the app list has. */
    data class Loading(val app: InstalledApp? = null) : RulePageState

    /** The app isn't on the phone (any more): the page closes. */
    data object Missing : RulePageState

    data class Ready(
        val app: InstalledApp,
        /** The saved rule, with the phone's own restrictions switched on in it. */
        val rule: AppRule?,
        /** Today's use, or null while it hasn't arrived. */
        val minutesToday: Int?,
        /** Awaiting the parent's review: the next save is their decision. */
        val newApp: Boolean,
        val newAppsBlocked: Boolean,
    ) : RulePageState {
        /** Awaiting review with no rule of its own yet: supervised (or blocked) until one is saved. */
        val reviewing: Boolean get() = rule == null && newApp

        /** The page as it opens: what a change is compared with. */
        val start: RuleDraft get() = RuleDraft.of(rule, reviewing, reviewing && newAppsBlocked)
    }
}

/**
 * The page for [packageName] (null: no page open). It is [RulePageState.Ready]
 * only once the rules, the phone's own restrictions and the apps awaiting review
 * have all really loaded, so its controls never start from made-up defaults.
 */
internal fun rulePageState(packageName: String?, data: AppsData): RulePageState? {
    if (packageName == null) return null
    val apps = data.apps ?: return RulePageState.Loading()
    val app = apps.firstOrNull { it.packageName == packageName } ?: return RulePageState.Missing
    if (!data.rulesLoaded) return RulePageState.Loading(app)
    return RulePageState.Ready(
        app = app,
        rule = data.ruleOf(packageName),
        minutesToday = data.usage?.let { it[packageName] ?: 0 },
        newApp = packageName in data.pending.orEmpty(),
        newAppsBlocked = data.newAppsBlocked == true,
    )
}

/** The child added set hours to this app in Shield; they run beside the parent's own. */
internal val AppRule.hasPhoneHours: Boolean get() = lockedHours.isNotEmpty() || lockedAllowedHours.isNotEmpty()
