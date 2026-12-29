package com.shahaabapps.watchdog.feature.overview

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.ui.components.LocalChildPhotos
import com.shahaabapps.core.ui.components.childCharacterOf
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.TourLayer
import com.shahaabapps.core.ui.tour.TourScene
import com.shahaabapps.core.ui.tour.TourScroller
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.character.CharacterSheet
import com.shahaabapps.watchdog.feature.character.ChildCharacterViewModel
import com.shahaabapps.watchdog.feature.focus.FocusViewModel
import com.shahaabapps.watchdog.feature.guide.FeatureGuides
import com.shahaabapps.watchdog.feature.home.CloseAppsSheet
import com.shahaabapps.watchdog.feature.home.HomeKid
import com.shahaabapps.watchdog.feature.home.HomeLive
import com.shahaabapps.watchdog.feature.home.HomePhone
import com.shahaabapps.watchdog.feature.home.Whereabouts
import com.shahaabapps.watchdog.feature.home.clock
import com.shahaabapps.watchdog.feature.home.isHomePlace
import com.shahaabapps.watchdog.feature.home.placeLine
import com.shahaabapps.watchdog.feature.protection.PendingAppsViewModel
import com.shahaabapps.watchdog.feature.protection.ProtectionViewModel
import com.shahaabapps.watchdog.feature.screenshot.ScreenshotSection
import com.shahaabapps.watchdog.feature.screenshot.ScreenshotViewModel
import com.shahaabapps.watchdog.ui.PawLoading
import com.shahaabapps.watchdog.ui.shell.LocalBottomBarInset
import kotlinx.coroutines.launch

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
    onOpenPhone: () -> Unit = {},
    /** Back to Home. */
    onBack: () -> Unit = {},
    /** That app's page in Apps; "" opens the Apps list. */
    onOpenApp: (packageName: String) -> Unit = {},
    /** A phone id's kid key (Brand.avatarColors seed), so avatars match every screen. */
    kidKeyOf: (String) -> String = { it },
    /** Every phone of the child a phone id belongs to. */
    phonesOf: (String) -> List<String> = { listOf(it) },
    viewModel: OverviewViewModel = hiltViewModel(),
) {
    val keyVerified by viewModel.keyVerified.collectAsStateWithLifecycle()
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
        .ifBlank { str(R.string.p_child) }
    // NOTE: childLocation / currentPlace are collected inside the hero item (not here)
    // so a GPS fix only recomposes the hero, not the whole dashboard.
    val weekly by viewModel.weekly.collectAsStateWithLifecycle()
    val weekMinutes = remember(weekly) { weekly.map { it.minutes } }
    val trackingMode by viewModel.trackingMode.collectAsStateWithLifecycle()
    val protectionVm: ProtectionViewModel = hiltViewModel()
    val protection by protectionVm.settings.collectAsStateWithLifecycle()
    val pendingVm: PendingAppsViewModel = hiltViewModel()
    val pendingApps by pendingVm.pending.collectAsStateWithLifecycle()
    val focusVm: FocusViewModel = hiltViewModel()
    val focusZones by focusVm.zones.collectAsStateWithLifecycle()
    val focus by focusVm.settings.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    var showRingSheet by remember { mutableStateOf(false) }
    var showFocusSheet by remember { mutableStateOf(false) }
    var showChildSheet by remember { mutableStateOf(false) }
    var showCharacterSheet by remember { mutableStateOf(false) }
    val summaryVm: ChildSummaryViewModel = hiltViewModel()
    val summary by summaryVm.summary.collectAsStateWithLifecycle()
    var showCloseSheet by remember { mutableStateOf(false) }
    val context = LocalContext.current
    fun say(text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()
    val screenshotVm: ScreenshotViewModel = hiltViewModel()
    val characterVm: ChildCharacterViewModel = hiltViewModel()
    val scope = rememberCoroutineScope()
    // The walk-through opens the children and Focus sheets for their steps, and
    // pages through the dashboard to find cards further down.
    TourScene("home.sheet") { showChildSheet = it }
    TourScene("home.focus") { showFocusSheet = it }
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
            // The cover in the child's colour, and the summary sheet that rises over it.
            item(key = "hero") {
                // Collected here (not at screen scope) so location fixes only recompose the cover.
                val childLocation by viewModel.childLocation.collectAsStateWithLifecycle()
                val currentPlace by viewModel.currentPlace.collectAsStateWithLifecycle()
                val nearLabel by viewModel.nearLabel.collectAsStateWithLifecycle()
                val placeName = currentPlace?.name
                val where = Whereabouts(
                    childName,
                    known = childLocation != null,
                    place = placeName,
                    home = placeName != null && isHomePlace(placeName, ""),
                    near = nearLabel,
                )
                val others = childNames.filter { it.first != selectedId }
                Column {
                    ChildCover(
                        state = CoverState(
                            name = childName,
                            childKey = kidKeyOf(selectedId),
                            place = placeLine(where),
                            status = coverStatus(state),
                            others = others.map { kidKeyOf(it.first) to it.second },
                            waitingAsks = ownAsks,
                            othersWaiting = otherAsks,
                        ),
                        onBack = onBack,
                        // With one brother or sister the pill goes straight to them.
                        onSwitch = { others.singleOrNull()?.let { onSelectChild(it.first) } ?: run { showChildSheet = true } },
                        onOpenAlerts = onOpenAlerts,
                        onPicture = { showCharacterSheet = true },
                    )
                    ChildSummarySheet(
                        childKey = kidKeyOf(selectedId),
                        summary = summary,
                        placesCount = state.placesCount,
                        bedtime = focus?.bedtime?.let { if (it.enabled) clock(it.startMinute) else str(R.string.p_off) },
                        weekMinutes = weekMinutes.takeIf { it.isNotEmpty() }?.sum(),
                        actions = SummaryActions(
                            openApp = onOpenApp,
                            openApps = { onOpenApp("") },
                            ring = { showRingSheet = true },
                            give = { app, minutes ->
                                summaryVm.give(app, minutes) { ok ->
                                    val done = str(R.string.p_x_has_x_more_minutes_of_x, childName, minutes, app.label)
                                    say(if (ok) done else str(R.string.p_that_didnt_go_through_try_again))
                                }
                            },
                            closeApps = { showCloseSheet = true },
                            seeScreen = {
                                screenshotVm.request()
                                scope.launch { listState.scrollToKey("screen") }
                            },
                            openPhone = onOpenPhone,
                            openPlaces = onOpenMap,
                            openBedtime = { showFocusSheet = true },
                        ),
                        // Rises over the foot of the cover without leaving a gap below itself.
                        modifier = Modifier.layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints)
                            val up = COVER_OVERLAP.roundToPx()
                            layout(placeable.width, placeable.height - up) { placeable.place(0, -up) }
                        },
                    )
                }
            }
            // Under the cover, which runs to the top of the screen in the child's colour.
            if (!keyVerified) {
                item(key = "verify") {
                    VerifyConnectionBanner(
                        childName = state.childName,
                        onVerify = onVerifyConnection,
                        modifier = Modifier
                            .padding(horizontal = Spacing.md)
                            .tourTarget("home.verify"),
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
                        label = str(R.string.p_loading_x_s_phone, childName),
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
                Box(Modifier.padding(horizontal = Spacing.lg).dashReveal()) {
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
                        DashSection(str(R.string.p_new_apps_to_review)) {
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
                    DashSection(str(R.string.p_screenshots), guide = FeatureGuides.SCREENSHOTS) {
                        ScreenshotSection()
                    }
                }
            }
            // This week.
            if (weekly.any { it.minutes > 0 }) {
                item(key = "week") {
                    Box(Modifier.padding(horizontal = Spacing.lg).tourTarget("home.week")) {
                        DashSection(str(R.string.p_this_week)) {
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
            derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > COVER_SCROLL }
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

    if (showCharacterSheet) {
        val key = kidKeyOf(selectedId)
        CharacterSheet(
            childName = childName,
            childKey = key,
            current = childCharacterOf(key),
            hasPhoto = LocalChildPhotos.current[key] != null,
            onPick = { characterVm.pick(key, it) },
            onDismiss = { showCharacterSheet = false },
        )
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

    if (showCloseSheet) {
        val key = kidKeyOf(selectedId)
        CloseAppsSheet(
            kids = listOf(HomeKid(key, childName, selectedId, phonesOf(selectedId).map { HomePhone(it, "") })),
            live = mapOf(key to HomeLive(focus = summary?.focus)),
            onDismiss = { showCloseSheet = false },
            onClose = { _, until ->
                showCloseSheet = false
                summaryVm.closeApps(phonesOf(selectedId), until) { ok ->
                    say(
                        when {
                            !ok -> str(R.string.p_that_didnt_go_through_try_again)
                            until > 0 -> str(R.string.p_x_s_apps_are_closed, childName)
                            else -> str(R.string.p_x_s_apps_are_open_again, childName)
                        },
                    )
                }
            },
        )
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

    if (showFocusSheet) {
        FocusSheet(focusVm, focus, focusZones, state.childName, onDismiss = { showFocusSheet = false })
    }
}

/** The cover's last line: whether the phone is reachable, and its battery. */
private fun coverStatus(state: OverviewUiState): String = when {
    state.loading -> ""
    state.online -> str(R.string.pa_online_x, state.batteryPercent)
    state.lastSeenMillis > 0 -> str(R.string.p_offline_seen_x, relativeTime(state.lastSeenMillis))
    else -> str(R.string.p_offline)
}

/** Scrolls until the item with [key] is on screen. */
private suspend fun LazyListState.scrollToKey(key: Any) {
    for (index in 0 until layoutInfo.totalItemsCount) {
        if (layoutInfo.visibleItemsInfo.any { it.key == key }) return
        animateScrollToItem(index)
    }
}

/** Past this many pixels the cover's colour has left the status bar. */
private const val COVER_SCROLL = 500
