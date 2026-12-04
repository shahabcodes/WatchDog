package com.shahaabapps.watchdog.feature.overview

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Accessibility
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.Whatshot
import kotlin.math.roundToInt
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.Surface
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.model.ChildLocation
import com.shahaabapps.core.model.PIN_MAX_LEN
import com.shahaabapps.core.model.PIN_MIN_LEN
import androidx.compose.ui.text.input.KeyboardType
import com.shahaabapps.core.ui.components.AppIcon
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.CupertinoListRow
import com.shahaabapps.core.ui.components.SectionHeader
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.components.CupertinoSwitch
import com.shahaabapps.core.ui.components.CupertinoTextButton
import com.shahaabapps.core.ui.components.CupertinoTextField
import com.shahaabapps.core.ui.components.StatusChip
import com.shahaabapps.core.ui.theme.AppFonts
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.TourLayer
import com.shahaabapps.core.ui.tour.TourScene
import com.shahaabapps.core.ui.tour.TourScroller
import com.shahaabapps.core.ui.tour.tourTarget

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
    childLocksViewModel: com.shahaabapps.watchdog.feature.childlocks.ChildLocksViewModel = hiltViewModel(),
    mapStyleViewModel: com.shahaabapps.watchdog.util.MapStyleViewModel = hiltViewModel(),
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
    val protectionVm: com.shahaabapps.watchdog.feature.protection.ProtectionViewModel = hiltViewModel()
    val protection by protectionVm.settings.collectAsStateWithLifecycle()
    val protectionAlerts by protectionVm.alerts.collectAsStateWithLifecycle()
    val pendingVm: com.shahaabapps.watchdog.feature.protection.PendingAppsViewModel = hiltViewModel()
    val pendingApps by pendingVm.pending.collectAsStateWithLifecycle()
    val focusVm: com.shahaabapps.watchdog.feature.focus.FocusViewModel = hiltViewModel()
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
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    TourScroller(listState)

    androidx.compose.material3.pulltorefresh.PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = { viewModel.refresh() },
        modifier = modifier.fillMaxSize(),
    ) {
    // LazyColumn so off-screen sections don't all compose on first load.
    androidx.compose.foundation.lazy.LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.colors.groupedBackground),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = Spacing.sm),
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
            androidx.compose.runtime.CompositionLocalProvider(LocalOtherAsks provides otherAsks) {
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
                DashSection("Screen", guide = com.shahaabapps.watchdog.feature.guide.FeatureGuides.SCREENSHOTS) {
                    com.shahaabapps.watchdog.feature.screenshot.ScreenshotSection()
                }
            }
        }
        // Focus times.
        item(key = "focus") {
            Box(Modifier.padding(horizontal = Spacing.lg).tourTarget("home.focusCard")) {
                DashSection("Focus times") {
                    com.shahaabapps.watchdog.feature.focus.FocusCard(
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
                                subtitle = added.take(2).joinToString(", ") { com.shahaabapps.core.model.ChildLocks.describe(it.lock).first } +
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
                                add(when (trackingMode) { com.shahaabapps.core.model.TrackingMode.SAVER -> "Saver"; com.shahaabapps.core.model.TrackingMode.ADAPTIVE -> "Balanced"; com.shahaabapps.core.model.TrackingMode.HIGH -> "High" } + " tracking")
                                add(if (missingPerms == 0) "permissions OK" else if (missingPerms == 1) "1 permission missing" else "$missingPerms permissions missing")
                            }.joinToString(" · "),
                            leadingIcon = Icons.Filled.PhoneAndroid,
                            showDivider = false,
                            onClick = onOpenPhone,
                            trailing = { com.shahaabapps.core.ui.components.CupertinoDisclosure() },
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
    val scrolled by androidx.compose.runtime.remember {
        androidx.compose.runtime.derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 200 }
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
        // Unsaved changes: dragging down, tapping outside or Back asks before
        // closing (dragging past the top used to drop a typed PIN silently).
        var protectionDirty by remember { mutableStateOf(false) }
        var askDiscard by remember { mutableStateOf(false) }
        val sheetState = rememberModalBottomSheetState(
            skipPartiallyExpanded = true,
            confirmValueChange = { value ->
                if (value == androidx.compose.material3.SheetValue.Hidden && protectionDirty) {
                    askDiscard = true
                    false
                } else true
            },
        )
        if (askDiscard) {
            com.shahaabapps.core.ui.components.ConfirmDialog(
                title = "Discard changes?",
                message = "Your changes to Protection haven't been saved.",
                confirmText = "Discard",
                cancelText = "Keep editing",
                onConfirm = { askDiscard = false; protectionDirty = false; showProtectionSheet = false },
                onDismiss = { askDiscard = false },
            )
        }
        ModalBottomSheet(
            onDismissRequest = { if (protectionDirty) askDiscard = true else showProtectionSheet = false },
            sheetState = sheetState,
            // Back skipped the check above and dropped the changes.
            properties = androidx.compose.material3.ModalBottomSheetProperties(shouldDismissOnBackPress = !protectionDirty),
        ) {
            androidx.activity.compose.BackHandler(enabled = protectionDirty) { askDiscard = true }
            TourLayer()
            ProtectionEditor(
                initialAlerts = protectionAlerts,
                initial = protection,
                onDirtyChange = { protectionDirty = it },
                onOpenInstallGuard = {
                    // Leaving for another screen drops unsaved changes, as closing does.
                    if (protectionDirty) askDiscard = true else { showProtectionSheet = false; onOpenInstallGuard() }
                },
                onSave = { uninstallBlocked, blockNewApps, newAppsBlocked, lockSettings, multiWindowBlock, newPin, alerts ->
                    protectionVm.save(uninstallBlocked, blockNewApps, lockSettings, multiWindowBlock, newPin, alerts, newAppsBlocked)
                    showProtectionSheet = false
                },
            )
        }
    }

    if (showFocusSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { showFocusSheet = false }, sheetState = sheetState) {
            TourLayer()
            val focusApps by focusVm.installedApps.collectAsStateWithLifecycle()
            com.shahaabapps.watchdog.feature.focus.FocusEditor(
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

/**
 * Full-bleed hero: the live map fills the top of the screen (behind the status
 * bar) with the name pill and notifications bell overlaid on top, and the
 * place/battery status over a bottom scrim.
 */
/**
 * One-time prompt to finish securing an existing link: re-scan the child's QR so
 * the parent pins its key out-of-band. Shown until the child's key is verified.
 */
@Composable
private fun VerifyConnectionBanner(
    childName: String,
    onVerify: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = AppTheme.colors.accent.copy(alpha = 0.12f),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(Spacing.md),
        ) {
            Icon(
                Icons.Filled.Lock,
                contentDescription = null,
                tint = AppTheme.colors.accent,
            )
            Column(modifier = Modifier.weight(1f).padding(horizontal = Spacing.md)) {
                Text(
                    "Verify ${phoneOf(childName)}",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    "Scan the code in Shield (Settings → Show secure code) so only you can read what it sends.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppTheme.colors.secondaryLabel,
                )
            }
            androidx.compose.material3.Button(onClick = onVerify) { Text("Verify") }
        }
    }
}

@Composable
private fun HomeHero(
    location: ChildLocation?,
    place: String?,
    online: Boolean,
    lastSeenMillis: Long,
    batteryPercent: Int,
    childName: String,
    avatarSeed: String,
    waitingAsks: Int,
    mapStyle: com.shahaabapps.watchdog.util.MapStyle,
    onOpenSwitcher: () -> Unit,
    onOpenAlerts: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenMap: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(320.dp)
            .tourTarget("home.hero")
            .clip(RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp))
            .clickable(onClick = onOpenMap),
    ) {
        if (location != null) {
            // Round to ~1 m so GPS jitter doesn't keep re-rendering the GL snapshot.
            com.shahaabapps.watchdog.util.OpenFreeMapSnapshot(
                lat = kotlin.math.round(location.latitude * 100_000) / 100_000,
                lng = kotlin.math.round(location.longitude * 100_000) / 100_000,
                zoom = 18.5,
                dotColor = AppTheme.colors.accent,
                style = mapStyle,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                modifier = Modifier.fillMaxSize().background(AppTheme.colors.separator.copy(alpha = 0.3f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.LocationOff, contentDescription = null, tint = AppTheme.colors.secondaryLabel)
            }
        }
        // Bottom scrim so the white status text stays legible over the map.
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(150.dp)
                .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)),
                    ),
                ),
        )
        // Overlaid name pill + notifications bell.
        HomeTopRow(
            childName = childName,
            avatarSeed = avatarSeed,
            waitingAsks = waitingAsks,
            onOpenSwitcher = onOpenSwitcher,
            onOpenAlerts = onOpenAlerts,
            onOpenSettings = onOpenSettings,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = Spacing.lg, vertical = Spacing.sm),
        )
        // Status overlay.
        Column(modifier = Modifier.align(Alignment.BottomStart).padding(Spacing.lg).tourTarget("home.status")) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(8.dp).clip(CircleShape)
                        .background(if (online) AppTheme.colors.success else Color.White.copy(alpha = 0.7f)),
                )
                Spacer(Modifier.width(6.dp))
                // "Online" beside "updated 26 min ago" read as a contradiction:
                // offline now says when the phone was last heard from.
                Text(
                    when {
                        online -> "Online"
                        lastSeenMillis > 0 -> "Last seen ${relativeTime(lastSeenMillis)}"
                        else -> "Offline"
                    },
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Text(
                when {
                    place != null -> "At $place"
                    location != null -> "Outside known areas"
                    else -> "Location unknown"
                },
                color = Color.White,
                fontFamily = AppFonts.display,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.5).sp,
            )
            val sub = buildString {
                if (batteryPercent > 0) append("$batteryPercent% battery")
                location?.let {
                    if (isNotEmpty()) append(" · ")
                    val age = System.currentTimeMillis() - it.timestampMillis
                    append(if (age > STALE_LOCATION_MS) "location from ${relativeTime(it.timestampMillis)}" else "updated ${relativeTime(it.timestampMillis)}")
                }
            }
            if (sub.isNotBlank()) {
                Text(sub, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun HomeTopRow(
    childName: String,
    avatarSeed: String,
    waitingAsks: Int,
    onOpenSwitcher: () -> Unit,
    onOpenAlerts: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier.fillMaxWidth(),
    ) {
        // Avatar + name pill; tap to switch child or add another. It shrinks for a
        // long name (which used to push the bell off the screen).
        Surface(
            shape = CircleShape,
            color = AppTheme.colors.card,
            border = androidx.compose.foundation.BorderStroke(1.dp, AppTheme.colors.separator),
            modifier = Modifier.weight(1f, fill = false).tourTarget("home.switcher").clip(CircleShape).clickable(onClick = onOpenSwitcher),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.height(48.dp).padding(start = 6.dp, end = 14.dp),
            ) {
                com.shahaabapps.core.ui.components.Avatar(name = childName, photoUrl = null, size = 36.dp, childId = avatarSeed)
                Spacer(Modifier.width(10.dp))
                Text(
                    childName,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(6.dp))
                Icon(Icons.Filled.ArrowDropDown, contentDescription = "Switch child", tint = AppTheme.colors.secondaryLabel)
                if (LocalOtherAsks.current > 0) {
                    // Another child has an ask waiting.
                    Box(
                        Modifier.padding(start = 2.dp).size(10.dp).clip(CircleShape).background(AppTheme.colors.destructive)
                            .then(Modifier.androidxSemantics("Another child is asking for something")),
                    )
                }
            }
        }
        // Settings (reachable only through the child switcher before) and the bell, together at the end.
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 12.dp)) {
        // This screen's live guide.
        com.shahaabapps.watchdog.feature.guide.ShowMeHowButton(com.shahaabapps.watchdog.feature.guide.FeatureGuides.DASHBOARD, onMap = true)
        Spacer(Modifier.width(8.dp))
        Surface(
            shape = CircleShape,
            color = AppTheme.colors.card,
            border = androidx.compose.foundation.BorderStroke(1.dp, AppTheme.colors.separator),
            modifier = Modifier.size(48.dp).tourTarget("home.settings").clickable(onClick = onOpenSettings),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Settings, contentDescription = "Settings", tint = MaterialTheme.colorScheme.onBackground)
            }
        }
        Spacer(Modifier.width(8.dp))
        // Notifications bell; the dot shows only while this child has an ask
        // waiting (it was always drawn, so parents learned to ignore it).
        Box {
            Surface(
                shape = CircleShape,
                color = AppTheme.colors.card,
                border = androidx.compose.foundation.BorderStroke(1.dp, AppTheme.colors.separator),
                modifier = Modifier.size(48.dp).tourTarget("home.bell").clickable(onClick = onOpenAlerts),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Filled.Notifications,
                        contentDescription = when (waitingAsks) {
                            0 -> "Notifications"
                            1 -> "Notifications, 1 ask waiting"
                            else -> "Notifications, $waitingAsks asks waiting"
                        },
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }
            if (waitingAsks > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 10.dp, end = 11.dp)
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(AppTheme.colors.destructive)
                        .border(2.dp, AppTheme.colors.card, CircleShape),
                )
            }
        }
        }
    }
}

/** Bottom-sheet child switcher: switch between children or add another. */
@Composable
private fun ChildSwitcherSheet(
    childNames: List<Pair<String, String>>,
    kidKeyOf: (String) -> String = { it },
    pendingCounts: Map<String, Int> = emptyMap(),
    selectedId: String,
    onSelectChild: (String) -> Unit,
    onAddChild: () -> Unit,
    onManage: () -> Unit,
    onOpenGuide: () -> Unit,
    onSettings: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.lg)
            .padding(bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Text(
            "Your children",
            fontFamily = AppFonts.display,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(bottom = Spacing.xs),
        )
        childNames.forEachIndexed { index, (id, name) ->
            val selected = id == selectedId
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (selected) AppTheme.colors.accent.copy(alpha = 0.10f) else AppTheme.colors.card,
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    if (selected) AppTheme.colors.accent else AppTheme.colors.separator,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (index == 0) Modifier.tourTarget("sheet.child") else Modifier)
                    .clickable { onSelectChild(id) },
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    com.shahaabapps.core.ui.components.Avatar(name = name.ifBlank { "Child" }, photoUrl = null, size = 40.dp, childId = kidKeyOf(id))
                    Spacer(Modifier.width(12.dp))
                    Text(
                        name.ifBlank { "Child" },
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    val asks = pendingCounts[id] ?: 0
                    if (asks > 0) {
                        Text(
                            if (asks == 1) "1 ask" else "$asks asks",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(end = 8.dp).clip(RoundedCornerShape(50))
                                .background(AppTheme.colors.destructive).padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                    if (selected) {
                        Icon(Icons.Filled.Check, contentDescription = "Current", tint = AppTheme.colors.accent)
                    }
                }
            }
        }
        // Add child
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = AppTheme.colors.card,
            border = androidx.compose.foundation.BorderStroke(1.dp, AppTheme.colors.separator),
            modifier = Modifier.fillMaxWidth().tourTarget("sheet.add").clickable(onClick = onAddChild),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(40.dp).clip(CircleShape)
                        .background(AppTheme.colors.accent.copy(alpha = 0.16f)),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = AppTheme.colors.accent)
                }
                Spacer(Modifier.width(12.dp))
                Text("Add child", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(Spacing.xs))
        // Manage children: parents, restore a reinstalled phone, remove
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .tourTarget("sheet.manage")
                .clip(RoundedCornerShape(18.dp))
                .clickable(onClick = onManage)
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Icon(Icons.Filled.Group, contentDescription = null, tint = AppTheme.colors.secondaryLabel)
            Spacer(Modifier.width(12.dp))
            Text("Manage children", style = MaterialTheme.typography.bodyLarge, color = AppTheme.colors.secondaryLabel)
        }
        // App guide: the walk-through of every control
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .tourTarget("sheet.guide")
                .clip(RoundedCornerShape(18.dp))
                .clickable(onClick = onOpenGuide)
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, tint = AppTheme.colors.secondaryLabel)
            Spacer(Modifier.width(12.dp))
            Text("App guide", style = MaterialTheme.typography.bodyLarge, color = AppTheme.colors.secondaryLabel)
        }
        // Settings
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .tourTarget("sheet.settings")
                .clip(RoundedCornerShape(18.dp))
                .clickable(onClick = onSettings)
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Icon(Icons.Filled.Settings, contentDescription = null, tint = AppTheme.colors.secondaryLabel)
            Spacer(Modifier.width(12.dp))
            Text("Settings", style = MaterialTheme.typography.bodyLarge, color = AppTheme.colors.secondaryLabel)
        }
        // Sign out lives in Settings: it sat a thumb away from the child list here.
    }
}

@Composable
private fun StatusHero(
    location: ChildLocation?,
    place: String?,
    online: Boolean,
    batteryPercent: Int,
    deviceModel: String,
    onOpenMap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    androidx.compose.material3.Surface(
        shape = RoundedCornerShape(26.dp),
        color = AppTheme.colors.card,
        shadowElevation = 2.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, AppTheme.colors.separator),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .clickable(onClick = onOpenMap),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp),
                contentAlignment = Alignment.TopStart,
            ) {
                if (location != null) {
                    com.shahaabapps.watchdog.util.OpenFreeMapSnapshot(
                        lat = location.latitude,
                        lng = location.longitude,
                        zoom = 17.5,
                        dotColor = AppTheme.colors.accent,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize().background(AppTheme.colors.separator.copy(alpha = 0.3f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.LocationOff, contentDescription = null, tint = AppTheme.colors.secondaryLabel)
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .padding(10.dp)
                        .clip(RoundedCornerShape(50))
                        .background(AppTheme.colors.card)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Box(
                        modifier = Modifier.size(8.dp).clip(CircleShape)
                            .background(if (online) AppTheme.colors.success else AppTheme.colors.secondaryLabel),
                    )
                    Text(
                        if (online) "Online" else "Offline",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }
            }
            Column(modifier = Modifier.padding(16.dp)) {
                val headline = when {
                    place != null -> "At $place"
                    location != null -> "Outside known areas"
                    else -> "Location unknown"
                }
                Text(
                    headline,
                    style = MaterialTheme.typography.headlineMedium,
                )
                val sub = buildString {
                    append(if (online) "Online" else "Offline")
                    if (batteryPercent > 0) append(" · $batteryPercent% battery")
                    location?.let {
                        append(" · updated ${relativeTime(it.timestampMillis)}")
                    }
                }
                if (sub.isNotBlank()) {
                    Text(sub, style = MaterialTheme.typography.bodySmall, color = AppTheme.colors.secondaryLabel)
                }
            }
        }
    }
}

/** Four quick-action tiles, all the same weight (Ring, the loudest action, used to stand out as if it were on). */
@Composable
private fun QuickActions(
    onRing: () -> Unit,
    onLocate: () -> Unit,
    onRefresh: () -> Unit,
    onFocus: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        QuickActionTile("Ring", Icons.Filled.NotificationsActive, onClick = onRing, modifier = Modifier.weight(1f).tourTarget("home.ring"))
        QuickActionTile("Locate", Icons.Filled.MyLocation, onClick = onLocate, modifier = Modifier.weight(1f).tourTarget("home.locate"))
        QuickActionTile("Refresh", Icons.Filled.Refresh, onClick = onRefresh, modifier = Modifier.weight(1f).tourTarget("home.refresh"))
        QuickActionTile("Focus times", Icons.Filled.Bedtime, onClick = onFocus, modifier = Modifier.weight(1f).tourTarget("home.focus"))
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
) {
    val bg = if (primary) AppTheme.colors.accent else AppTheme.colors.card
    val labelColor = if (primary) Color.White else MaterialTheme.colorScheme.onBackground
    val iconTint = if (primary) AppTheme.colors.gold else AppTheme.colors.accent
    Column(
        modifier = modifier
            .height(80.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .then(if (primary) Modifier else Modifier.border(1.dp, AppTheme.colors.separator, RoundedCornerShape(20.dp)))
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = iconTint)
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = labelColor, modifier = Modifier.padding(top = 8.dp))
    }
}

/** Screen-time card: big number, vs-yesterday delta, 7-day sparkline, stacked bar, app rows. */
@Composable
private fun ScreenTimeCard(totalMinutes: Int, yesterdayMinutes: Int?, weekMinutes: List<Int>, apps: List<AppUsageItem>) {
    CupertinoCard {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Screen time today", style = MaterialTheme.typography.bodySmall, color = AppTheme.colors.secondaryLabel)
                    Text(
                        formatDuration(totalMinutes),
                        fontFamily = com.shahaabapps.core.ui.theme.AppFonts.display,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 38.sp,
                        color = AppTheme.colors.accent,
                    )
                    yesterdayMinutes?.let { y ->
                        val diff = totalMinutes - y
                        val label = when {
                            diff == 0 -> "same as yesterday"
                            diff < 0 -> "${formatDuration(-diff)} less than yesterday"
                            else -> "${formatDuration(diff)} more than yesterday"
                        }
                        Text(label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = if (diff <= 0) AppTheme.colors.accent else AppTheme.colors.warn)
                    }
                }
                if (weekMinutes.any { it > 0 }) {
                    val max = (weekMinutes.maxOrNull() ?: 1).coerceAtLeast(1)
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.height(52.dp)) {
                        weekMinutes.forEachIndexed { i, m ->
                            val isToday = i == weekMinutes.lastIndex
                            Box(
                                modifier = Modifier
                                    .width(10.dp)
                                    .fillMaxHeight(fraction = (m.toFloat() / max).coerceIn(0.08f, 1f))
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (isToday) AppTheme.colors.accent else AppTheme.colors.separator),
                            )
                        }
                    }
                }
            }
            if (apps.isNotEmpty()) {
                val sumTop = apps.sumOf { it.minutes }
                val other = (totalMinutes - sumTop).coerceAtLeast(0)
                Row(modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(50))) {
                    apps.forEachIndexed { i, a ->
                        Box(modifier = Modifier.weight(a.minutes.toFloat().coerceAtLeast(0.01f)).fillMaxHeight().background(usageColor(i)))
                    }
                    if (other > 0) Box(modifier = Modifier.weight(other.toFloat()).fillMaxHeight().background(AppTheme.colors.separator.copy(alpha = 0.5f)))
                }
                apps.forEachIndexed { i, item ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(10.dp).clip(RoundedCornerShape(50)).background(usageColor(i)))
                        AppIcon(base64 = item.iconBase64, label = item.label, size = 28.dp, modifier = Modifier.padding(start = Spacing.sm))
                        Text(item.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = Spacing.sm))
                        Text(formatDuration(item.minutes), style = MaterialTheme.typography.bodySmall, color = AppTheme.colors.secondaryLabel)
                    }
                }
            } else {
                Text("No app usage recorded today yet.", style = MaterialTheme.typography.bodyMedium, color = AppTheme.colors.secondaryLabel)
            }
        }
    }
}

private data class BatteryInsight(val charge: Boolean, val text: String)

/** Plain-English battery insights from the hourly series: charge runs + heaviest drain. */
private fun batteryInsights(
    hourly: List<com.shahaabapps.core.model.BatterySample>,
    clock: java.text.SimpleDateFormat,
): List<BatteryInsight> {
    if (hourly.size < 2) return emptyList()
    fun t(ms: Long) = clock.format(java.util.Date(ms))
    val out = mutableListOf<BatteryInsight>()

    // Charge runs: a non-decreasing stretch with a net rise of at least 10%.
    var i = 0
    while (i < hourly.lastIndex) {
        if (hourly[i + 1].percent > hourly[i].percent) {
            var j = i
            while (j < hourly.lastIndex && hourly[j + 1].percent >= hourly[j].percent) j++
            val from = hourly[i].percent
            val to = hourly[j].percent
            if (to - from >= 10) {
                out += BatteryInsight(true, "On charge ${t(hourly[i].atMillis)}–${t(hourly[j].atMillis)} · $from% → $to%")
            }
            i = j
        } else {
            i++
        }
    }

    // Heaviest discharge between two consecutive readings.
    var maxDrop = 0
    var a: com.shahaabapps.core.model.BatterySample? = null
    var b: com.shahaabapps.core.model.BatterySample? = null
    for (k in 0 until hourly.lastIndex) {
        val d = hourly[k].percent - hourly[k + 1].percent
        if (d > maxDrop) { maxDrop = d; a = hourly[k]; b = hourly[k + 1] }
    }
    if (maxDrop >= 8 && a != null && b != null) {
        out += BatteryInsight(false, "Heaviest use ${t(a.atMillis)}–${t(b.atMillis)} · −$maxDrop%")
    }
    return out
}

/** Child device battery: level, charging/drain, last charge, and hourly history. */
@Composable
private fun BatteryCard(
    percentNow: Int,
    charging: Boolean,
    drainPerHour: Double,
    stats: com.shahaabapps.core.model.BatteryStats?,
) {
    // The heartbeat's reading can be missing (not readable yet) while the hourly
    // history has one: use the newest of those rather than "No recent reading".
    val percent = percentNow.takeIf { it > 0 }
        ?: stats?.hourly?.maxByOrNull { it.atMillis }
            ?.takeIf { System.currentTimeMillis() - it.atMillis < 3 * 60 * 60_000L }?.percent
        ?: 0
    val low = percent in 1..15 && !charging
    val valueColor = if (low) AppTheme.colors.destructive else AppTheme.colors.accent
    val status = when {
        charging && percent >= 100 -> "Charged"
        charging -> "Charging"
        drainPerHour > 0.5 -> "Draining about ${drainPerHour.roundToInt()}%/hr"
        percent > 0 -> "On battery"
        else -> "No recent reading"
    }
    val clock = remember { java.text.SimpleDateFormat("h a", java.util.Locale.getDefault()) }
    val insights = remember(stats?.hourly) { batteryInsights(stats?.hourly.orEmpty(), clock) }
    // Only the hourly "drainage by time" chart/list hides on collapse; the summary,
    // last-charge line and insights stay visible.
    val hasHourly = stats?.hourly?.isNotEmpty() == true
    var expanded by remember { mutableStateOf(false) }
    CupertinoCard {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = if (hasHourly) Modifier.clickable { expanded = !expanded } else Modifier,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(AppTheme.colors.accent.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (charging) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryStd,
                        contentDescription = null,
                        tint = AppTheme.colors.accent,
                    )
                }
                Column(modifier = Modifier.weight(1f).padding(start = Spacing.md)) {
                    Text(
                        if (percent > 0) "$percent%" else "—",
                        fontFamily = com.shahaabapps.core.ui.theme.AppFonts.display,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 30.sp,
                        color = valueColor,
                    )
                    Text(status, style = MaterialTheme.typography.bodyMedium, color = AppTheme.colors.secondaryLabel)
                }
                if (hasHourly) {
                    Icon(
                        if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (expanded) "Collapse" else "Expand",
                        tint = AppTheme.colors.secondaryLabel,
                    )
                }
            }
            // Last charge session.
            stats?.takeIf { it.lastChargeEndMillis > 0 }?.let { s ->
                val gained = (s.lastChargeToPercent - s.lastChargeFromPercent).coerceAtLeast(0)
                Text(
                    "Last charged ${relativeTime(s.lastChargeEndMillis)} · +$gained% (${s.lastChargeFromPercent}% → ${s.lastChargeToPercent}%)",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppTheme.colors.secondaryLabel,
                )
            }
            // Insights: heaviest-use window + charge sessions, from the hourly data.
            if (insights.isNotEmpty()) {
                insights.forEach { ins ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (ins.charge) Icons.Filled.BatteryChargingFull else Icons.Filled.TrendingDown,
                            contentDescription = null,
                            tint = if (ins.charge) AppTheme.colors.success else AppTheme.colors.warn,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            ins.text,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(start = Spacing.sm),
                        )
                    }
                }
            }
            // Hourly chart is always visible; the per-hour list is expand-only.
            stats?.hourly?.takeIf { it.isNotEmpty() }?.let { hourly ->
                Text(
                    "Battery level over the last ${hourly.size} ${if (hourly.size == 1) "hour" else "hours"}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = AppTheme.colors.accent,
                )
                Row(modifier = Modifier.fillMaxWidth().height(64.dp)) {
                    // Y-axis labels.
                    Column(
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier.fillMaxHeight().padding(end = 6.dp),
                    ) {
                        Text("100%", style = MaterialTheme.typography.labelSmall, color = AppTheme.colors.secondaryLabel)
                        Text("50%", style = MaterialTheme.typography.labelSmall, color = AppTheme.colors.secondaryLabel)
                        Text("0%", style = MaterialTheme.typography.labelSmall, color = AppTheme.colors.secondaryLabel)
                    }
                    // Bars.
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    ) {
                        hourly.forEach { sample ->
                            val chargingBar = sample.percent >= 100
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(fraction = (sample.percent / 100f).coerceIn(0.04f, 1f))
                                    .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                                    .background(
                                        when {
                                            sample.percent <= 15 -> AppTheme.colors.destructive
                                            chargingBar -> AppTheme.colors.success
                                            else -> AppTheme.colors.accent
                                        },
                                    ),
                            )
                        }
                    }
                }
                // Time axis: first reading → now.
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        clock.format(java.util.Date(hourly.first().atMillis)),
                        style = MaterialTheme.typography.labelSmall,
                        color = AppTheme.colors.secondaryLabel,
                    )
                    Text(
                        "now (${hourly.last().percent}%)",
                        style = MaterialTheme.typography.labelSmall,
                        color = AppTheme.colors.secondaryLabel,
                    )
                }
                // Readable per-hour list (newest first) — expand only.
                if (expanded) {
                    HorizontalDivider(color = AppTheme.colors.separator, modifier = Modifier.padding(top = 4.dp))
                    hourly.asReversed().forEachIndexed { i, sample ->
                        // chronological "previous" is the next item in the reversed list
                        val prev = hourly.asReversed().getOrNull(i + 1)
                        val delta = prev?.let { sample.percent - it.percent }
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                            Text(
                                clock.format(java.util.Date(sample.atMillis)),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                            if (delta != null && delta != 0) {
                                Text(
                                    if (delta > 0) "+$delta%" else "$delta%",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (delta > 0) AppTheme.colors.success else AppTheme.colors.secondaryLabel,
                                    modifier = Modifier.padding(end = Spacing.sm),
                                )
                            }
                            Text(
                                "${sample.percent}%",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (sample.percent <= 15) AppTheme.colors.destructive else AppTheme.colors.accent,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Battery temperature as tenths of °C → "25.3°C". */
private fun tempLabel(tenthsC: Int): String =
    String.format(java.util.Locale.getDefault(), "%.1f°C", tenthsC / 10f)

/** Child device temperature: current reading plus the hourly history, like Battery. */
@Composable
private fun TemperatureCard(currentTenthsC: Int, stats: com.shahaabapps.core.model.BatteryStats?) {
    // Prefer the fine-grained temperature series; fall back to the hourly battery
    // samples' temperature (older data) if the finer series isn't present yet.
    val samples = remember(stats?.temperatureHistory, stats?.hourly) {
        val fine = stats?.temperatureHistory.orEmpty().filter { it.tempTenthsC > 0 }
        fine.ifEmpty { stats?.hourly.orEmpty().filter { it.tempTenthsC > 0 } }
    }
    // Prefer the live heartbeat reading; fall back to the newest hourly sample.
    val current = if (currentTenthsC > 0) currentTenthsC else samples.lastOrNull()?.tempTenthsC ?: 0
    if (current <= 0) return
    val clock = remember { java.text.SimpleDateFormat("h:mm a", java.util.Locale.getDefault()) }
    val peak = samples.maxByOrNull { it.tempTenthsC }
    // Capture composable colours into plain locals so the non-composable tint()
    // helper can read them.
    val hotColor = AppTheme.colors.destructive
    val warmColor = AppTheme.colors.warn
    val normalColor = AppTheme.colors.accent
    fun tint(tenths: Int) = when {
        tenths >= 450 -> hotColor
        tenths >= 400 -> warmColor
        else -> normalColor
    }
    val status = when {
        current >= 450 -> "Running hot"
        current >= 400 -> "Warm"
        else -> "Normal"
    }
    // Scale the bars across a 10–50 °C window.
    val floor = 100
    val ceil = 500
    fun frac(t: Int) = ((t - floor).toFloat() / (ceil - floor)).coerceIn(0.04f, 1f)
    var expanded by remember { mutableStateOf(false) }

    CupertinoCard {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            val hasHistory = samples.isNotEmpty()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = if (hasHistory) Modifier.clickable { expanded = !expanded } else Modifier,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(tint(current).copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Thermostat, contentDescription = null, tint = tint(current))
                }
                Column(modifier = Modifier.weight(1f).padding(start = Spacing.md)) {
                    Text(
                        tempLabel(current),
                        fontFamily = com.shahaabapps.core.ui.theme.AppFonts.display,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 30.sp,
                        color = tint(current),
                    )
                    Text(status, style = MaterialTheme.typography.bodyMedium, color = AppTheme.colors.secondaryLabel)
                }
                if (hasHistory) {
                    Icon(
                        if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (expanded) "Collapse" else "Expand",
                        tint = AppTheme.colors.secondaryLabel,
                    )
                }
            }
            peak?.takeIf { it.tempTenthsC > 0 }?.let { p ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Filled.Whatshot,
                        contentDescription = null,
                        tint = tint(p.tempTenthsC),
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        "Peak ${tempLabel(p.tempTenthsC)} at ${clock.format(java.util.Date(p.atMillis))}",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(start = Spacing.sm),
                    )
                }
            }
            if (!hasHistory) {
                Text(
                    "Collecting history…",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppTheme.colors.secondaryLabel,
                )
            }
            if (hasHistory) {
            Text(
                "Recent temperature",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = AppTheme.colors.accent,
            )
            Row(modifier = Modifier.fillMaxWidth().height(64.dp)) {
                Column(
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End,
                    modifier = Modifier.fillMaxHeight().padding(end = 6.dp),
                ) {
                    Text("50°", style = MaterialTheme.typography.labelSmall, color = AppTheme.colors.secondaryLabel)
                    Text("30°", style = MaterialTheme.typography.labelSmall, color = AppTheme.colors.secondaryLabel)
                    Text("10°", style = MaterialTheme.typography.labelSmall, color = AppTheme.colors.secondaryLabel)
                }
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                ) {
                    samples.forEach { sample ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(fraction = frac(sample.tempTenthsC))
                                .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                                .background(tint(sample.tempTenthsC)),
                        )
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    clock.format(java.util.Date(samples.first().atMillis)),
                    style = MaterialTheme.typography.labelSmall,
                    color = AppTheme.colors.secondaryLabel,
                )
                Text(
                    "now (${tempLabel(current)})",
                    style = MaterialTheme.typography.labelSmall,
                    color = AppTheme.colors.secondaryLabel,
                )
            }
            }
            if (expanded && hasHistory) {
                HorizontalDivider(color = AppTheme.colors.separator, modifier = Modifier.padding(top = 4.dp))
                val reversed = samples.asReversed()
                reversed.forEachIndexed { i, sample ->
                    val prev = reversed.getOrNull(i + 1)
                    val delta = prev?.let { sample.tempTenthsC - it.tempTenthsC }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                        Text(
                            clock.format(java.util.Date(sample.atMillis)),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        if (delta != null && delta != 0) {
                            Text(
                                String.format(java.util.Locale.getDefault(), "%+.1f°", delta / 10f),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (delta > 0) AppTheme.colors.warn else AppTheme.colors.secondaryLabel,
                                modifier = Modifier.padding(end = Spacing.sm),
                            )
                        }
                        Text(
                            tempLabel(sample.tempTenthsC),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = tint(sample.tempTenthsC),
                        )
                    }
                }
            }
        }
    }
}

/** Parent selects how aggressively the child samples location. */
@Composable
private fun TrackingCard(
    mode: com.shahaabapps.core.model.TrackingMode,
    onSelect: (com.shahaabapps.core.model.TrackingMode) -> Unit,
) {
    val desc = when (mode) {
        com.shahaabapps.core.model.TrackingMode.SAVER ->
            "Lowest battery use. The path is less precise, especially while travelling."
        com.shahaabapps.core.model.TrackingMode.ADAPTIVE ->
            "Recommended. Precise while moving (follows the road), light on battery when still."
        com.shahaabapps.core.model.TrackingMode.HIGH ->
            "Most precise everywhere. Uses the most battery."
    }
    CupertinoCard {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                    .padding(3.dp)
                    .selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                TrackSeg("Saver", mode == com.shahaabapps.core.model.TrackingMode.SAVER, Modifier.weight(1f)) {
                    onSelect(com.shahaabapps.core.model.TrackingMode.SAVER)
                }
                TrackSeg("Balanced", mode == com.shahaabapps.core.model.TrackingMode.ADAPTIVE, Modifier.weight(1f)) {
                    onSelect(com.shahaabapps.core.model.TrackingMode.ADAPTIVE)
                }
                TrackSeg("High", mode == com.shahaabapps.core.model.TrackingMode.HIGH, Modifier.weight(1f)) {
                    onSelect(com.shahaabapps.core.model.TrackingMode.HIGH)
                }
            }
            Text(desc, style = MaterialTheme.typography.bodySmall, color = AppTheme.colors.secondaryLabel)
        }
    }
}

@Composable
private fun TrackSeg(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) AppTheme.colors.accent else Color.Transparent)
            .selectable(selected = selected, role = androidx.compose.ui.semantics.Role.RadioButton, onClick = onClick)
            .heightIn(min = 44.dp)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        // Grey on grey read as disabled: unselected options are full-contrast text.
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
        )
    }
}

/**
 * Diagnoses why the child's location might not be updating, from the signals the
 * child reports (online/last-seen, last fix age, and the device-state flags in
 * [com.shahaabapps.core.model.DevicePermissions]). Lists concrete problems with a
 * fix hint, or a green "all good" when nothing is wrong.
 */
/** Why location might be stale: the exact cause, fix hints, and whether all is well. */
private data class LocationHealth(val healthy: Boolean, val exact: String?, val hints: List<String>) {
    /** Something the parent should act on (shown on the dashboard only then). */
    val needsAttention: Boolean get() = !healthy && (exact != null || hints.isNotEmpty())
}

private fun locationHealth(
    online: Boolean,
    lastSeenMillis: Long,
    locationTimestampMillis: Long,
    perms: com.shahaabapps.core.model.DevicePermissions?,
    status: com.shahaabapps.core.model.LocationStatus?,
): LocationHealth {
    val now = System.currentTimeMillis()
    // The service refreshes its diagnostic every ~2 min while alive; if it hasn't
    // in a while, the location service itself has stopped running.
    val SERVICE_STALE_MS = 8 * 60_000L
    val FIX_STALE_MS = 30 * 60_000L

    // The exact, factual cause (from the child's own pipeline report), if we have one.
    val exact: String? = status?.let { s ->
        val reportAge = now - s.updatedAtMillis
        when {
            s.state == "no_permission" ->
                "Shield doesn't have location permission on the device, so it can't get a fix."
            s.state == "stopped_app_removed" ->
                "Shield's location service was stopped ${healthAgo(s.updatedAtMillis)} because the app was swiped away from recent apps."
            s.state == "stopped" ->
                "Shield's location service stopped ${healthAgo(s.updatedAtMillis)}."
            reportAge > SERVICE_STALE_MS ->
                "Shield's location service stopped running ${healthAgo(s.updatedAtMillis)} — it was likely closed or killed by the system (battery optimization / task-killer)."
            s.lastOutcome == "rejected_mock" ->
                "Shield is ignoring fake locations: a mock-GPS app on the phone is feeding made-up positions."
            s.lastOutcome == "write_failed" ->
                "Shield has a location fix but can't send it to you — a network or write error. Check the child's internet."
            s.lastOutcome == "rejected_low_accuracy" && (now - s.lastPublishMillis) > FIX_STALE_MS ->
                "Shield is getting GPS fixes but they're too inaccurate to trust (last ≈${s.lastAccuracyMeters.toInt()} m) — usually weak signal indoors or power-saving GPS."
            s.lastFixMillis > 0 && (now - s.lastFixMillis) > FIX_STALE_MS ->
                "Shield is running, but the phone's last GPS fix was ${healthAgo(s.lastFixMillis)}. Location (GPS) may be off, or the signal blocked."
            s.lastPublishMillis > 0 && (now - s.lastPublishMillis) <= FIX_STALE_MS ->
                "Location is updating normally — last sent ${healthAgo(s.lastPublishMillis)}."
            else -> null
        }
    }

    // Secondary heuristic hints from the reported device state (what to fix).
    val hints = buildList {
        if (!online && status == null) {
            add("Device looks offline — last seen ${healthAgo(lastSeenMillis)}. It may be off or without internet.")
        }
        perms?.let { p ->
            if (p.locationServicesOff) add("Location (GPS) is turned off on the device.")
            if (!p.locationAlways) add("Location permission isn't “Allow all the time” — background updates won't work.")
            if (p.powerSaveMode) add("Battery saver is on — it can pause background location.")
            if (!p.batteryUnrestricted) add("Battery optimization isn't disabled for Shield — the system may stop it.")
            if (p.backgroundRestricted) add("Background activity is restricted for Shield.")
        }
        // Fallback when there's no exact report yet (e.g. child on an older build).
        if (exact == null && status == null) {
            val fixAge = if (locationTimestampMillis > 0) now - locationTimestampMillis else -1L
            if (online && fixAge > FIX_STALE_MS) {
                add("The phone is online, but location last updated ${healthAgo(locationTimestampMillis)}.")
            }
        }
    }

    val healthy = exact?.startsWith("Location is updating normally") == true ||
        (exact == null && status == null && hints.isEmpty() && online)
    return LocationHealth(healthy, exact, hints)
}

@Composable
private fun LocationHealthCard(
    online: Boolean,
    lastSeenMillis: Long,
    locationTimestampMillis: Long,
    perms: com.shahaabapps.core.model.DevicePermissions?,
    status: com.shahaabapps.core.model.LocationStatus?,
) {
    val (healthy, exact, hints) = locationHealth(online, lastSeenMillis, locationTimestampMillis, perms, status)

    CupertinoCard {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            when {
                healthy -> HealthRow(ok = true, text = exact ?: "Location is updating normally.")
                exact != null -> HealthRow(ok = false, text = exact)
                hints.isEmpty() && status == null -> HealthRow(ok = true, text = "Waiting for the device to report its status…")
                hints.isEmpty() -> HealthRow(ok = true, text = "Location is updating normally.")
                else -> {} // only hints below
            }
            if (!healthy) {
                hints.forEach { HealthRow(ok = false, text = it) }
                if (exact != null || hints.isNotEmpty()) {
                    Text(
                        "Fix on the child's phone: open Shield, allow location “all the time”, turn off battery saver, and set Shield to unrestricted battery.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppTheme.colors.secondaryLabel,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun HealthRow(ok: Boolean, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(
            if (ok) Icons.Filled.CheckCircle else Icons.Filled.Error,
            contentDescription = null,
            tint = if (ok) AppTheme.colors.success else AppTheme.colors.warn,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f).padding(start = Spacing.md),
        )
    }
}

/** Short "Xm/Xh/Xd ago" label for the health card. */
private fun healthAgo(millis: Long): String {
    if (millis <= 0) return "a while ago"
    val diff = System.currentTimeMillis() - millis
    val mins = diff / 60_000
    return when {
        mins < 1 -> "just now"
        mins < 60 -> "${mins}m ago"
        mins < 24 * 60 -> "${mins / 60}h ago"
        else -> "${mins / (24 * 60)}d ago"
    }
}

/** Protections that are off on the child's phone, worst first. */
private fun missingProtections(
    perms: com.shahaabapps.core.model.DevicePermissions,
    uninstallWanted: Boolean,
): List<String> = buildList {
    if (uninstallWanted && !perms.adminActive) add("Uninstall protection is off, so Shield can be removed.")
    if (!perms.accessibility) add("App blocking (accessibility) is off.")
    if (!perms.usageAccess) add("Screen-time tracking (usage access) is off.")
    if (!perms.clockOk) add("The date or time was changed by hand.")
    if (!perms.gpsGenuine) add("A fake-location app is being used.")
    if (!perms.adbOff) add("USB debugging is on, so a computer can switch Shield's protections off.")
}

@Composable
private fun ProtectionIncompleteCard(childName: String, missing: List<String>, onRequestAdmin: (() -> Unit)?) {
    var requested by remember { mutableStateOf(false) }
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(AppTheme.colors.destructive.copy(alpha = 0.12f))
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Error, contentDescription = null, tint = AppTheme.colors.destructive)
            Text(
                "Protection incomplete",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = AppTheme.colors.destructive,
                modifier = Modifier.padding(start = Spacing.sm),
            )
        }
        missing.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
        Text(
            "To fix: open Shield on ${phoneOf(childName)} → Protection setup.",
            style = MaterialTheme.typography.bodySmall,
            color = AppTheme.colors.secondaryLabel,
        )
        if (onRequestAdmin != null) {
            Text(
                if (requested) "Asked ${phoneOf(childName)} to turn on uninstall protection" else "Ask ${phoneOf(childName)} to turn it on",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (requested) AppTheme.colors.secondaryLabel else AppTheme.colors.accent,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = !requested) { requested = true; onRequestAdmin() }
                    .padding(vertical = 4.dp),
            )
        }
    }
}

/** What permissions / special access the child has granted, for the parent. */
@Composable
private fun PermissionsCard(
    perms: com.shahaabapps.core.model.DevicePermissions,
    showStorage: Boolean,
    uninstallWanted: Boolean,
    onRequest: (String) -> Unit,
) {
    val locationLabel = when {
        perms.locationAlways -> "Allowed all the time"
        perms.location -> "While in use only"
        else -> "Off"
    }
    // The walk-through points at the first "Request" (rows in display order).
    val firstMissing = listOf(
        "location" to perms.locationAlways,
        "admin" to (perms.adminActive || !uninstallWanted),
        "accessibility" to perms.accessibility,
        "usageAccess" to perms.usageAccess,
        "notifications" to perms.notifications,
        "battery" to perms.batteryUnrestricted,
        "fullScreenAlarm" to perms.fullScreenAlarm,
        "storage" to (perms.storageAccess || !showStorage),
    ).firstOrNull { !it.second }?.first
    androidx.compose.runtime.CompositionLocalProvider(LocalFirstMissingPerm provides firstMissing) {
    CupertinoCard {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            PermRow(Icons.Filled.LocationOn, "Location", perms.locationAlways, locationLabel, "location", onRequest)
            PermRow(
                Icons.Filled.Lock,
                "Uninstall protection",
                ok = perms.adminActive || !uninstallWanted,
                // Off by choice isn't "granted": a grey mark, not a green tick.
                neutral = !perms.adminActive && !uninstallWanted,
                detail = when {
                    perms.adminActive -> "On"
                    !uninstallWanted -> "Not in use: turned off in Protection — Shield can be uninstalled"
                    else -> "Off — Shield can be uninstalled"
                },
                permKey = "admin",
                onRequest = onRequest,
            )
            PermRow(Icons.Filled.Accessibility, "Accessibility", perms.accessibility, if (perms.accessibility) "On" else "Off — blocking & screenshots won't work", "accessibility", onRequest)
            PermRow(Icons.Filled.Schedule, "Usage access", perms.usageAccess, if (perms.usageAccess) "On" else "Off — screen time won't be tracked", "usageAccess", onRequest)
            PermRow(Icons.Filled.Notifications, "Notifications", perms.notifications, if (perms.notifications) "On" else "Off", "notifications", onRequest)
            PermRow(Icons.Filled.BatteryStd, "Unrestricted battery", perms.batteryUnrestricted, if (perms.batteryUnrestricted) "On" else "Off — may be killed in the background", "battery", onRequest)
            PermRow(Icons.Filled.Alarm, "Full-screen alarm", perms.fullScreenAlarm, if (perms.fullScreenAlarm) "On" else "Off — Ring device won't show full-screen", "fullScreenAlarm", onRequest)
            if (showStorage) {
                PermRow(Icons.Filled.Lock, "Install control (file access)", perms.storageAccess, if (perms.storageAccess) "On" else "Off — app-install blocking won't work", "storage", onRequest)
            }
        }
    }
    }
}

/** How many of the permissions listed on the Phone screen are missing. */
private fun missingPermissionCount(
    perms: com.shahaabapps.core.model.DevicePermissions,
    showStorage: Boolean,
    uninstallWanted: Boolean,
): Int = listOf(
    perms.locationAlways,
    perms.adminActive || !uninstallWanted,
    perms.accessibility,
    perms.usageAccess,
    perms.notifications,
    perms.batteryUnrestricted,
    perms.fullScreenAlarm,
    perms.storageAccess || !showStorage,
).count { !it }

/** The permission key whose "Request" the walk-through spotlights (the first missing one). */
private val LocalFirstMissingPerm = androidx.compose.runtime.staticCompositionLocalOf<String?> { null }

@Composable
private fun PermRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    ok: Boolean,
    detail: String,
    permKey: String,
    onRequest: (String) -> Unit,
    /** Not in use by choice: neither a problem nor "granted". */
    neutral: Boolean = false,
) {
    var requested by remember(permKey, ok) { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = AppTheme.colors.accent, modifier = Modifier.size(20.dp))
        Column(modifier = Modifier.weight(1f).padding(start = Spacing.md)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = AppTheme.colors.secondaryLabel)
        }
        if (!ok) {
            Text(
                if (requested) "Requested" else "Request",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (requested) AppTheme.colors.secondaryLabel else AppTheme.colors.accent,
                modifier = Modifier
                    .padding(end = Spacing.sm)
                    .then(if (LocalFirstMissingPerm.current == permKey) Modifier.tourTarget("home.permRequest") else Modifier)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = !requested) { requested = true; onRequest(permKey) }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
        Icon(
            when {
                neutral -> Icons.Filled.RemoveCircleOutline
                ok -> Icons.Filled.CheckCircle
                else -> Icons.Filled.Error
            },
            contentDescription = when {
                neutral -> "Not in use"
                ok -> "Granted"
                else -> "Not granted"
            },
            tint = when {
                neutral -> AppTheme.colors.secondaryLabel
                ok -> AppTheme.colors.success
                else -> AppTheme.colors.warn
            },
            modifier = Modifier.size(22.dp),
        )
    }
}

/** Navy banner showing the next scheduled focus window (bedtime / school). */
@Composable
private fun BedtimeBanner(focus: com.shahaabapps.core.model.FocusSettings) {
    val window = when {
        focus.bedtime.enabled -> "Bedtime" to focus.bedtime
        focus.school.enabled -> "School" to focus.school
        else -> null
    } ?: return
    fun clock(minute: Int): String {
        val h = (minute / 60) % 24
        val m = minute % 60
        val ampm = if (h < 12) "AM" else "PM"
        val h12 = when { h == 0 -> 12; h > 12 -> h - 12; else -> h }
        return "%d:%02d %s".format(h12, m, ampm)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .tourTarget("home.bedtime")
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xFF1C2140))
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Icon(Icons.Filled.Bedtime, contentDescription = null, tint = Color(0xFFC9CFF5))
        Column(modifier = Modifier.weight(1f).padding(start = Spacing.md)) {
            Text("${window.first} at ${clock(window.second.startMinute)}", color = Color.White, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
            Text("Apps pause until ${clock(window.second.endMinute)}", color = Color(0xFFC9CFF5), style = MaterialTheme.typography.bodySmall)
        }
    }
}

/**
 * A subtle "reveal" as a card scrolls into view: fade in + a small upward slide,
 * once per appearance. Driven through graphicsLayer (layer phase, not recomposition)
 * so it stays cheap.
 */
@Composable
private fun Modifier.dashReveal(): Modifier {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(Unit) { anim.animateTo(1f, tween(durationMillis = 320, easing = FastOutSlowInEasing)) }
    return this.graphicsLayer {
        alpha = anim.value
        translationY = (1f - anim.value) * 20.dp.toPx()
    }
}

@Composable
private fun DashSection(title: String, guide: String? = null, content: @Composable () -> Unit) {
    Column(modifier = Modifier.dashReveal(), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = AppTheme.colors.accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp,
                modifier = Modifier.padding(start = Spacing.xs).weight(1f),
            )
            // A section's own live guide (its "?"), where it has one.
            guide?.let { com.shahaabapps.watchdog.feature.guide.ShowMeHowButton(it) }
        }
        content()
    }
}

@Composable
private fun PendingAppsCard(
    apps: List<com.shahaabapps.core.model.PendingApp>,
    /** New apps are held blocked (not supervised) until reviewed. */
    newAppsBlocked: Boolean,
    onKeepSupervised: (String) -> Unit,
    onAllow: (String) -> Unit,
    onBlock: (String) -> Unit,
) {
    CupertinoCard {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            apps.forEach { app ->
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(AppTheme.colors.warn.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Filled.Apps, contentDescription = null, tint = AppTheme.colors.warn)
                        }
                        Column(modifier = Modifier.weight(1f).padding(start = Spacing.md)) {
                            Text(app.label.ifBlank { app.packageName }, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                if (newAppsBlocked) {
                                    "Just installed · blocked until you decide"
                                } else {
                                    "Just installed · supervised for now, a screenshot a minute"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = AppTheme.colors.secondaryLabel,
                            )
                        }
                    }
                    CupertinoPrimaryButton(text = "Keep supervised", onClick = { onKeepSupervised(app.packageName) })
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        CupertinoTextButton(text = "Allow", onClick = { onAllow(app.packageName) }, modifier = Modifier.weight(1f))
                        CupertinoTextButton(
                            text = "Block",
                            onClick = { onBlock(app.packageName) },
                            destructive = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProtectionCard(blocked: Boolean, onClick: () -> Unit) {
    CupertinoCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(AppTheme.colors.accent.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (blocked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                    contentDescription = null,
                    tint = AppTheme.colors.accent,
                )
            }
            Column(modifier = Modifier.weight(1f).padding(start = Spacing.md)) {
                Text("Prevent uninstall", style = MaterialTheme.typography.bodyLarge)
                Text(
                    if (blocked) "A PIN is needed to remove Shield" else "Tap to protect Shield",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppTheme.colors.secondaryLabel,
                )
            }
            StatusChip(
                text = if (blocked) "On" else "Off",
                color = if (blocked) AppTheme.colors.success else AppTheme.colors.secondaryLabel,
            )
        }
    }
}

@Composable
private fun ProtectionEditor(
    initial: com.shahaabapps.core.model.ProtectionSettings,
    initialAlerts: com.shahaabapps.core.model.AlertSettings,
    onSave: (
        uninstallBlocked: Boolean,
        blockNewApps: Boolean,
        newAppsBlocked: Boolean,
        lockSettings: Boolean,
        multiWindowBlock: com.shahaabapps.core.model.MultiWindowBlock,
        newPin: String?,
        alerts: com.shahaabapps.core.model.AlertSettings,
    ) -> Unit,
    onDirtyChange: (Boolean) -> Unit = {},
    /** Installs from outside the Play Store (its own screen), offered with the new-apps choice. */
    onOpenInstallGuard: (() -> Unit)? = null,
) {
    var blocked by remember { mutableStateOf(initial.uninstallBlocked) }
    var lockSettings by remember { mutableStateOf(initial.lockSettings) }
    var alerts by remember { mutableStateOf(initialAlerts) }
    var pin by remember { mutableStateOf("") }
    var blockNewApps by remember { mutableStateOf(initial.blockNewApps) }
    var newAppsBlocked by remember { mutableStateOf(initial.newAppsBlocked) }
    var multiWindowBlock by remember { mutableStateOf(initial.multiWindowBlock) }
    // The stored PIN is hashed, so we can't reveal it — we only know whether one
    // is set. Keep it, or switch to "reset" to enter a new one. With no PIN set
    // yet, start in reset mode so a compliant one must be entered.
    val hasExistingPin = initial.hasPin
    var resetting by remember { mutableStateOf(!hasExistingPin) }
    val pinValid = pin.length in PIN_MIN_LEN..PIN_MAX_LEN && pin.all { it.isDigit() }
    // Save is allowed if protection is off, or a valid PIN is already kept, or a
    // valid new PIN has been entered.
    val canSave = !blocked || (!resetting && hasExistingPin) || (resetting && pinValid)
    val dirty = blocked != initial.uninstallBlocked || lockSettings != initial.lockSettings ||
        alerts != initialAlerts || pin.isNotEmpty() || blockNewApps != initial.blockNewApps ||
        newAppsBlocked != initial.newAppsBlocked || multiWindowBlock != initial.multiWindowBlock
    androidx.compose.runtime.LaunchedEffect(dirty) { onDirtyChange(dirty) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.lg)
            .padding(bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Protection", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
            com.shahaabapps.watchdog.feature.guide.ShowMeHowButton(com.shahaabapps.watchdog.feature.guide.FeatureGuides.PROTECTION)
        }
        CupertinoCard(modifier = Modifier.tourTarget("prot.uninstall")) {
            CupertinoListRow(
                title = "Prevent uninstall",
                subtitle = "Shield can't be removed without the PIN",
                showDivider = false,
                trailing = { CupertinoSwitch(checked = blocked, onCheckedChange = { blocked = it }) },
            )
        }
        if (blocked) {
            if (!resetting) {
                // A PIN is already set — offer to reset it rather than revealing it.
                CupertinoCard {
                    CupertinoListRow(
                        title = "Removal PIN",
                        subtitle = "A PIN is set",
                        showDivider = false,
                        trailing = {
                            Text(
                                text = "Reset PIN",
                                style = MaterialTheme.typography.bodyLarge,
                                color = AppTheme.colors.accent,
                                modifier = Modifier
                                    .clickable { resetting = true; pin = "" }
                                    .padding(horizontal = Spacing.sm, vertical = 4.dp),
                            )
                        },
                    )
                }
            } else {
                Text("New removal PIN ($PIN_MIN_LEN–$PIN_MAX_LEN digits)", style = MaterialTheme.typography.titleMedium)
                CupertinoTextField(
                    value = pin,
                    onValueChange = { if (it.length <= PIN_MAX_LEN && it.all { c -> c.isDigit() }) pin = it },
                    placeholder = "$PIN_MIN_LEN–$PIN_MAX_LEN digits",
                    keyboardType = KeyboardType.NumberPassword,
                    // Masked: a child looking at this phone mustn't read the PIN.
                    isPassword = true,
                )
                if (pin.isNotEmpty() && !pinValid) {
                    Text("Enter $PIN_MIN_LEN to $PIN_MAX_LEN digits.", color = AppTheme.colors.destructive, style = MaterialTheme.typography.bodySmall)
                }
                if (hasExistingPin) {
                    Text(
                        text = "Keep current PIN",
                        style = MaterialTheme.typography.bodyLarge,
                        color = AppTheme.colors.accent,
                        modifier = Modifier
                            .clickable { resetting = false; pin = "" }
                            .padding(vertical = 4.dp),
                    )
                }
            }
        }
        CupertinoCard(modifier = Modifier.tourTarget("prot.lock")) {
            CupertinoListRow(
                title = "Lock Shield's settings",
                subtitle = "Keeps your child out of the phone's Settings pages that switch Shield off " +
                    "(accessibility, usage access, app info). The removal PIN unlocks them on the phone.",
                showDivider = false,
                trailing = { CupertinoSwitch(checked = lockSettings, onCheckedChange = { lockSettings = it }) },
            )
        }
        Text("New apps", style = MaterialTheme.typography.titleMedium)
        CupertinoCard(modifier = Modifier.tourTarget("prot.newApps")) {
            Column {
                val newAppOptions = listOf(
                    Triple(
                        "Block until reviewed",
                        "Newly installed apps stay blocked until you allow them",
                        { blockNewApps = true; newAppsBlocked = true },
                    ),
                    Triple(
                        "Supervise until reviewed",
                        "They work straight away; you get a screenshot about once a minute while one is open, until you review it",
                        { blockNewApps = true; newAppsBlocked = false },
                    ),
                    Triple(
                        "Allow",
                        "They work straight away with no review",
                        { blockNewApps = false },
                    ),
                )
                val selected = when {
                    !blockNewApps -> 2
                    newAppsBlocked -> 0
                    else -> 1
                }
                newAppOptions.forEachIndexed { index, (title, subtitle, choose) ->
                    CupertinoListRow(
                        title = title,
                        subtitle = subtitle,
                        showDivider = index < newAppOptions.lastIndex || onOpenInstallGuard != null,
                        onClick = choose,
                        trailing = {
                            if (index == selected) {
                                Icon(Icons.Filled.Check, contentDescription = "Selected", tint = AppTheme.colors.accent)
                            }
                        },
                    )
                }
                // One place for new apps: this used to be a separate dashboard card.
                if (onOpenInstallGuard != null) {
                    CupertinoListRow(
                        title = "Apps from outside the Play Store",
                        subtitle = "Approve or block them before they install",
                        leadingIcon = Icons.Filled.InstallMobile,
                        showDivider = false,
                        onClick = onOpenInstallGuard,
                        trailing = { com.shahaabapps.core.ui.components.CupertinoDisclosure() },
                    )
                }
            }
        }
        Box(Modifier.tourTarget("prot.popups")) { MultiWindowBlockPicker(multiWindowBlock) { multiWindowBlock = it } }
        Text("Alerts", style = MaterialTheme.typography.titleMedium)
        CupertinoCard(modifier = Modifier.tourTarget("prot.alerts")) {
            Column {
                AlertRow("Protection turned off", "App blocking, screen-time tracking or uninstall protection was switched off", alerts.protectionOff) {
                    alerts = alerts.copy(protectionOff = it)
                }
                AlertRow("Date or time changed", "Someone set the phone's clock by hand", alerts.clockChanged) {
                    alerts = alerts.copy(clockChanged = it)
                }
                AlertRow("Fake GPS", "A fake-location app is feeding made-up positions", alerts.fakeGps) {
                    alerts = alerts.copy(fakeGps = it)
                }
                AlertRow("Travelling", "The phone has been on another time zone for 2 hours", alerts.travel) {
                    alerts = alerts.copy(travel = it)
                }
                AlertRow("Not checking in", "No contact with the phone for 3 hours, and when it's back", alerts.noCheckIn) {
                    alerts = alerts.copy(noCheckIn = it)
                }
                AlertRow("Blocked app attempts", "When your child tries to open a blocked app", alerts.blockedApps, showDivider = false) {
                    alerts = alerts.copy(blockedApps = it)
                }
            }
        }
        if (!canSave) {
            Text(
                "Set a removal PIN of $PIN_MIN_LEN to $PIN_MAX_LEN digits above to save.",
                color = AppTheme.colors.destructive,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        CupertinoPrimaryButton(
            text = "Save",
            enabled = canSave,
            modifier = Modifier.tourTarget("prot.save"),
            onClick = {
                // Only send a new PIN when the parent actually entered one; otherwise
                // keep the stored hash (toggling protection off keeps the PIN).
                val newPin = if (blocked && resetting) pin else null
                onSave(blocked, blockNewApps, newAppsBlocked, lockSettings, multiWindowBlock, newPin, alerts)
            },
        )
    }
}

/**
 * "Pop-up and split-screen view": one row per choice (title + what it means),
 * with a check on the chosen one, like the map-style list in Settings.
 */
@Composable
private fun MultiWindowBlockPicker(
    value: com.shahaabapps.core.model.MultiWindowBlock,
    onSelect: (com.shahaabapps.core.model.MultiWindowBlock) -> Unit,
) {
    val options = listOf(
        // "Off — apps can open in a pop-up" read as the opposite of what Off meant.
        Triple(com.shahaabapps.core.model.MultiWindowBlock.OFF, "Allow pop-ups",
            "Apps can open in a pop-up, split screen or picture-in-picture."),
        Triple(com.shahaabapps.core.model.MultiWindowBlock.FOCUS, "Block during Focus times",
            "During Bedtime and School, any app opened that way is covered and closed."),
        Triple(com.shahaabapps.core.model.MultiWindowBlock.ALWAYS, "Always block",
            "Any app opened that way is covered and closed. Calls still work."),
    )
    Column {
        // Same heading style as "New apps" and "Alerts" in this sheet.
        Text(
            "Pop-up and split-screen view",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(bottom = Spacing.xs),
        )
        CupertinoCard {
            options.forEachIndexed { index, (option, title, subtitle) ->
                CupertinoListRow(
                    title = title,
                    subtitle = subtitle,
                    showDivider = index < options.lastIndex,
                    onClick = { onSelect(option) },
                    trailing = {
                        if (option == value) {
                            Icon(Icons.Filled.Check, contentDescription = "Selected", tint = AppTheme.colors.accent)
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun AlertRow(title: String, subtitle: String, checked: Boolean, showDivider: Boolean = true, onChange: (Boolean) -> Unit) {
    CupertinoListRow(
        title = title,
        subtitle = subtitle,
        showDivider = showDivider,
        trailing = { CupertinoSwitch(checked = checked, onCheckedChange = onChange) },
    )
}

/**
 * The i-th app's colour in the screen-time bar. The first follows the theme's
 * accent: fixed navy vanished on the dark card.
 */
@Composable
private fun usageColor(i: Int): Color = if (i % USAGE_PALETTE.size == 0) AppTheme.colors.accent else USAGE_PALETTE[i % USAGE_PALETTE.size]

// Navy shades + the brand gold + a neutral grey, so per-app bars stay
// distinguishable without introducing a third brand colour.
private val USAGE_PALETTE = listOf(
    Color(0xFF012169), // navy (accent)
    Color(0xFFF5B83D), // gold
    Color(0xFF1E4FB0), // mid navy
    Color(0xFF86A6E8), // light navy
    Color(0xFF8A919E), // neutral grey
)

@Composable
private fun RingEditor(onRing: (message: String) -> Unit) {
    var message by remember { mutableStateOf("") }
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg).padding(bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Text("Ring device", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Plays a loud alarm on the child's phone and shows your message, even if the phone is on silent. They can stop it with the volume or power button.",
            style = MaterialTheme.typography.bodyMedium,
            color = AppTheme.colors.secondaryLabel,
        )
        CupertinoTextField(
            value = message,
            onValueChange = { message = it },
            placeholder = "Message (e.g. Call me now)",
        )
        CupertinoPrimaryButton(text = "Ring now", onClick = { onRing(message) })
    }
}

private fun relativeTime(millis: Long): String {
    if (millis <= 0) return "just now"
    val diff = System.currentTimeMillis() - millis
    val mins = diff / 60_000
    return when {
        mins < 1 -> "just now"
        mins < 60 -> "$mins min ago"
        mins < 1440 -> "${mins / 60} h ago"
        else -> "${mins / 1440} d ago"
    }
}

private fun formatDuration(minutes: Int): String {
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h > 0 && m > 0 -> "${h}h ${m}m"
        h > 0 -> "${h}h"
        else -> "${m}m"
    }
}

private val WEEK_LETTERS = listOf("M", "T", "W", "T", "F", "S", "S")

@Composable
private fun WeeklyTrendChart(days: List<DayUsage>) {
    val max = (days.maxOfOrNull { it.minutes } ?: 0).coerceAtLeast(1)
    val total = days.sumOf { it.minutes }
    val activeDays = days.count { it.minutes > 0 }.coerceAtLeast(1)
    val average = total / activeDays

    CupertinoCard {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Daily average", style = MaterialTheme.typography.bodySmall, color = AppTheme.colors.secondaryLabel)
                    Text(formatDuration(average), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                }
                Text("${formatDuration(total)} total", style = MaterialTheme.typography.bodySmall, color = AppTheme.colors.secondaryLabel)
            }
            Row(
                modifier = Modifier.fillMaxWidth().height(132.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                days.forEach { day ->
                    val barColor = if (day.isToday) AppTheme.colors.accent else AppTheme.colors.accent.copy(alpha = 0.22f)
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom,
                    ) {
                        if (day.minutes > 0) {
                            Text(
                                formatDuration(day.minutes),
                                fontSize = 9.sp,
                                color = AppTheme.colors.secondaryLabel,
                                modifier = Modifier.padding(bottom = 4.dp),
                            )
                        }
                        // Bar area: fixed height box, bar grows from the bottom.
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(96.dp),
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(fraction = (day.minutes.toFloat() / max).coerceIn(0.03f, 1f))
                                    .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 3.dp, bottomEnd = 3.dp))
                                    .background(barColor),
                            )
                        }
                        Text(
                            WEEK_LETTERS[day.date.dayOfWeek.value - 1],
                            fontSize = 11.sp,
                            fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Normal,
                            color = if (day.isToday) AppTheme.colors.accent else AppTheme.colors.secondaryLabel,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
            }
        }
    }
}

/** "Emma's phone", or "your child's phone" before the child has a name. */
internal fun phoneOf(childName: String): String =
    if (childName.isBlank()) "your child's phone" else "${childName.trim()}'s phone"

/** Waiting asks from the children not on screen (a dot on the switcher). */
private val LocalOtherAsks = androidx.compose.runtime.compositionLocalOf { 0 }

private fun Modifier.androidxSemantics(description: String): Modifier =
    this.semantics { contentDescription = description }

/** A location older than this is labelled "location from …" rather than "updated …". */
private const val STALE_LOCATION_MS = 10 * 60_000L

/**
 * The child's phone in detail: battery, temperature, location health, tracking
 * mode and Shield's permissions. Moved off the dashboard, which they made about
 * seven screens long. Reached from the dashboard's phone row.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhoneScreen(
    onBack: () -> Unit,
    viewModel: OverviewViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val trackingMode by viewModel.trackingMode.collectAsStateWithLifecycle()
    val installGuardEnabled by viewModel.installGuardEnabled.collectAsStateWithLifecycle()
    val uninstallWanted by viewModel.uninstallProtectionWanted.collectAsStateWithLifecycle()
    val loc by viewModel.childLocation.collectAsStateWithLifecycle()
    val locStatus by viewModel.locationStatus.collectAsStateWithLifecycle()
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    TourScroller(listState)
    Column(Modifier.fillMaxSize().background(AppTheme.colors.groupedBackground)) {
        com.shahaabapps.core.ui.components.GuardianHeader(
            title = phoneOf(state.childName).replaceFirstChar { it.uppercase() },
            onBack = onBack,
        ) { com.shahaabapps.watchdog.feature.guide.ShowMeHowButton(com.shahaabapps.watchdog.feature.guide.FeatureGuides.PHONE) }
        androidx.compose.foundation.lazy.LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = Spacing.lg, end = Spacing.lg, top = Spacing.sm, bottom = Spacing.xl,
            ),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            item(key = "battery") {
                Box(Modifier.tourTarget("phone.battery")) { DashSection("Battery") {
                    BatteryCard(
                        percentNow = state.batteryPercent,
                        charging = state.charging,
                        drainPerHour = state.batteryDrainPerHour,
                        stats = state.batteryStats,
                    )
                } }
            }
            if (state.temperatureTenthsC > 0 || state.batteryStats?.hourly?.any { it.tempTenthsC > 0 } == true) {
                item(key = "temperature") {
                    DashSection("Temperature") {
                        TemperatureCard(currentTenthsC = state.temperatureTenthsC, stats = state.batteryStats)
                    }
                }
            }
            item(key = "location") {
                Box(Modifier.tourTarget("phone.location")) { DashSection("Location health") {
                    LocationHealthCard(
                        online = state.online,
                        lastSeenMillis = state.lastSeenMillis,
                        locationTimestampMillis = loc?.timestampMillis ?: 0L,
                        perms = state.permissions,
                        status = locStatus,
                    )
                } }
            }
            item(key = "tracking") {
                Box(Modifier.tourTarget("phone.tracking")) { DashSection("Location tracking") {
                    TrackingCard(mode = trackingMode, onSelect = { viewModel.setTrackingMode(it) })
                } }
            }
            state.permissions?.let { perms ->
                item(key = "permissions") {
                    Box(Modifier.tourTarget("phone.permissions")) { DashSection("Permissions") {
                        PermissionsCard(
                            perms,
                            showStorage = installGuardEnabled,
                            uninstallWanted = uninstallWanted,
                            onRequest = { viewModel.requestPermission(it) },
                        )
                    } }
                }
            }
        }
    }
}
