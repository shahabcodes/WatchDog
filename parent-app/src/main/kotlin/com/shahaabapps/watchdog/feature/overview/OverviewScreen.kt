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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhoneAndroid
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
import com.shahaabapps.core.model.ChildLocks
import com.shahaabapps.core.model.TrackingMode
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.CupertinoDisclosure
import com.shahaabapps.core.ui.components.CupertinoListRow
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.TourLayer
import com.shahaabapps.core.ui.tour.TourScene
import com.shahaabapps.core.ui.tour.TourScroller
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.feature.childlocks.ChildLocksViewModel
import com.shahaabapps.watchdog.feature.focus.FocusCard
import com.shahaabapps.watchdog.feature.focus.FocusEditor
import com.shahaabapps.watchdog.feature.focus.FocusViewModel
import com.shahaabapps.watchdog.feature.guide.FeatureGuides
import com.shahaabapps.watchdog.feature.protection.PendingAppsViewModel
import com.shahaabapps.watchdog.feature.protection.ProtectionViewModel
import com.shahaabapps.watchdog.feature.screenshot.ScreenshotSection
import com.shahaabapps.watchdog.util.MapStyleViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OverviewScreen(
    onOpenMap: () -> Unit,
    onOpenAlerts: () -> Unit = {},
    childNames: List<Pair<String, String>> = emptyList(),
    selectedId: String = "",
    onSelectChild: (String) -> Unit = {},
    onAddChild: () -> Unit = {},
    onManage: () -> Unit = {},
    onOpenGuide: () -> Unit = {},
    onSettings: () -> Unit = {},
    onSignOut: () -> Unit = {},
    onVerifyConnection: () -> Unit = {},
    onOpenInstallGuard: () -> Unit = {},
    onOpenChildLocks: () -> Unit = {},
    onOpenPhone: () -> Unit = {},
    /** A phone id's kid key (Brand.avatarColors seed), so avatars match every screen. */
    kidKeyOf: (String) -> String = { it },
    modifier: Modifier = Modifier,
    viewModel: OverviewViewModel = hiltViewModel(),
    childLocksViewModel: ChildLocksViewModel = hiltViewModel(),
    mapStyleViewModel: MapStyleViewModel = hiltViewModel(),
) {
    val mapStyle by mapStyleViewModel.style.collectAsStateWithLifecycle()
    val keyVerified by viewModel.keyVerified.collectAsStateWithLifecycle()
    val installGuardEnabled by viewModel.installGuardEnabled.collectAsStateWithLifecycle()
    val phoneLocks by childLocksViewModel.locks.collectAsStateWithLifecycle()
    // Asks waiting per child, so another child's ask shows here too.
    val asksVm: PendingAsksViewModel = hiltViewModel()
    val switcherIds = childNames.map { it.first }
    val pendingCounts by remember(switcherIds) { asksVm.counts(switcherIds) }.collectAsStateWithLifecycle(emptyMap())
    val otherAsks = pendingCounts.filterKeys { it != selectedId }.values.sum()
    val ownAsks = pendingCounts[selectedId] ?: 0
    val uninstallWanted by viewModel.uninstallProtectionWanted.collectAsStateWithLifecycle()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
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
            contentPadding = PaddingValues(bottom = Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            if (!keyVerified) {
                item(key = "verify") {
                    VerifyConnectionBanner(
                        childName = state.childName,
                        onVerify = onVerifyConnection,
                        // First item on an edge-to-edge page: keep it below the status bar.
                        modifier = Modifier.statusBarsPadding().padding(horizontal = Spacing.md, vertical = Spacing.sm).tourTarget("home.verify"),
                    )
                }
            }
            // Full-bleed hero: the live map runs to the top, behind the name pill
            // and the notifications bell.
            item(key = "hero") {
                // Collected here (not at screen scope) so location fixes only recompose the hero.
                val childLocation by viewModel.childLocation.collectAsStateWithLifecycle()
                val currentPlace by viewModel.currentPlace.collectAsStateWithLifecycle()
                CompositionLocalProvider(LocalOtherAsks provides otherAsks) {
                    HomeHero(
                        location = childLocation,
                        place = currentPlace,
                        online = state.online,
                        lastSeenMillis = state.lastSeenMillis,
                        batteryPercent = state.batteryPercent,
                        childName = state.childName.ifBlank { "Child" },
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
            state.permissions?.let { perms ->
                val missing = missingProtections(perms, uninstallWanted)
                if (missing.isNotEmpty()) {
                    item(key = "protectionIncomplete") {
                        Box(Modifier.padding(horizontal = Spacing.lg).tourTarget("home.protectionIncomplete")) {
                            ProtectionIncompleteCard(
                                childName = state.childName,
                                missing = missing,
                                onRequestAdmin = { viewModel.requestPermission("admin") }.takeIf { uninstallWanted && !perms.adminActive },
                            )
                        }
                    }
                }
            }
            item(key = "locationHealth") {
                val healthLoc by viewModel.childLocation.collectAsStateWithLifecycle()
                val locStatus by viewModel.locationStatus.collectAsStateWithLifecycle()
                val health = locationHealth(state.online, state.lastSeenMillis, healthLoc?.timestampMillis ?: 0L, state.permissions, locStatus)
                if (health.needsAttention) {
                    Box(Modifier.padding(horizontal = Spacing.lg)) {
                        DashSection("Location") {
                            LocationHealthCard(
                                online = state.online,
                                lastSeenMillis = state.lastSeenMillis,
                                locationTimestampMillis = healthLoc?.timestampMillis ?: 0L,
                                perms = state.permissions,
                                status = locStatus,
                            )
                        }
                    }
                }
            }
            // Screen time today.
            item(key = "screentime") {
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
                                newAppsBlocked = protection.blockNewApps && protection.newAppsBlocked,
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
                    DashSection("Screen", guide = FeatureGuides.SCREENSHOTS) {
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
                            blocked = protection.uninstallBlocked,
                            onClick = { showProtectionSheet = true },
                        )
                    }
                }
            }
            // Restrictions the child added in Shield (only a parent removes them).
            val added = phoneLocks.orEmpty()
            if (added.isNotEmpty()) {
                item(key = "phoneLocks") {
                    Box(Modifier.padding(horizontal = Spacing.lg)) {
                        DashSection("Added on the phone") {
                            CupertinoCard {
                                CupertinoListRow(
                                    title = if (added.size == 1) "1 restriction added in Shield" else "${added.size} restrictions added in Shield",
                                    subtitle = added.take(2).joinToString(", ") { ChildLocks.describe(it.lock).first } +
                                        (if (added.size > 2) " and more" else "") +
                                        if (added.size == 1) ". Only you can remove it." else ". Only you can remove them.",
                                    showDivider = false,
                                    onClick = onOpenChildLocks,
                                )
                            }
                        }
                    }
                }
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
            // Battery, temperature, tracking mode and permissions live on the Phone
            // screen: they made the dashboard about seven screens long.
            item(key = "phone") {
                Box(Modifier.padding(horizontal = Spacing.lg).tourTarget("home.phone")) {
                    DashSection(phoneOf(state.childName).replaceFirstChar { it.uppercase() }) {
                        val missingPerms = state.permissions?.let { missingPermissionCount(it, installGuardEnabled, uninstallWanted) } ?: 0
                        CupertinoCard {
                            CupertinoListRow(
                                title = "Phone details",
                                subtitle = buildList {
                                    if (state.batteryPercent > 0) add("${state.batteryPercent}% battery" + if (state.charging) ", charging" else "")
                                    add(when (trackingMode) { TrackingMode.SAVER -> "Saver"; TrackingMode.ADAPTIVE -> "Balanced"; TrackingMode.HIGH -> "High" } + " tracking")
                                    add(if (missingPerms == 0) "permissions OK" else if (missingPerms == 1) "1 permission missing" else "$missingPerms permissions missing")
                                }.joinToString(" · "),
                                leadingIcon = Icons.Filled.PhoneAndroid,
                                showDivider = false,
                                onClick = onOpenPhone,
                                trailing = { CupertinoDisclosure() },
                            )
                        }
                    }
                }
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
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { showRingSheet = false }, sheetState = sheetState) {
            RingEditor(
                onRing = { message ->
                    viewModel.ringDevice(message)
                    showRingSheet = false
                },
            )
        }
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
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { showFocusSheet = false }, sheetState = sheetState) {
            TourLayer()
            val focusApps by focusVm.installedApps.collectAsStateWithLifecycle()
            FocusEditor(
                initial = focus,
                installedApps = focusApps,
                onSave = { settings ->
                    focusVm.save(settings)
                    showFocusSheet = false
                },
                zones = focusZones,
                childName = state.childName,
                onSetZone = focusVm::setZone,
            )
        }
    }
}
