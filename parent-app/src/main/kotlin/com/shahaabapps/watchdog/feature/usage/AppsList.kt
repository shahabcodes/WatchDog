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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.ChildColor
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

/** The child's apps: whose they are, today's total, search / filter / sort, then a row per app. */
@Composable
internal fun AppsList(
    state: UsageUiState,
    child: ChildLabel?,
    embedded: Boolean,
    allowedUntil: Map<String, Long>,
    listState: LazyListState,
    actions: AppsListActions,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.colors.groupedBackground)
            .statusBarsPadding(),
    ) {
        AppsHeader(state, child, embedded, actions)
        AppsControls(state, child, actions)
        when {
            state.loading -> PawLoading(label = str(R.string.p_loading_apps), modifier = Modifier.padding(top = Spacing.xl))
            // "Blocked" (or another filter) before the rules are here: not "No blocked apps".
            state.listLoading -> PawLoading(label = str(R.string.p_loading_rules), modifier = Modifier.padding(top = Spacing.xl))
            state.rows.isEmpty() -> EmptyApps(
                filter = state.filter,
                query = state.query,
                onShowAll = { actions.onFilter(AppFilter.ALL); actions.onQuery("") },
            )
            else -> AppRows(state, allowedUntil, listState, actions)
        }
    }
}

@Composable
private fun AppsHeader(state: UsageUiState, child: ChildLabel?, embedded: Boolean, actions: AppsListActions) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.padding(start = Spacing.lg, end = Spacing.lg, top = Spacing.sm, bottom = Spacing.md),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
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
                if (state.usageLoading) "–" else formatDuration(state.totalMinutes),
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
        // Whole list only: with a search or a filter on, the bar would be a part passed off as the day.
        if (state.filter == AppFilter.ALL && state.query.isBlank()) UsageBar(state.rows.map { it.minutes })
    }
}

/** Today's screen time as one bar, a slice for each app used, the most used first. */
@Composable
private fun UsageBar(minutes: List<Int>) {
    val slices = usageSlices(minutes)
    if (slices.isEmpty()) return
    val dark = AppTheme.colors.dark
    Row(Modifier.fillMaxWidth().height(20.dp).clip(RoundedCornerShape(8.dp)).clearAndSetSemantics { }) {
        slices.forEachIndexed { i, share ->
            val color = if (i == MAX_SLICES - 1 && slices.size == MAX_SLICES) AppTheme.colors.separator else ChildColor.at(i).ink(dark)
            Box(Modifier.weight(share.toFloat()).fillMaxHeight().background(color))
        }
    }
}

/** Search, then the filter (which apps). */
@Composable
private fun AppsControls(state: UsageUiState, child: ChildLabel?, actions: AppsListActions) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SearchField(
            value = state.query,
            onValueChange = actions.onQuery,
            placeholder = child?.let { str(R.string.p_search_x_apps, it.name) } ?: str(R.string.p_search_apps),
            modifier = Modifier.padding(horizontal = Spacing.lg).tourTarget("activity.search"),
        )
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
        val count = appCountLabel(state.listLoading, state.rows.size, state.rulesLoading)
        if (!state.listLoading && state.rulesLoading) {
            Text(
                count,
                style = OkType.small,
                color = AppTheme.colors.secondaryLabel,
                modifier = Modifier.padding(horizontal = Spacing.lg),
            )
        }
    }
}

@Composable
private fun AppRows(state: UsageUiState, allowedUntil: Map<String, Long>, listState: LazyListState, actions: AppsListActions) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = Spacing.lg,
            end = Spacing.lg,
            top = Spacing.md,
            bottom = Spacing.lg + LocalBottomBarInset.current,
        ),
    ) {
        if (state.watchedApps > 0) {
            item(key = "watched") {
                WatchedCard(
                    apps = state.watchedApps,
                    shotsToday = state.watchShotsToday,
                    onClick = actions.onOpenWatched,
                    modifier = Modifier.padding(bottom = Spacing.sm),
                )
            }
        }
        items(state.rows, key = { it.app.packageName }) { row ->
            AppCard(
                modifier = if (row === state.rows.first()) Modifier.tourTarget("activity.app") else Modifier,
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
        item(key = "hint") {
            Text(
                str(R.string.px_switch_an_app_off_to_close_it),
                style = OkType.small.copy(fontSize = 14.5.sp, fontWeight = FontWeight.Normal),
                color = AppTheme.colors.secondaryLabel,
                modifier = Modifier.padding(top = Spacing.md),
            )
        }
    }
}

/**
 * The list's scroll state, kept at the top while its order settles. The list holds
 * on to the row at its top: it opened in name order (no screen time yet), and when
 * the screen time arrived and the most-used apps moved to the top, it followed the
 * old first row down, so the list always opened on "Not used" apps. Once the parent
 * has scrolled it is left alone, until they change the sort, the filter or the search.
 * Held by the screen, so it also keeps its place while an app's rule page is open.
 */
@Composable
internal fun rememberListKeptAtTop(state: UsageUiState): LazyListState {
    val listState = rememberLazyListState()
    var scrolledByHand by remember { mutableStateOf(false) }
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }.collect { if (it) scrolledByHand = true }
    }
    LaunchedEffect(state.sort, state.filter, state.query) {
        scrolledByHand = false
        listState.scrollToItem(0)
    }
    LaunchedEffect(state.rows.firstOrNull()?.app?.packageName, state.watchedApps > 0) {
        if (!scrolledByHand) listState.scrollToItem(0)
    }
    return listState
}
