package com.shahaabapps.watchdog.feature.usage

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.OkRoundButton
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.LockWords
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.guide.FeatureGuides
import com.shahaabapps.watchdog.feature.guide.ShowMeHowButton
import com.shahaabapps.watchdog.feature.kids.ChildChoice
import com.shahaabapps.watchdog.feature.kids.DeviceSwitch
import com.shahaabapps.watchdog.feature.kids.WhichChildRow
import com.shahaabapps.watchdog.ui.PawLoading
import com.shahaabapps.watchdog.ui.shell.LocalBottomBarInset
import com.shahaabapps.watchdog.ui.shell.pageWash
import kotlinx.coroutines.flow.drop

/** What the app list can do. */
internal class AppsListActions(
    val onBack: () -> Unit,
    val onQuery: (String) -> Unit,
    val onFilter: (AppFilter) -> Unit,
    val onSort: (AppSort) -> Unit,
    /** Opens that app's rule page. */
    val onOpenApp: (packageName: String) -> Unit,
    val onOpenWatched: () -> Unit,
    /** The row's switch: open the app, or close it all day. */
    val onSetOpen: (row: AppRow, open: Boolean) -> Unit = { _, _ -> },
    /** The family, for the row that picks whose apps these are. */
    val children: List<ChildChoice> = emptyList(),
    val selectedChildId: String = "",
    val onSelectChild: (String) -> Unit = {},
)

/**
 * The child's apps, all on one page that scrolls: whose they are, today's total, search, filter and
 * sort, then a row per app.
 */
@Composable
internal fun AppsList(
    state: UsageUiState,
    child: ChildLabel?,
    embedded: Boolean,
    allowedUntil: Map<String, Long>,
    listState: LazyListState,
    actions: AppsListActions,
) {
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.colors.groupedBackground)
            .pageWash(AppTheme.colors.wash)
            .statusBarsPadding(),
        contentPadding = PaddingValues(bottom = Spacing.lg + LocalBottomBarInset.current),
    ) {
        item(key = "header") { AppsHeader(state, child, embedded, actions) }
        item(key = SEARCH_KEY) { AppsSearch(state, child, actions) }
        item(key = "filters") { AppsFilters(state, actions) }
        when {
            state.loading -> item(key = "wait") { PawLoading(str(R.string.p_loading_apps), Modifier.padding(top = Spacing.xl)) }
            // "Blocked" (or another filter) before the rules are here: not "No blocked apps".
            state.listLoading -> item(key = "wait") { PawLoading(str(R.string.p_loading_rules), Modifier.padding(top = Spacing.xl)) }
            else -> {
                appRows(state, allowedUntil, actions)
                item(key = "hint") {
                    Text(
                        str(R.string.px_switch_an_app_off_to_close_it),
                        style = OkType.small.copy(fontSize = 14.5.sp, fontWeight = FontWeight.Normal),
                        color = AppTheme.colors.secondaryLabel,
                        modifier = Modifier.padding(horizontal = Spacing.lg).padding(top = Spacing.md),
                    )
                }
            }
        }
    }
}

private const val SEARCH_KEY = "search"

/** Where the search box is in the list, right under the header. */
private const val SEARCH_INDEX = 1

@Composable
private fun AppsHeader(state: UsageUiState, child: ChildLabel?, embedded: Boolean, actions: AppsListActions) {
    Column(
        verticalArrangement = Arrangement.spacedBy(PAGE_GAP),
        modifier = Modifier.padding(start = Spacing.lg, end = Spacing.lg, top = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 50.dp)) {
            if (!embedded) {
                OkRoundButton(OkIcons.Back, str(R.string.p_back), actions.onBack, Modifier.padding(end = Spacing.md))
            }
            // Rules are per child: the title says whose apps these are to a screen reader,
            // the row under it to the eye.
            Text(
                str(R.string.p_apps),
                style = OkType.pageTitle,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f).semantics {
                    heading()
                    contentDescription = child?.let { str(R.string.pa_x_s_apps, it.name) } ?: str(R.string.p_apps)
                },
            )
            ShowMeHowButton(FeatureGuides.APPS)
        }
        WhichChildRow(actions.children, actions.selectedChildId, actions.onSelectChild)
        DeviceSwitch()
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (state.usageLoading) "–" else LockWords.minutes(state.totalMinutes),
                style = OkType.bigNumber.copy(fontSize = 38.sp, lineHeight = 40.sp, fontWeight = OkWeight.Title),
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.tourTarget("activity.total").semantics {
                    if (!state.usageLoading) contentDescription = str(R.string.p_screen_time_today_x, formatDuration(state.totalMinutes))
                },
            )
            Text(
                str(R.string.pz_today_small),
                style = OkType.body.copy(fontSize = 15.sp),
                color = AppTheme.colors.secondaryLabel,
                modifier = Modifier.padding(start = 9.dp, top = 12.dp).weight(1f),
            )
            SortMenu(sort = state.sort, onSort = actions.onSort, modifier = Modifier.tourTarget("activity.sort"))
        }
        UsageBar(state.usedToday)
    }
}

/** Between the parts of the page. */
private val PAGE_GAP = 16.dp

/** The least part of the day's bar a slice takes, so an app used for a minute still shows. */
private const val LEAST_SLICE = 0.02f

/** Today's screen time as one bar, a slice for each app used in that app's own colour, the most used first. */
@Composable
private fun UsageBar(used: List<AppRow>) {
    val slices = usageSlices(used.map { it.minutes })
    if (slices.isEmpty()) return
    val least = slices.sum() * LEAST_SLICE
    val grey = AppTheme.colors.separator
    Row(Modifier.fillMaxWidth().height(20.dp).clip(RoundedCornerShape(8.dp)).clearAndSetSemantics { }) {
        slices.forEachIndexed { i, share ->
            // The last of a full bar is every other app together: no one app's colour.
            val rest = i == MAX_SLICES - 1 && used.size > MAX_SLICES
            val own by appColourState(used[i].app.icon)
            val colour = if (rest) grey else own ?: grey
            Box(Modifier.weight(maxOf(share.toFloat(), least)).fillMaxHeight().background(colour))
        }
    }
}

@Composable
private fun AppsSearch(state: UsageUiState, child: ChildLabel?, actions: AppsListActions) {
    SearchField(
        value = state.query,
        onValueChange = actions.onQuery,
        placeholder = child?.let { str(R.string.p_search_x_apps, it.name) } ?: str(R.string.p_search_apps),
        modifier = Modifier.padding(horizontal = Spacing.lg).padding(top = PAGE_GAP).tourTarget("activity.search"),
    )
}

/** Which apps the list shows; under it, only while the rules are still loading, that they are. */
@Composable
private fun AppsFilters(state: UsageUiState, actions: AppsListActions) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(top = 14.dp, bottom = 14.dp)) {
        // Scrolls edge to edge, padded inside (contentPadding), so the last
        // chip keeps the margin at the end instead of touching the screen edge.
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = Spacing.lg, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            items(AppFilter.entries, key = { it.name }) { f ->
                RuleChip(selected = state.filter == f, onClick = { actions.onFilter(f) }, label = f.label)
            }
        }
        // Only while something is still loading: the list never looks finished before it is.
        if (!state.listLoading && state.rulesLoading) {
            Text(
                appCountLabel(state.listLoading, state.rows.size, state.rulesLoading),
                style = OkType.small,
                color = AppTheme.colors.secondaryLabel,
                modifier = Modifier.padding(horizontal = Spacing.lg),
            )
        }
    }
}

/** The way to every screenshot, while any app has them, then a row per app (or why there is none). */
private fun LazyListScope.appRows(state: UsageUiState, allowedUntil: Map<String, Long>, actions: AppsListActions) {
    if (state.rows.isEmpty()) {
        item(key = "empty") {
            EmptyApps(
                filter = state.filter,
                query = state.query,
                onShowAll = { actions.onFilter(AppFilter.ALL); actions.onQuery("") },
                modifier = Modifier.padding(horizontal = Spacing.lg),
            )
        }
        return
    }
    if (state.watchedApps > 0) {
        item(key = "watched") {
            WatchedCard(
                apps = state.watchedApps,
                shotsToday = state.watchShotsToday,
                onClick = actions.onOpenWatched,
                modifier = Modifier.padding(horizontal = Spacing.lg).padding(bottom = Spacing.sm),
            )
        }
    }
    items(state.rows, key = { "app/" + it.app.packageName }) { row ->
        val side = Modifier.padding(horizontal = Spacing.lg)
        AppCard(
            modifier = if (row === state.rows.first()) side.tourTarget("activity.app") else side,
            row = row,
            // The rows share one white card: only its first and last corners are round.
            first = row === state.rows.first(),
            last = row === state.rows.last(),
            allowedUntilMillis = allowedUntil[row.app.packageName] ?: 0L,
            showInstalled = state.sort == AppSort.INSTALLED,
            // The rules are still on their way: a switch would show "open" for an app that may be blocked.
            switchReady = !state.rulesLoading,
            onClick = { actions.onOpenApp(row.app.packageName) },
            onSetOpen = { open -> actions.onSetOpen(row, open) },
        )
    }
}

/**
 * The list's scroll state. The header is the list's first item, so the list stays at its top while
 * the rows under it settle into their order. When the parent changes the sort, the filter or the
 * search from further down, the list goes back up to the search box; at the top it does not move.
 * Held by the screen, so it also keeps its place while an app's rule page is open.
 */
@Composable
internal fun rememberListKeptAtTop(state: UsageUiState): LazyListState {
    val listState = rememberLazyListState()
    val choice by rememberUpdatedState(ListChoice(state.query, state.filter, state.sort))
    LaunchedEffect(listState) {
        // Only a change made here: coming back to the page finds it where it was left.
        snapshotFlow { choice }.drop(1).collect {
            if (listState.firstVisibleItemIndex > SEARCH_INDEX) listState.scrollToItem(SEARCH_INDEX)
        }
    }
    return listState
}
