package com.shahaabapps.watchdog.feature.overview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.TourLayer
import com.shahaabapps.core.ui.tour.TourScene
import com.shahaabapps.core.ui.tour.TourScroller
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.feature.childlocks.ChildLocksViewModel
import com.shahaabapps.watchdog.feature.focus.FocusCard
import com.shahaabapps.watchdog.feature.focus.FocusViewModel
import com.shahaabapps.watchdog.feature.guide.FeatureGuides
import com.shahaabapps.watchdog.feature.protection.PendingAppsViewModel
import com.shahaabapps.watchdog.feature.protection.ProtectionViewModel
import com.shahaabapps.watchdog.feature.screenshot.ScreenshotSection
import com.shahaabapps.watchdog.ui.PawLoading
import com.shahaabapps.watchdog.ui.shell.LocalBottomBarInset
import com.shahaabapps.watchdog.util.MapStyleViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OverviewScreen(
    onOpenMap: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenAlerts: () -> Unit = {},
    childNames: List<Pair<String, String>> = emptyList(),
    selectedId: String = "",
    onSelectChild: (String) -> Unit = {},
    onAddChild: () -> Unit = {},
    onManage: () -> Unit = {},
    onOpenGuide: () -> Unit = {},
    onSettings: () -> Unit = {},
    onVerifyConnection: () -> Unit = {},
    onOpenInstallGuard: () -> Unit = {},
    onOpenChildLocks: () -> Unit = {},
    onOpenPhone: () -> Unit = {},
    /** A phone id's kid key (Brand.avatarColors seed), so avatars match every screen. */
    kidKeyOf: (String) -> String = { it },
    viewModel: OverviewViewModel = hiltViewModel(),
    childLocksViewModel: ChildLocksViewModel = hiltViewModel(),
    mapStyleViewModel: MapStyleViewModel = hiltViewModel(),
) {
    val mapStyle by mapStyleViewModel.style.collectAsStateWithLifecycle()
    val keyVerified by viewModel.keyVerified.collectAsStateWithLifecycle()
    val phoneLocks by childLocksViewModel.locks.collectAsStateWithLifecycle()
    // Asks waiting per child, so another child's ask shows here too.
    val asksVm: PendingAsksViewModel = hiltViewModel()
    val switcherIds = childNames.map { it.first }
    val pendingCounts by remember(switcherIds) { asksVm.counts(switcherIds) }.collectAsStateWithLifecycle(emptyMap())
    val otherAsks = pendingCounts.filterKeys { it != selectedId }.values.sum()
    val ownAsks = pendingCounts[selectedId] ?: 0
    val uninstallWanted by viewModel.uninstallProtectionWanted.collectAsStateWithLifecycle()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // Until this child's data arrives (seconds on a slow connection), the name from the
    // child list, not a made-up "Child" that read as a different, broken phone.
    val childName = state.childName
        .ifBlank { childNames.firstOrNull { it.first == selectedId }?.second.orEmpty() }
        .ifBlank { "Child" }
    // NOTE: childLocation / currentPlace are collected inside the hero item (not here)
    // so a GPS fix only recomposes the hero, not the whole dashboard.
    val weekly by viewModel.weekly.collectAsStateWithLifecycle()
    val weekMinutes = remember(weekly) { weekly.map { it.minutes } }
    val trackingMode by viewModel.trackingMode.collectAsStateWithLifecycle()
    val protectionVm: ProtectionViewModel = hiltViewModel()
    val protection by protectionVm.settings.collectAsStateWithLifecycle()
    val protectionAlerts by protectionVm.alerts.collectAsStateWithLifecycle()
    val pendingVm: PendingAppsViewModel = hiltViewModel()
    val pendingApps by pendingVm.pending.collectAsStateWithLifecycle()
    val focusVm: FocusViewModel = hiltViewModel()
    val focusZones by focusVm.zones.collectAsStateWithLifecycle()
    val focus by focusVm.settings.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    var showRingSheet by remember { mutableStateOf(false) }
    var showProtectionSheet by remember { mutableStateOf(false) }
    var showFocusSheet by remember { mutableStateOf(false) }
    var showChildSheet by remember { mutableStateOf(false) }
    // The walk-through opens the children and Focus sheets for their steps, and
    // pages through the dashboard to find cards further down.
    TourScene("home.sheet") { showChildSheet = it }
    TourScene("home.focus") { showFocusSheet = it }
    TourScene("home.protection") { showProtectionSheet = it }
    val listState = rememberLazyListState()
    TourScroller(listState)

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = { viewModel.refresh() },
        modifier = modifier.fillMaxSize(),
    ) {
        // LazyColumn so off-screen sections don't all compose on first load.
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .background(AppTheme.colors.groupedBackground),
            contentPadding = PaddingValues(bottom = Spacing.sm + LocalBottomBarInset.current),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            if (!keyVerified) {
                item(key = "verify") {
                    VerifyConnectionBanner(
                        childName = state.childName,
                        onVerify = onVerifyConnection,
                        // First item on an edge-to-edge page: keep it below the status bar.
                        modifier = Modifier
                            .statusBarsPadding()
                            .padding(horizontal = Spacing.md, vertical = Spacing.sm)
                            .tourTarget("home.verify"),
                    )
                }
            }
            // Full-bleed hero: the live map runs to the top, behind the name pill
            // and the notifications bell.
            item(key = "hero") {
                // Collected here (not at screen scope) so location fixes only recompose the hero.
                val childLocation by viewModel.childLocation.collectAsStateWithLifecycle()
                val currentPlace by viewModel.currentPlace.collectAsStateWithLifecycle()
                val nearLabel by viewModel.nearLabel.collectAsStateWithLifecycle()
                CompositionLocalProvider(LocalOtherAsks provides otherAsks) {
                    HomeHero(
                        location = childLocation,
                        place = currentPlace,
                        near = nearLabel,
                        online = state.online,
                        lastSeenMillis = state.lastSeenMillis,
                        batteryPercent = state.batteryPercent,
                        childName = childName,
                        loading = state.loading,
                        avatarSeed = kidKeyOf(selectedId),
                        waitingAsks = ownAsks,
                        mapStyle = mapStyle,
                        onOpenSwitcher = { showChildSheet = true },
                        onOpenAlerts = onOpenAlerts,
                        onOpenSettings = onSettings,
                        onOpenMap = onOpenMap,
                    )
                }
            }
            // Ring / Locate / Refresh / Focus toggles.
            item(key = "actions") {
                Box(Modifier.padding(horizontal = Spacing.lg)) {
                    QuickActions(
                        onRing = { showRingSheet = true },
                        onLocate = onOpenMap,
                        onRefresh = { viewModel.refresh() },
                        onFocus = { showFocusSheet = true },
                    )
                }
            }
            // What needs the parent on the child's phone, under one heading: missing
            // protections and location problems (two different card styles before;
            // location showed even when all was well).
            // Loading: no "offline" warning and 0m screen time from data that hasn't come yet.
            if (state.loading) {
                item(key = "loading") {
                    PawLoading(
                        label = "Loading $childName's phone…",
                        modifier = Modifier.fillMaxWidth().padding(top = Spacing.lg),
                    )
                }
            }
            if (!state.loading) state.permissions?.let { perms ->
                val gaps = protectionGaps(perms, uninstallWanted)
                if (gaps.isNotEmpty()) {
                    item(key = "protectionIncomplete") {
                        Box(Modifier.padding(horizontal = Spacing.lg).tourTarget("home.protectionIncomplete")) {
                            ProtectionIncompleteCard(
                                childName = state.childName,
                                gaps = gaps,
                                onRequest = { viewModel.requestPermission(it) },
                            )
                        }
                    }
                }
            }
            if (!state.loading) item(key = "locationHealth") { LocationHealthSection(viewModel, state, onOpenPhone) }
            // Screen time today.
            if (!state.loading) item(key = "screentime") {
                Box(Modifier.padding(horizontal = Spacing.lg).dashReveal().tourTarget("home.screentime")) {
                    ScreenTimeCard(
                        totalMinutes = state.screenTimeMinutes,
                        yesterdayMinutes = if (weekly.size >= 2) weekly[weekly.lastIndex - 1].minutes else null,
                        weekMinutes = weekMinutes,
                        apps = state.topApps,
                    )
                }
            }
            // New-apps review (conditional alert) — kept near the top so it's seen.
            if (pendingApps.isNotEmpty()) {
                item(key = "pending") {
                    Box(Modifier.padding(horizontal = Spacing.lg).tourTarget("home.pendingApps")) {
                        DashSection("New apps to review") {
                            PendingAppsCard(
                                apps = pendingApps,
                                newAppsBlocked = protection?.let { it.blockNewApps && it.newAppsBlocked } == true,
                                onKeepSupervised = { pendingVm.keepSupervised(it) },
                                onAllow = { pendingVm.allow(it) },
                                onBlock = { pendingVm.keepBlocked(it) },
                            )
                        }
                    }
                }
            }
            // Screen capture.
            item(key = "screen") {
                Box(Modifier.padding(horizontal = Spacing.lg)) {
                    DashSection("Screenshots", guide = FeatureGuides.SCREENSHOTS) {
                        ScreenshotSection()
                    }
                }
            }
            // Focus times.
            item(key = "focus") {
                Box(Modifier.padding(horizontal = Spacing.lg).tourTarget("home.focusCard")) {
                    DashSection("Focus times") {
                        FocusCard(
                            settings = focus,
                            onEdit = { showFocusSheet = true },
                            zones = focusZones,
                            childName = state.childName,
                        )
                    }
                }
            }
            // Protection.
            item(key = "protection") {
                Box(Modifier.padding(horizontal = Spacing.lg).tourTarget("home.protection")) {
                    DashSection("Protection") {
                        ProtectionCard(
                            blocked = protection?.uninstallBlocked,
                            adminActive = state.permissions?.adminActive,
                            childName = state.childName,
                            onClick = { showProtectionSheet = true },
                        )
                    }
                }
            }
            // Restrictions the child added in Shield (only a parent removes them).
            val added = phoneLocks.orEmpty()
            if (added.isNotEmpty()) {
                item(key = "phoneLocks") { PhoneLocksSection(added, onOpenChildLocks) }
            }
            // This week.
            if (weekly.any { it.minutes > 0 }) {
                item(key = "week") {
                    Box(Modifier.padding(horizontal = Spacing.lg).tourTarget("home.week")) {
                        DashSection("This week") {
                            WeeklyTrendChart(weekly)
                        }
                    }
                }
            }
            // Battery, temperature, tracking mode and permissions: one row to the Phone screen.
            item(key = "phone") {
                val missingPerms = state.permissions
                    ?.let { missingPermissionCount(it, showStorage = false, uninstallWanted = uninstallWanted) } ?: 0
                PhoneDetailsSection(state, trackingMode, missingPerms, onOpenPhone)
            }
            // Next scheduled downtime banner.
            item(key = "bedtime") { Box(Modifier.padding(horizontal = Spacing.lg)) { BedtimeBanner(focus = focus) } }
        }
        // Once scrolled, a solid strip behind the status bar: cards slid under the
        // clock and icons. At the top the map stays full-bleed behind it.
        val scrolled by remember {
            derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 200 }
        }
        if (scrolled) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .windowInsetsTopHeight(WindowInsets.statusBars)
                    .background(AppTheme.colors.groupedBackground),
            )
        }
    }

    if (showChildSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { showChildSheet = false }, sheetState = sheetState) {
            TourLayer()
            ChildSwitcherSheet(
                childNames = childNames,
                kidKeyOf = kidKeyOf,
                pendingCounts = pendingCounts,
                selectedId = selectedId,
                onSelectChild = { showChildSheet = false; onSelectChild(it) },
                onAddChild = { showChildSheet = false; onAddChild() },
                onManage = { showChildSheet = false; onManage() },
                onOpenGuide = { showChildSheet = false; onOpenGuide() },
                onSettings = { showChildSheet = false; onSettings() },
            )
        }
    }

    if (showRingSheet) {
        RingSheet(
            onDismiss = { showRingSheet = false },
            onRing = { message ->
                viewModel.ringDevice(message)
                showRingSheet = false
            },
        )
    }

    if (showProtectionSheet) {
        ProtectionEditorSheet(
            initial = protection,
            initialAlerts = protectionAlerts,
            onClose = { showProtectionSheet = false },
            onOpenInstallGuard = onOpenInstallGuard,
            onSave = { uninstallBlocked, blockNewApps, newAppsBlocked, lockSettings, multiWindowBlock, newPin, alerts ->
                protectionVm.save(uninstallBlocked, blockNewApps, lockSettings, multiWindowBlock, newPin, alerts, newAppsBlocked)
                showProtectionSheet = false
            },
        )
    }

    if (showFocusSheet) {
        FocusSheet(focusVm, focus, focusZones, state.childName, onDismiss = { showFocusSheet = false })
    }
}
