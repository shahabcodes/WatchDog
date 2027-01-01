package com.shahaabapps.watchdog.feature.overview

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.ui.components.LocalChildPhotos
import com.shahaabapps.core.ui.components.OkToasts
import com.shahaabapps.core.ui.components.childCharacterOf
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.TourLayer
import com.shahaabapps.core.ui.tour.TourScene
import com.shahaabapps.core.ui.tour.TourScroller
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.alerts.AlertsViewModel
import com.shahaabapps.watchdog.feature.alerts.timeLabel
import com.shahaabapps.watchdog.feature.character.CharacterSheet
import com.shahaabapps.watchdog.feature.character.ChildCharacterViewModel
import com.shahaabapps.watchdog.feature.childlocks.ChildLocksViewModel
import com.shahaabapps.watchdog.feature.focus.FocusViewModel
import com.shahaabapps.watchdog.feature.home.ActionDrag
import com.shahaabapps.watchdog.feature.home.CloseAppsSheet
import com.shahaabapps.watchdog.feature.home.CloseFor
import com.shahaabapps.watchdog.feature.home.DeviceLive
import com.shahaabapps.watchdog.feature.home.HeldAction
import com.shahaabapps.watchdog.feature.home.HomeKid
import com.shahaabapps.watchdog.feature.home.HomeLive
import com.shahaabapps.watchdog.feature.home.HomePhone
import com.shahaabapps.watchdog.feature.home.HomeSheet
import com.shahaabapps.watchdog.feature.home.LocalHeldOverSheet
import com.shahaabapps.watchdog.feature.home.MapPoint
import com.shahaabapps.watchdog.feature.home.QuickAction
import com.shahaabapps.watchdog.feature.home.RingFollow
import com.shahaabapps.watchdog.feature.home.RingSheet
import com.shahaabapps.watchdog.feature.home.Whereabouts
import com.shahaabapps.watchdog.feature.home.clock
import com.shahaabapps.watchdog.feature.home.closeUntil
import com.shahaabapps.watchdog.feature.home.closedText
import com.shahaabapps.watchdog.feature.home.isHomePlace
import com.shahaabapps.watchdog.feature.home.placeLine
import com.shahaabapps.watchdog.feature.kids.ChildChoice
import com.shahaabapps.watchdog.feature.kids.LocalDeviceKind
import com.shahaabapps.watchdog.feature.kids.onComputer
import com.shahaabapps.watchdog.feature.protection.PendingAppsViewModel
import com.shahaabapps.watchdog.feature.protection.ProtectionViewModel
import com.shahaabapps.watchdog.feature.quicksetup.QuickSetupSheet
import com.shahaabapps.watchdog.feature.quicksetup.QuickSetupViewModel
import com.shahaabapps.watchdog.feature.screenshot.ScreenshotSection
import com.shahaabapps.watchdog.feature.screenshot.ScreenshotViewModel
import com.shahaabapps.watchdog.feature.screenshot.SeeScreenWatch
import com.shahaabapps.watchdog.feature.travel.TravelHistoryUiState
import com.shahaabapps.watchdog.feature.travel.TravelHistoryViewModel
import com.shahaabapps.watchdog.feature.usage.UsageViewModel
import com.shahaabapps.watchdog.ui.PawLoading
import com.shahaabapps.watchdog.ui.shell.LocalBottomBarInset
import com.shahaabapps.watchdog.ui.shell.LocalShellNav
import com.shahaabapps.watchdog.util.MapStyleViewModel
import com.shahaabapps.watchdog.util.Presence
import com.shahaabapps.watchdog.util.rememberStreetMap
import kotlinx.coroutines.launch
import java.time.ZonedDateTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OverviewScreen(
    onOpenMap: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenAlerts: () -> Unit = {},
    /** The Inbox on one ask of this child (by the phone that asked), with its answers open. */
    onOpenAsk: (phoneId: String, requestId: String) -> Unit = { _, _ -> },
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
    /** The Map on this child's day, ready to be replayed. */
    onReplayDay: () -> Unit = {},
    /** That app's page in Apps; "" opens the Apps list. */
    onOpenApp: (packageName: String) -> Unit = {},
    /** A phone id's kid key (Brand.avatarColors seed), so avatars match every screen. */
    kidKeyOf: (String) -> String = { it },
    /** Every phone of the child a phone id belongs to. */
    phonesOf: (String) -> List<String> = { listOf(it) },
    /** Opens the rules the child made on the phone; null leaves the row out. */
    onOpenChildLocks: (() -> Unit)? = null,
    /** Opens the page of every screenshot; null leaves "See all" out. */
    onOpenShots: (() -> Unit)? = null,
    /** Opens the sites this computer's browsers looked up; shown only on a computer. */
    onOpenWebsites: (() -> Unit)? = null,
    /** Opens this child's own page in Family, where their picture and name are; null opens the picture sheet here. */
    onOpenFamilyPage: (() -> Unit)? = null,
    viewModel: OverviewViewModel = hiltViewModel(),
) {
    val keyVerified by viewModel.keyVerified.collectAsStateWithLifecycle()
    // Asks waiting per child, so another child's ask shows here too.
    val asksVm: PendingAsksViewModel = hiltViewModel()
    val switcherIds = childNames.map { it.first }
    val pendingCounts by remember(switcherIds) { asksVm.counts(switcherIds) }.collectAsStateWithLifecycle(emptyMap())
    val otherAsks = pendingCounts.filterKeys { it != selectedId }.values.sum()
    val ownAsks = pendingCounts[selectedId] ?: 0
    // This child's waiting asks, answered at the top of the sheet as Home answers them.
    val alertsVm: AlertsViewModel = hiltViewModel()
    val everyAsk by alertsVm.pendingRequests.collectAsStateWithLifecycle()
    // With several devices the page is one device's: an ask made on another one waits on that device's page
    // (and on Home and in the Inbox), as in the design.
    val severalDevices = phonesOf(selectedId).size > 1
    val waiting = remember(everyAsk, selectedId, severalDevices) {
        everyAsk.filter { !severalDevices || it.childId.isBlank() || it.childId == selectedId }
    }
    // The day's stays, which "Today's places" draws too: how many there are, and since when the child is where they are.
    val travelVm: TravelHistoryViewModel = hiltViewModel()
    val still = rememberReducedMotion()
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
    val protectionVm: ProtectionViewModel = hiltViewModel()
    val protection by protectionVm.settings.collectAsStateWithLifecycle()
    val pendingVm: PendingAppsViewModel = hiltViewModel()
    val pendingApps by pendingVm.pending.collectAsStateWithLifecycle()
    val focusVm: FocusViewModel = hiltViewModel()
    val focusZones by focusVm.zones.collectAsStateWithLifecycle()
    val focus by focusVm.settings.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    var showRingSheet by remember { mutableStateOf(false) }
    // Ring was dropped on the child's figure: the sheet opens already ringing.
    var ringNow by remember { mutableStateOf(false) }
    var showFocusSheet by remember { mutableStateOf(false) }
    var showChildSheet by remember { mutableStateOf(false) }
    var showCharacterSheet by remember { mutableStateOf(false) }
    val nameAndPicture: () -> Unit = onOpenFamilyPage ?: { showCharacterSheet = true }
    val summaryVm: ChildSummaryViewModel = hiltViewModel()
    val summary by summaryVm.summary.collectAsStateWithLifecycle()
    val grants by summaryVm.grants.collectAsStateWithLifecycle()
    var showCloseSheet by remember { mutableStateOf(false) }
    fun say(text: String) = OkToasts.show(text)
    val screenshotVm: ScreenshotViewModel = hiltViewModel()
    // Closes this child's apps on every device of theirs (0 opens them), said with Undo, which puts back what each had before.
    val setClosed: (Long, CloseFor?) -> Unit = { until, howLong ->
        val key = kidKeyOf(selectedId)
        val closed = howLong?.let { closedText(setOf(key), listOf(HomeKid(key, childName, selectedId, emptyList())), it) }
        summaryVm.closeApps(phonesOf(selectedId), until) { ok ->
            when {
                !ok -> str(R.string.p_that_didnt_go_through_try_again)
                closed != null -> closed
                else -> str(R.string.p_x_s_apps_are_open_again, childName)
            }
        }
    }
    // An action picked up from its tile and let go on the child's figure is done at once, as on Home.
    val drag = remember { ActionDrag() }
    val drop: (QuickAction) -> Unit = { action ->
        when (action.sheet) {
            HomeSheet.RING -> {
                ringNow = true
                showRingSheet = true
            }
            HomeSheet.SCREEN -> screenshotVm.request()
            HomeSheet.CLOSE -> when (closeDrop(summary, grants, action.opens)) {
                CloseDrop.ASK -> showCloseSheet = true
                CloseDrop.OPEN -> setClosed(0L, null)
                CloseDrop.CLOSE -> setClosed(closeUntil(CloseFor.HOUR, ZonedDateTime.now()), CloseFor.HOUR)
            }
            HomeSheet.GIVE, HomeSheet.NONE -> Unit
        }
    }
    val characterVm: ChildCharacterViewModel = hiltViewModel()
    val scope = rememberCoroutineScope()
    val shellNav = LocalShellNav.current
    // The same rows, and the same switch, as the Apps list.
    val usageVm: UsageViewModel = hiltViewModel()
    val apps by usageVm.uiState.collectAsStateWithLifecycle()
    val allowedUntil by usageVm.allowedUntil.collectAsStateWithLifecycle()
    // What a switch did ("YouTube is closed"), with its Undo when it has one, as on the Apps list.
    LaunchedEffect(usageVm) {
        usageVm.notices.collect { OkToasts.show(it.message, it.undo?.let { str(R.string.p_undo) }, it.undo) }
    }
    val locksVm: ChildLocksViewModel = hiltViewModel()
    val ownRules by locksVm.locks.collectAsStateWithLifecycle()
    val quickVm: QuickSetupViewModel = hiltViewModel()
    LaunchedEffect(selectedId) { quickVm.show(selectedId) }
    val quick by quickVm.state.collectAsStateWithLifecycle()
    var showQuickSetup by rememberSaveable { mutableStateOf(false) }
    // The walk-through opens the children and Focus sheets for their steps, and
    // pages through the dashboard to find cards further down.
    TourScene("home.sheet") { showChildSheet = it }
    TourScene("home.focus") { showFocusSheet = it }
    val computer = onComputer
    val listState = rememberLazyListState()
    TourScroller(listState)
    // Held by the page, not by the cover: the cover leaves the list when it is scrolled away, and the map stays made.
    val streets = rememberStreetMap(onOpenMap)
    val mapStyleVm: MapStyleViewModel = hiltViewModel()
    val mapStyle by mapStyleVm.style.collectAsStateWithLifecycle()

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
                // One white sheet from the summary down, as the cover's sheet is.
                .background(AppTheme.colors.card),
            contentPadding = PaddingValues(bottom = Spacing.lg + LocalBottomBarInset.current),
        ) {
            // The cover with the streets around the child, and the summary sheet that rises over it.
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
                    noPlace = computer,
                )
                val others = childNames.filter { it.first != selectedId }
                val day by travelVm.day.collectAsStateWithLifecycle()
                Column {
                    ChildCover(
                        state = CoverState(
                            name = childName,
                            childKey = kidKeyOf(selectedId),
                            place = placeLine(where),
                            status = coverStatus(state, sinceMillis(day).takeIf { childLocation != null }),
                            others = others.map { kidKeyOf(it.first) to it.second },
                            waitingAsks = ownAsks,
                            othersWaiting = otherAsks,
                            here = childLocation?.let { MapPoint(it.latitude, it.longitude) },
                            loading = state.loading,
                            presence = Presence.of(state.lastSeenMillis, state.permissions),
                        ),
                        streets = streets,
                        style = mapStyle,
                        onOpenMap = onOpenMap,
                        onBack = onBack,
                        // With one brother or sister the pill goes straight to them.
                        onSwitch = { others.singleOrNull()?.let { onSelectChild(it.first) } ?: run { showChildSheet = true } },
                        onOpenAlerts = onOpenAlerts,
                        onPicture = nameAndPicture,
                        drag = drag,
                    )
                    ChildSummarySheet(
                        childName = childName,
                        summary = summary,
                        grants = grants,
                        placesToday = day.stops.size.takeIf { !day.loading },
                        bedtime = focus?.bedtime?.let { if (it.enabled) clock(it.startMinute) else str(R.string.p_off) },
                        weekMinutes = weekMinutes.takeIf { it.isNotEmpty() }?.sum(),
                        // Not before this device's day has been read: "0m" would not be true.
                        usedMinutes = state.screenTimeMinutes.takeIf { !state.loading },
                        top = {
                            WaitingAsks(
                                asks = waiting,
                                childName = childName,
                                childKey = kidKeyOf(selectedId),
                                onAnswer = { ask, allow -> alertsVm.answerHere(ask, childName, allow) },
                                onOpen = { ask -> onOpenAsk(ask.childId.ifBlank { selectedId }, ask.id) },
                            )
                        },
                        actions = SummaryActions(
                            openApp = onOpenApp,
                            openApps = { onOpenApp("") },
                            ring = {
                                ringNow = false
                                showRingSheet = true
                            },
                            give = { app, minutes ->
                                summaryVm.give(app, minutes) { ok ->
                                    if (ok) {
                                        // "15 more minutes of Roblox", with Undo: it takes the same minutes back off.
                                        OkToasts.show(str(R.string.qk_kid_x_more_minutes_of_x, minutes, app.label), str(R.string.p_undo)) {
                                            summaryVm.shorten(app, minutes) { taken -> say(putBack(taken != null && taken > 0)) }
                                        }
                                    } else {
                                        say(str(R.string.p_that_didnt_go_through_try_again))
                                    }
                                }
                            },
                            closeApps = { showCloseSheet = true },
                            // The page stays where it is; the picture opens over it when the device has sent it.
                            seeScreen = { screenshotVm.request() },
                            openPhone = onOpenPhone,
                            // The Map's replay of this child's day, as the design's "Places, 4 today" tile opens it.
                            openPlaces = onReplayDay,
                            // Bedtime is a page of its own; the old sheet only opens for the walk-through's steps.
                            openBedtime = shellNav.openBedtime,
                            openShots = onOpenShots,
                            // "This week" stays on the page: it glides down until "Last 7 days" is in the middle.
                            openWeek = { scope.launch { listState.scrollToKey("week", centre = true, still = still) } },
                            shorten = { app ->
                                summaryVm.shorten(app) { taken ->
                                    when {
                                        taken == null -> say(str(R.string.p_that_didnt_go_through_try_again))
                                        // "15 minutes less of Roblox", with Undo: it gives the same minutes again.
                                        taken > 0 -> {
                                            val less = str(R.string.qk_kid_x_minutes_less_of_x, taken, app.label)
                                            OkToasts.show(less, str(R.string.p_undo)) {
                                                summaryVm.give(app, taken) { ok -> say(putBack(ok)) }
                                            }
                                        }
                                        else -> say(str(R.string.ph2_x_has_no_extra_time_of_x, childName, app.label))
                                    }
                                }
                            },
                            openAtBedtime = {
                                summaryVm.openAtBedtime { ok ->
                                    val done = str(R.string.ph2_x_s_apps_are_open_for_one_more_hour, childName)
                                    say(if (ok) done else str(R.string.p_that_didnt_go_through_try_again))
                                }
                            },
                            // "Set up in one minute", for a child with no limits: the same Quick setup as under "More".
                            quickSetup = quick?.takeIf { it.childId == selectedId }?.let { { showQuickSetup = true } },
                            drag = drag,
                            drop = drop,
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
            // Loading: no "offline" warning and no screen time from data that hasn't come yet.
            if (state.loading) {
                item(key = "loading") {
                    PawLoading(
                        label = str(R.string.p_loading_x_s_phone, childName),
                        modifier = Modifier.fillMaxWidth().padding(top = Spacing.lg),
                    )
                }
            }
            // Apps: the five that matter most today, each with its switch.
            if (!apps.loading && apps.rows.isNotEmpty()) {
                item(key = "apps") {
                    ChildApps(apps = apps, allowedUntil = allowedUntil, onOpenApp = onOpenApp, onSetOpen = usageVm::setOpen)
                }
            }
            // Needs a look: what is missing on the child's phone, and new apps waiting for the parent.
            val gaps = if (state.loading) emptyList() else state.permissions?.let { protectionGaps(it, uninstallWanted) }.orEmpty()
            if (!keyVerified || gaps.isNotEmpty() || pendingApps.isNotEmpty()) {
                item(key = "look") { SheetLabel(str(R.string.px_needs_a_look), Modifier.padding(horizontal = SHEET_SIDE)) }
            }
            if (!keyVerified) {
                item(key = "verify") {
                    VerifyConnectionBanner(
                        childName = state.childName,
                        onVerify = onVerifyConnection,
                        modifier = Modifier.padding(horizontal = SHEET_SIDE).tourTarget("home.verify"),
                    )
                }
            }
            if (gaps.isNotEmpty()) {
                item(key = "protectionIncomplete") {
                    GapRows(
                        childName = state.childName,
                        gaps = gaps,
                        onRequest = { viewModel.requestPermission(it) },
                        modifier = Modifier.padding(horizontal = SHEET_SIDE).tourTarget("home.protectionIncomplete"),
                    )
                }
            }
            // New apps to review.
            if (pendingApps.isNotEmpty()) {
                item(key = "pending") {
                    Box(Modifier.padding(horizontal = SHEET_SIDE).padding(bottom = SECTION_GAP).tourTarget("home.pendingApps")) {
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
            if (!state.loading && !computer) item(key = "locationHealth") { LocationHealthSection(viewModel, state, onOpenPhone) }
            // Last 7 days: today against yesterday in a sentence, then the week's bars.
            if (!state.loading) {
                item(key = "week") {
                    Column(Modifier.padding(horizontal = SHEET_SIDE).padding(bottom = SECTION_GAP).tourTarget("home.week")) {
                        SheetLabel(str(R.string.py_last_7_days), gap = 2.dp)
                        val yesterday = if (weekly.size >= 2) weekly[weekly.lastIndex - 1].minutes else null
                        SheetSentence(weekSentence(state.screenTimeMinutes, yesterday), Modifier.padding(bottom = Spacing.sm))
                        if (weekly.any { it.minutes > 0 }) WeeklyTrendChart(weekly)
                    }
                }
            }
            // Today's places: where the child has stayed today, with the way to replay the day on the Map.
            if (!state.loading && !computer) {
                item(key = "places") {
                    val here by viewModel.childLocation.collectAsStateWithLifecycle()
                    Column {
                        TodayPlaces(kidKeyOf(selectedId), onReplayDay)
                        // Where the child is, in numbers; a tap opens the Map on them.
                        here?.let { PlaceCoordinates(it.latitude, it.longitude, onOpenMap, COORDINATES) }
                    }
                }
            }
            // Screenshots: the latest few in a strip.
            item(key = "screen") {
                ScreenshotSection(onSeeAll = onOpenShots, modifier = Modifier.padding(horizontal = SHEET_SIDE))
            }
            // More: the child's own rules, Locate now, Name and picture, Quick setup.
            item(key = "more") {
                ChildMore(
                    childName = childName,
                    ownRules = ownRules?.size,
                    actions = MoreActions(
                        openOwnRules = onOpenChildLocks,
                        openWebsites = onOpenWebsites,
                        locate = {
                            viewModel.refresh()
                            say(str(R.string.px_asking_where_x_is, childName))
                        },
                        nameAndPicture = nameAndPicture,
                        quickSetup = quick?.let { { showQuickSetup = true } },
                    ),
                )
            }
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
                    .background(AppTheme.colors.card),
            )
        }
        HeldAction(drag, listOf(HomeKid(kidKeyOf(selectedId), childName, selectedId, emptyList())))
    }

    if (showCharacterSheet) {
        val key = kidKeyOf(selectedId)
        CharacterSheet(
            childName = childName,
            childKey = key,
            current = childCharacterOf(key),
            hasPhoto = LocalChildPhotos.current[key] != null,
            onPick = { characterVm.pick(key, it, phonesOf(selectedId)) },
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

    SeeScreenWatch(screenshotVm)
    // A tapped action springs back to its tile over the sheet it opened.
    CompositionLocalProvider(LocalHeldOverSheet provides drag) {
        if (showCloseSheet) {
            val key = kidKeyOf(selectedId)
            CloseAppsSheet(
                kids = listOf(HomeKid(key, childName, selectedId, phonesOf(selectedId).map { HomePhone(it, "") })),
                // Bedtime is this device's: "one more hour" goes to it alone, and only once it is known not to be given yet.
                live = mapOf(
                    key to HomeLive(
                        focus = summary?.focus,
                        devices = listOf(DeviceLive(selectedId, "", focus = summary?.focus)),
                        stayUp = grants?.let { if (it.stayUp) setOf(selectedId) else emptySet() },
                    ),
                ),
                onOpenAtBedtime = {
                    showCloseSheet = false
                    summaryVm.openAtBedtime { ok ->
                        val done = str(R.string.ph2_x_s_apps_are_open_for_one_more_hour, childName)
                        say(if (ok) done else str(R.string.p_that_didnt_go_through_try_again))
                    }
                },
                onDismiss = { showCloseSheet = false },
                onClose = { _, until, howLong ->
                    showCloseSheet = false
                    setClosed(until, howLong)
                },
            )
        }
        if (showRingSheet) {
            // The same sheet as Home's Ring, for this one child and the device shown.
            RingSheet(
                kids = listOf(
                    HomeKid(kidKeyOf(selectedId), childName, selectedId, listOf(HomePhone(selectedId, "", LocalDeviceKind.current))),
                ),
                onDismiss = { showRingSheet = false },
                // The sheet stays open and says that it rings, with "Stop ringing"; "Done" closes it.
                onRing = { _, message, _ -> viewModel.ringDevice(message) },
                startRinging = ringNow,
                follow = remember(viewModel) {
                    RingFollow(answered = { _, _ -> viewModel.ringAnswered() }, stop = { _, _, onDone -> viewModel.stopRing(onDone) })
                },
            )
        }
    }

    val quickState = quick
    if (showQuickSetup && quickState != null) {
        val done: (Boolean) -> Unit = { ok ->
            say(if (ok) str(R.string.p_x_s_first_rules_are_set, childName) else str(R.string.p_some_of_it_didnt_go_through_check))
        }
        QuickSetupSheet(
            childName = childName,
            state = quickState,
            siblings = childNames.filter { it.first != selectedId }.map { ChildChoice(it.first, kidKeyOf(it.first), it.second) },
            onUse = { answers -> showQuickSetup = false; quickVm.use(answers, done) },
            onCopy = { other -> showQuickSetup = false; quickVm.copyFrom(other.id, done) },
            onDismiss = { showQuickSetup = false },
        )
    }

    if (showFocusSheet) {
        FocusSheet(focusVm, focus, focusZones, state.childName, onDismiss = { showFocusSheet = false })
    }
}

/**
 * Since when the child has been where they are ("since 4:46 PM"), while their phone answers; the
 * line under it says whether it does.
 */
private fun coverStatus(state: OverviewUiState, since: Long?): String = when {
    state.loading -> ""
    state.online && since != null -> str(R.string.qk_kid_since_x, timeLabel(since))
    else -> ""
}

/**
 * When the child came to where they are now: the start of today's latest stay, while they are still
 * at it (the day lists where they are now as its own stop once they have moved on). Null while the
 * day is being read, on a day with no stay, and once they have left the last one.
 */
internal fun sinceMillis(day: TravelHistoryUiState): Long? =
    day.stops.firstOrNull()?.takeIf { !day.loading && !it.current }?.stop?.arrivalMillis?.takeIf { it > 0L }

/** What Undo says: "Put back", or that it did not go through. */
private fun putBack(done: Boolean): String = str(if (done) R.string.pw_put_back else R.string.p_that_didnt_go_through_try_again)

/**
 * Scrolls until the item with [key] is on screen; with [centre], on until it stands in the middle
 * of the page. It glides, a page at a time, unless motion is reduced ([still]).
 */
private suspend fun LazyListState.scrollToKey(key: Any, centre: Boolean = false, still: Boolean = false) {
    var pages = 0
    while (layoutInfo.visibleItemsInfo.none { it.key == key } && pages++ < MOST_PAGES) {
        val page = (layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset) * PAGE_PART
        val moved = if (still) scrollBy(page) else animateScrollBy(page, tween(PAGE_MS, easing = LinearEasing))
        if (moved == 0f) return
    }
    val item = layoutInfo.visibleItemsInfo.firstOrNull { it.key == key } ?: return
    val to = if (centre) (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset - item.size) / 2 else 0
    val by = (item.offset - to).toFloat()
    if (still) scrollBy(by) else animateScrollBy(by, tween(SETTLE_MS))
}

/** How much of a page one glide covers, how long it and the last settling take, and how many pages at most. */
private const val PAGE_PART = 0.8f
private const val PAGE_MS = 160
private const val SETTLE_MS = 320
private const val MOST_PAGES = 12

/** The coordinates stand well under the day's strip. */
private val COORDINATES = Modifier.padding(horizontal = SHEET_SIDE).padding(top = 16.dp)

/** The room under the week's bars, and under a card of "Needs a look". */
private val SECTION_GAP = 12.dp

/** Past this many pixels the cover's map has left the status bar. */
private const val COVER_SCROLL = 500
