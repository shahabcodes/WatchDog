package com.shahaabapps.watchdog.feature.usage

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.Avatar
import com.shahaabapps.core.ui.components.Hero
import com.shahaabapps.core.ui.components.HeroIconButton
import com.shahaabapps.core.ui.theme.AppFonts
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.feature.guide.FeatureGuides
import com.shahaabapps.watchdog.feature.guide.ShowMeHowButton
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
)

/** The child's apps: today's total, search / filter / sort, then a card per app. */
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
            .then(if (embedded) Modifier.statusBarsPadding() else Modifier),
    ) {
        AppsHeader(state, child, embedded, actions.onBack)
        AppsControls(state, actions)
        when {
            state.loading -> PawLoading(label = "Loading apps…", modifier = Modifier.padding(top = Spacing.xl))
            // "Blocked" (or another filter) before the rules are here: not "No blocked apps".
            state.listLoading -> PawLoading(label = "Loading rules…", modifier = Modifier.padding(top = Spacing.xl))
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
private fun AppsHeader(state: UsageUiState, child: ChildLabel?, embedded: Boolean, onBack: () -> Unit) {
    if (embedded) {
        Column(modifier = Modifier.padding(start = Spacing.lg, end = Spacing.lg, top = Spacing.md, bottom = Spacing.sm)) {
            // Rules are per child: say whose apps these are.
            Row(verticalAlignment = Alignment.CenterVertically) {
                child?.let {
                    Avatar(
                        name = it.name,
                        photoUrl = it.photoUrl,
                        size = 36.dp,
                        childId = it.kidKey,
                        modifier = Modifier.padding(end = Spacing.sm),
                    )
                }
                AppsTitle(child?.name, Modifier.weight(1f))
                ShowMeHowButton(FeatureGuides.APPS)
            }
            Text(
                "Screen time today",
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.colors.secondaryLabel,
                modifier = Modifier.padding(top = Spacing.sm),
            )
            Text(
                if (state.usageLoading) "–" else formatDuration(state.totalMinutes),
                modifier = Modifier.tourTarget("activity.total"),
                fontFamily = AppFonts.display,
                fontSize = 34.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-1).sp,
                color = AppTheme.colors.accent,
            )
        }
    } else {
        Hero(
            title = child?.let { "${possessive(it.name)} screen time" } ?: "Screen time",
            subtitle = "Today",
            actions = {
                HeroIconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
            },
        ) {
            Text(
                if (state.usageLoading) "–" else formatDuration(state.totalMinutes),
                style = MaterialTheme.typography.displayLarge,
                color = Color.White,
            )
        }
    }
}

/** Search, filter (which apps) and sort (what order). */
@Composable
private fun AppsControls(state: UsageUiState, actions: AppsListActions) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        SearchField(
            value = state.query,
            onValueChange = actions.onQuery,
            modifier = Modifier.padding(horizontal = Spacing.lg).tourTarget("activity.search"),
        )
        // Scrolls edge to edge, padded inside (contentPadding), so the last
        // chip keeps the margin at the end instead of touching the screen edge.
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = Spacing.lg),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            items(AppFilter.entries, key = { it.name }) { f ->
                RuleChip(selected = state.filter == f, onClick = { actions.onFilter(f) }, label = f.label)
            }
        }
        // Sorting is a separate, labelled control so it doesn't read as another filter.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(start = Spacing.lg, end = Spacing.sm),
        ) {
            Text(
                appCountLabel(state.listLoading, state.rows.size, state.rulesLoading),
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.colors.secondaryLabel,
                modifier = Modifier.weight(1f),
            )
            SortMenu(sort = state.sort, onSort = actions.onSort, modifier = Modifier.tourTarget("activity.sort"))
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
            top = Spacing.sm,
            bottom = Spacing.lg + LocalBottomBarInset.current,
        ),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        val maxMinutes = state.rows.maxOfOrNull { it.minutes }?.coerceAtLeast(1) ?: 1
        if (state.watchedApps > 0) {
            item(key = "watched") {
                WatchedCard(apps = state.watchedApps, shotsToday = state.watchShotsToday, onClick = actions.onOpenWatched)
            }
        }
        items(state.rows, key = { it.app.packageName }) { row ->
            AppCard(
                modifier = if (row === state.rows.first()) Modifier.tourTarget("activity.app") else Modifier,
                row = row,
                allowedUntilMillis = allowedUntil[row.app.packageName] ?: 0L,
                showInstalled = state.sort == AppSort.INSTALLED,
                fraction = (row.minutes.toFloat() / maxMinutes).coerceIn(0f, 1f),
                onClick = { actions.onOpenApp(row.app.packageName) },
            )
        }
    }
}

/**
 * "Leo's apps" on one line using the row's width; a long name is shortened, never
 * "apps" ("Leopold Maxi…'s apps").
 */
@Composable
private fun AppsTitle(name: String?, modifier: Modifier = Modifier) {
    val style = TextStyle(
        fontFamily = AppFonts.display,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-0.6).sp,
        color = MaterialTheme.colorScheme.onBackground,
    )
    val full = name?.let { "${possessive(it)} apps" } ?: "Apps"
    Row(
        modifier = modifier.semantics(mergeDescendants = true) {
            heading()
            contentDescription = full
        },
    ) {
        if (name == null) {
            Text(full, style = style, maxLines = 1)
        } else {
            Text(name, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            Text("'s apps", style = style, maxLines = 1, softWrap = false)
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
