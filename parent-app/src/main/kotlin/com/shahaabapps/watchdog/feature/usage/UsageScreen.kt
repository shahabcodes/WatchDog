package com.shahaabapps.watchdog.feature.usage

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.ui.components.Avatar
import com.shahaabapps.core.ui.components.ConfirmDialog
import com.shahaabapps.core.ui.components.Hero
import com.shahaabapps.core.ui.components.HeroIconButton
import com.shahaabapps.core.ui.theme.AppFonts
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.TourLayer
import com.shahaabapps.core.ui.tour.TourScene
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.feature.guide.FeatureGuides
import com.shahaabapps.watchdog.feature.guide.ShowMeHowButton
import com.shahaabapps.watchdog.ui.PawLoading
import com.shahaabapps.watchdog.ui.shell.LocalBottomBarInset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UsageScreen(
    onBack: () -> Unit,
    embedded: Boolean = false,
    /** Package whose rule sheet to open once (from a blocked-app alert). */
    openApp: String? = null,
    /** Opens the watched-app screenshots, for one app or (null) all of them. */
    onOpenWatched: (packageName: String?) -> Unit = {},
    viewModel: UsageViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val allowedUntil by viewModel.allowedUntil.collectAsStateWithLifecycle()
    val child by viewModel.child.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<AppRow?>(null) }
    // Rule saves confirm with a snackbar (what, for whom, Undo) rather than a
    // full-screen celebration that blocks the list.
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.notices.collect { notice ->
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = notice.message,
                actionLabel = if (notice.undo != null) "Undo" else null,
                withDismissAction = notice.undo == null,
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) notice.undo?.invoke()
        }
    }
    // Opened once the apps load; saved, so coming back to the tab doesn't reopen it.
    var openedApp by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(openApp, state.loading) {
        if (openApp == null || openApp == openedApp || state.loading) return@LaunchedEffect
        openedApp = openApp
        state.rows.firstOrNull { it.app.packageName == openApp }?.let { editing = it }
    }
    // The walk-through opens the first app's rule sheet for its steps.
    TourScene("activity.rule") { open -> editing = if (open) state.rows.firstOrNull() else null }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(AppTheme.colors.groupedBackground)
                .then(if (embedded) Modifier.statusBarsPadding() else Modifier),
        ) {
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

            // Search, filter (which apps) and sort (what order)
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                SearchField(
                    value = state.query,
                    onValueChange = viewModel::setQuery,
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
                        RuleChip(
                            selected = state.filter == f,
                            onClick = { viewModel.setFilter(f) },
                            label = f.label,
                        )
                    }
                }
                // Sorting is a separate, labelled control so it doesn't read as another filter.
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(start = Spacing.lg, end = Spacing.sm),
                ) {
                    Text(
                        appCountLabel(state.loading, state.rows.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppTheme.colors.secondaryLabel,
                        modifier = Modifier.weight(1f),
                    )
                    SortMenu(
                        sort = state.sort,
                        onSort = viewModel::setSort,
                        modifier = Modifier.tourTarget("activity.sort"),
                    )
                }
            }

            when {
                state.loading -> PawLoading(label = "Loading apps…", modifier = Modifier.padding(top = Spacing.xl))
                state.rows.isEmpty() -> EmptyApps(
                    filter = state.filter,
                    query = state.query,
                    onShowAll = { viewModel.setFilter(AppFilter.ALL); viewModel.setQuery("") },
                )
                else -> LazyColumn(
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
                            WatchedCard(apps = state.watchedApps, shotsToday = state.watchShotsToday) { onOpenWatched(null) }
                        }
                    }
                    items(state.rows, key = { it.app.packageName }) { row ->
                        AppCard(
                            modifier = if (row === state.rows.first()) Modifier.tourTarget("activity.app") else Modifier,
                            row = row,
                            allowedUntilMillis = allowedUntil[row.app.packageName] ?: 0L,
                            showInstalled = state.sort == AppSort.INSTALLED,
                            fraction = (row.minutes.toFloat() / maxMinutes).coerceIn(0f, 1f),
                            onClick = { editing = row },
                        )
                    }
                }
            }
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = LocalBottomBarInset.current)
                .padding(horizontal = Spacing.md, vertical = Spacing.sm),
        )
    }

    val hoursAsks by viewModel.hoursAsks.collectAsStateWithLifecycle()
    val current = editing
    if (current != null) {
        // Unsaved changes: Back, dragging down or tapping outside ask first, as
        // Protection does, instead of silently dropping the edit.
        var ruleDirty by remember(current.app.packageName) { mutableStateOf(false) }
        var askDiscard by remember(current.app.packageName) { mutableStateOf(false) }
        val sheetState = rememberModalBottomSheetState(
            skipPartiallyExpanded = true,
            confirmValueChange = { value ->
                if (value == SheetValue.Hidden && ruleDirty) {
                    askDiscard = true
                    false
                } else {
                    true
                }
            },
        )
        if (askDiscard) {
            ConfirmDialog(
                title = "Discard changes?",
                message = "Your changes to ${current.app.label.ifBlank { "this app" }}'s rule haven't been saved.",
                confirmText = "Discard",
                cancelText = "Keep editing",
                onConfirm = { askDiscard = false; ruleDirty = false; editing = null },
                onDismiss = { askDiscard = false },
            )
        }
        ModalBottomSheet(
            onDismissRequest = { if (ruleDirty) askDiscard = true else editing = null },
            sheetState = sheetState,
            // The app's own background, not Material's tinted sheet surface.
            containerColor = AppTheme.colors.groupedBackground,
            // Back would skip the check above and drop the changes.
            properties = ModalBottomSheetProperties(shouldDismissOnBackPress = !ruleDirty),
            // Fully expanded, the sheet would otherwise slide under the status bar
            // (drag handle over the clock).
            modifier = Modifier.statusBarsPadding(),
        ) {
            BackHandler(enabled = ruleDirty) { askDiscard = true }
            TourLayer()
            RuleEditor(
                app = current.app,
                rule = current.rule,
                minutesToday = current.minutes,
                childPhone = phoneOf(child),
                newApp = current.reviewing,
                newAppBlocked = current.reviewing && current.newAppsBlocked,
                hoursAsk = hoursAsks[current.app.packageName]?.takeIf { current.rule?.schedule?.isNotEmpty() == true },
                onLiftHours = { req ->
                    viewModel.liftHours(req)
                    editing = null
                },
                onKeepHours = { req -> viewModel.declineHoursAsk(req) },
                onSave = { limit, blocked, schedule, watchEvery, scheduleBlocks, noFloating, checkPictures, level, hold, closeWhenHidden ->
                    viewModel.saveRule(
                        current.app, limit, blocked, schedule, watchEvery,
                        scheduleBlocks = scheduleBlocks, noFloating = noFloating, checkPictures = checkPictures,
                        pictureLevel = level, pictureHoldMinutes = hold, closeWhenHidden = closeWhenHidden,
                        clearReview = current.newApp,
                    )
                    editing = null
                },
                onViewShots = {
                    editing = null
                    onOpenWatched(current.app.packageName)
                },
                onRemove = {
                    viewModel.clearRule(current.app.packageName)
                    editing = null
                },
                onDirtyChange = { ruleDirty = it },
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
