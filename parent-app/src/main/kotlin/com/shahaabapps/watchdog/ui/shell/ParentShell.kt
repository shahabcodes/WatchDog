package com.shahaabapps.watchdog.ui.shell

import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.material.icons.filled.Security
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.shahaabapps.watchdog.R
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import com.shahaabapps.core.model.ChildAccount
import com.shahaabapps.core.model.UserProfile
import com.shahaabapps.core.ui.components.Avatar
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.components.CupertinoTextButton
import com.shahaabapps.core.ui.theme.AppFonts
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.feature.alerts.AlertsScreen
import com.shahaabapps.watchdog.feature.dashboard.DashboardViewModel
import com.shahaabapps.watchdog.feature.dashboard.LinkState
import com.shahaabapps.watchdog.feature.dashboard.ReconnectState
import com.shahaabapps.watchdog.feature.dashboard.QrImageDecoder
import com.shahaabapps.watchdog.feature.geofence.GeofenceScreen
import com.shahaabapps.watchdog.feature.guide.AppGuideChapterScreen
import com.shahaabapps.watchdog.feature.guide.AppGuideIndexScreen
import com.shahaabapps.watchdog.feature.guide.AppGuidePrefs
import com.shahaabapps.watchdog.feature.guide.Walkthrough
import com.shahaabapps.core.ui.tour.LocalTour
import com.shahaabapps.core.ui.tour.TourController
import com.shahaabapps.core.ui.tour.TourExit
import com.shahaabapps.core.ui.tour.TourHost
import com.shahaabapps.core.ui.tour.TourLayer
import com.shahaabapps.core.ui.tour.TourNavigator
import com.shahaabapps.core.ui.tour.TourScene
import com.shahaabapps.core.ui.tour.TourScroller
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.feature.overview.OverviewScreen
import com.shahaabapps.watchdog.feature.settings.SettingsScreen
import com.shahaabapps.watchdog.feature.usage.UsageScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    OVERVIEW("overview", "Dashboard", Icons.Filled.GridView),
    MAP("map", "Map", Icons.Filled.Map),
    SCREENTIME("screentime", "Apps", Icons.Filled.Apps),
}

@Composable
fun ParentShell(
    profile: UserProfile,
    deepLink: com.shahaabapps.watchdog.ui.RequestDeepLink? = null,
    onDeepLinkHandled: () -> Unit = {},
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val children by viewModel.children.collectAsStateWithLifecycle()
    val loading by viewModel.loading.collectAsStateWithLifecycle()
    val linkState by viewModel.linkState.collectAsStateWithLifecycle()

    // After signing in with a 2FA backup code, 2FA is off: prompt once to set it up again.
    var showMfaOffNotice by rememberSaveable { mutableStateOf(viewModel.consumeBackupCodeSignInNotice()) }

    // Show a one-time "connected" screen after the first child is paired during
    // onboarding (we only arrived here from the empty/first-run state).
    var justConnected by rememberSaveable { mutableStateOf(false) }
    var sawEmpty by rememberSaveable { mutableStateOf(false) }
    // "Take the tour" on the connected screen starts the walk-through once the shell is up.
    var pendingTour by rememberSaveable { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(children) { if (children.isEmpty()) sawEmpty = true }
    // The child just linked, so "… is connected" names them, not the first child.
    var connectedChildId by rememberSaveable { mutableStateOf<String?>(null) }
    androidx.compose.runtime.LaunchedEffect(linkState) {
        val state = linkState
        if (state is LinkState.Success) {
            connectedChildId = state.childId
            if (sawEmpty) justConnected = true
        }
    }

    // Ask for notification permission on first launch (Android 13+).
    val notifContext = androidx.compose.ui.platform.LocalContext.current
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU &&
            notifContext.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            notificationLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // The App guide's "seen" flag (it auto-opens once per phone).
    val guidePrefs = remember { AppGuidePrefs(notifContext) }

    if (loading && children.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            com.shahaabapps.watchdog.ui.PawLoading(label = "Loading your family…")
        }
        return
    }

    if (children.isEmpty()) {
        com.shahaabapps.core.ui.theme.LighthouseType {
            AddChildScreen(profile = profile, linkState = linkState, viewModel = viewModel)
        }
        return
    }

    if (justConnected) {
        com.shahaabapps.core.ui.theme.LighthouseType {
            ConnectedChildScreen(
                childName = (children.firstOrNull { it.childId == connectedChildId } ?: children.firstOrNull())?.profile?.name,
                // "Go to the dashboard" declines the tour, so it doesn't auto-start.
                onContinue = {
                    guidePrefs.markSeen()
                    guidePrefs.markWalkthroughSeen()
                    justConnected = false
                    sawEmpty = false
                    viewModel.clearLinkState()
                },
                onTour = {
                    pendingTour = true
                    justConnected = false
                    sawEmpty = false
                    viewModel.clearLinkState()
                },
            )
        }
        return
    }

    // Opens on the child last looked at (it always opened on the first child).
    val shellContext = androidx.compose.ui.platform.LocalContext.current
    val initialChild = rememberSaveable {
        LastChild.get(shellContext)?.takeIf { id -> children.any { it.childId == id } } ?: children.first().childId
    }
    val navController = rememberNavController()
    val signingOut by viewModel.signingOut.collectAsStateWithLifecycle()
    if (signingOut) {
        com.shahaabapps.core.ui.components.AppDialog(
            onDismiss = { },
            title = "Signing out…",
            dismissText = null,
            dismissOnOutsideTouch = false,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                com.shahaabapps.core.ui.components.AppLoader(size = 22.dp)
                Text("  Removing this phone from your account.")
            }
        }
    }
    // Diagnostics: which screen the parent is on (route only, no ids' contents).
    androidx.compose.runtime.LaunchedEffect(navController) {
        navController.currentBackStackEntryFlow.collect { entry ->
            com.shahaabapps.core.common.Diag.info("screen", entry.destination.route ?: "?")
        }
    }
    val backEntry by navController.currentBackStackEntryAsState()
    val route = backEntry?.destination?.route
    val currentTab = route?.substringBefore("/") ?: Tab.OVERVIEW.route
    // Routes without a child (guide, settings, …) keep the child last picked on a tab.
    val routeChildId = backEntry?.arguments?.getString("childId")
    var lastChildId by rememberSaveable { mutableStateOf(initialChild) }
    androidx.compose.runtime.SideEffect { if (routeChildId != null) lastChildId = routeChildId }
    val currentChildId = routeChildId ?: lastChildId
    androidx.compose.runtime.LaunchedEffect(currentChildId) { LastChild.set(shellContext, currentChildId) }
    val showChrome = Tab.entries.any { it.route == currentTab }

    val selectedChild = children.firstOrNull { it.childId == currentChildId } ?: children.first()
    // Phones of the same child show as one child, with a phone switcher.
    val kids = remember(children) { com.shahaabapps.watchdog.feature.kids.groupKids(children) }
    val selectedKid = kids.firstOrNull { currentChildId in it.phoneIds } ?: kids.first()
    // The phone last open for each child, so picking the child goes back to it.
    val lastPhone = remember { mutableMapOf<String, String>() }
    androidx.compose.runtime.SideEffect { lastPhone[selectedKid.key] = selectedChild.childId }
    fun phoneToOpen(kid: com.shahaabapps.watchdog.feature.kids.KidView): String =
        lastPhone[kid.key]?.takeIf { it in kid.phoneIds } ?: kid.phoneIds.first()
    // Bring the child's phones back in line if a save reached only some of them.
    androidx.compose.runtime.LaunchedEffect(selectedKid.key, selectedKid.phoneIds) {
        viewModel.repairKid(selectedKid.key, selectedKid.phoneIds)
    }

    // One consistent way to move between tab destinations ("<tab>/<childId>"),
    // so the saved/restored back stack stays coherent however a tab was opened.
    // Each screen's ViewModel reads its child once, from its own back-stack entry,
    // so an entry must never be reused for another child: launchSingleTop keeps the
    // old entry (new arguments, old ViewModel) and restoreState brings back the tab
    // as it was saved, for whichever child that was. On a change of child the stack
    // is rebuilt from that child's Home, and a tab is restored only when it was
    // saved for the same child.
    val savedTabChild = remember(navController) { mutableMapOf<String, String>() }
    val switchTab: (String) -> Unit = remember(navController) {
        fun(route: String) {
            val tab = route.substringBefore("/")
            val child = route.substringAfter("/").substringBefore("?")
            val startId = navController.graph.findStartDestination().id
            val homeChild = runCatching {
                navController.getBackStackEntry(startId).arguments?.getString("childId")
            }.getOrNull()
            if (homeChild != child) {
                savedTabChild.clear()
                navController.navigate("${Tab.OVERVIEW.route}/$child") {
                    popUpTo(navController.graph.id) { inclusive = true }
                }
                if (tab == Tab.OVERVIEW.route) return
            } else {
                // The tab being left is saved below: remember for which child.
                navController.currentBackStackEntry?.let { entry ->
                    val leaving = entry.destination.route?.substringBefore("/")
                    val leavingChild = entry.arguments?.getString("childId")
                    if (leaving != Tab.OVERVIEW.route && leavingChild != null &&
                        Tab.entries.any { it.route == leaving }
                    ) savedTabChild[leaving!!] = leavingChild
                }
            }
            navController.navigate(route) {
                popUpTo(startId) { saveState = true }
                launchSingleTop = true
                // ?app= opens one app's rule sheet: a fresh screen, not the saved one.
                restoreState = tab != Tab.OVERVIEW.route && savedTabChild[tab] == child && !route.contains("?")
            }
        }
    }

    // If the selected child no longer exists (e.g. after a reconnect replaced its
    // id, or a remove), move the UI to a child that does — otherwise the screens
    // keep observing a deleted child and show "offline / no data".
    androidx.compose.runtime.LaunchedEffect(children, currentChildId, currentTab) {
        if (children.isNotEmpty() &&
            Tab.entries.any { it.route == currentTab } &&
            children.none { it.childId == currentChildId }
        ) {
            switchTab("$currentTab/${children.first().childId}")
        }
    }

    // A request notification (tap or Approve/Reject) deep-links into that child's
    // Alerts, carrying the request id + chosen action so the confirmation dialog
    // opens on the right ask. Consumed once so it doesn't re-fire on recomposition.
    androidx.compose.runtime.LaunchedEffect(deepLink, children) {
        val link = deepLink ?: return@LaunchedEffect
        if (children.isEmpty()) return@LaunchedEffect
        if (children.none { it.childId == link.childId }) {
            onDeepLinkHandled()
            return@LaunchedEffect
        }
        if (link.action == com.shahaabapps.watchdog.messaging.WatchdogMessagingService.ACTION_OPEN_MAP) {
            switchTab("${Tab.MAP.route}/${link.childId}")
            onDeepLinkHandled()
            return@LaunchedEffect
        }
        if (link.action == com.shahaabapps.watchdog.messaging.WatchdogMessagingService.ACTION_CHILD_LOCKS) {
            // The child added a restriction in Shield: the list, where it can be removed.
            navController.navigate("childlocks/${link.childId}") { launchSingleTop = true }
            onDeepLinkHandled()
            return@LaunchedEffect
        }
        if (link.action == com.shahaabapps.watchdog.messaging.WatchdogMessagingService.ACTION_APP_RULES) {
            // A blocked-app alert: that child's Activity tab, on the app's rule sheet.
            val app = link.appPackage?.let { "?app=${android.net.Uri.encode(it)}" }.orEmpty()
            switchTab("${Tab.SCREENTIME.route}/${link.childId}$app")
            onDeepLinkHandled()
            return@LaunchedEffect
        }
        // Replace an open bell rather than reuse it: a reused screen kept the
        // previous link's ask and action, so a notification's Approve didn't
        // open the approval for its own ask.
        navController.navigate(
            "alerts/${link.childId}?requestId=${link.requestId}&action=${link.action}",
        ) { popUpTo("alerts/{childId}?requestId={requestId}&action={action}") { inclusive = true } }
        onDeepLinkHandled()
    }

    // The walk-through: coach marks over the real screens, one control at a time.
    // It moves between screens itself; when it ends (Done or Skip) it returns to
    // Home, or opens the chapter guide from the last step's "Read the full guide".
    val tour = remember { TourController() }
    val tourNavigator = remember(navController) {
        object : TourNavigator {
            override fun isOn(screen: String): Boolean =
                navController.currentDestination?.route?.substringBefore("/")?.substringBefore("?") == screen

            override fun open(screen: String) {
                val child = lastChildId
                when {
                    Tab.entries.any { it.route == screen } -> switchTab("$screen/$child")
                    screen == "alerts" -> navController.navigate("alerts/$child") { launchSingleTop = true }
                    screen == "phone" -> navController.navigate("phone/$child") { launchSingleTop = true }
                    // Stepping back to a screen still on the stack pops to it instead of stacking a copy.
                    !navController.popBackStack(screen, inclusive = false) ->
                        navController.navigate(screen) { launchSingleTop = true }
                }
            }
        }
    }
    val startWalkthrough: () -> Unit = {
        if (!tour.active) {
            tour.start(Walkthrough.steps, finalLink = "Read the full guide") { exit ->
                guidePrefs.markWalkthroughSeen()
                // The walk-through shows App installs, so the "new" note isn't needed.
                guidePrefs.markFeatureTourSeen(com.shahaabapps.watchdog.feature.installguard.InstallGuide.ID)
                switchTab("${Tab.OVERVIEW.route}/$lastChildId")
                if (exit == TourExit.FinalLink) navController.navigate("guide") { launchSingleTop = true }
            }
        }
    }

    // The walk-through starts by itself once per phone, the first time the family
    // dashboard shows (not over a notification deep link), or on "Take the tour".
    // It waits for the "Two-factor is off" notice, and only starts over Home.
    var tourAutoShown by rememberSaveable { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(pendingTour, showMfaOffNotice) {
        val onHome = navController.currentDestination?.route?.startsWith(Tab.OVERVIEW.route) ?: true
        val firstTime = !tourAutoShown && !guidePrefs.walkthroughSeen && deepLink == null &&
            !showMfaOffNotice && onHome
        if (pendingTour || firstTime) {
            tourAutoShown = true
            pendingTour = false
            startWalkthrough()
        }
    }
    // What's new, once per phone after the update: points at App installs on Home,
    // and "Show me how" opens it with its live guide. Only for parents who already
    // had the walk-through, over Home, not over a deep link.
    var whatsNewShown by rememberSaveable { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(showMfaOffNotice, children.isNotEmpty()) {
        if (whatsNewShown || showMfaOffNotice || deepLink != null || children.isEmpty()) return@LaunchedEffect
        if (!guidePrefs.walkthroughSeen ||
            guidePrefs.featureTourSeen(com.shahaabapps.watchdog.feature.installguard.InstallGuide.ID)
        ) return@LaunchedEffect
        kotlinx.coroutines.delay(800) // let Home settle
        val onHome = navController.currentDestination?.route?.startsWith(Tab.OVERVIEW.route) ?: false
        if (!onHome || tour.active) return@LaunchedEffect
        whatsNewShown = true
        tour.start(
            com.shahaabapps.watchdog.feature.installguard.InstallGuide.whatsNew,
            finalLink = "Show me how",
        ) { exit ->
            guidePrefs.markFeatureTourSeen(com.shahaabapps.watchdog.feature.installguard.InstallGuide.ID)
            if (exit == TourExit.FinalLink) {
                navController.navigate("installguard/$lastChildId?guide=true") { launchSingleTop = true }
            }
        }
    }

    // Leaves the guide from any of its pages, back to wherever it was opened from.
    val exitGuide: () -> Unit = {
        guidePrefs.markSeen()
        if (!navController.popBackStack("guide?tour={tour}", inclusive = true)) navController.popBackStack()
    }
    // A chapter's "Show me": leave the guide and run that feature's live guide,
    // which moves to its screen by itself.
    val showFeatureGuide: (String) -> Unit = { id ->
        exitGuide()
        if (id == com.shahaabapps.watchdog.feature.guide.FeatureGuides.INSTALLS) {
            navController.navigate("installguard/$lastChildId?guide=true") { launchSingleTop = true }
        } else if (!tour.active) {
            tour.start(com.shahaabapps.watchdog.feature.guide.FeatureGuides.steps(id))
        }
    }

    if (showMfaOffNotice) {
        com.shahaabapps.core.ui.components.AppDialog(
            onDismiss = { showMfaOffNotice = false },
            title = "Two-factor is off",
            icon = androidx.compose.material.icons.Icons.Filled.Security,
            confirmText = "Set up now",
            onConfirm = {
                showMfaOffNotice = false
                navController.navigate("security") { launchSingleTop = true }
            },
            dismissText = "Later",
        ) {
            Text(
                "You signed in with a backup code, so two-factor authentication was turned off. " +
                    "Set it up again with your new authenticator to keep your account protected.",
                style = MaterialTheme.typography.bodyMedium,
                color = AppTheme.colors.secondaryLabel,
            )
        }
    }

    androidx.compose.runtime.CompositionLocalProvider(LocalTour provides tour) {
    Box(Modifier.fillMaxSize()) {
    Scaffold(
        containerColor = AppTheme.colors.groupedBackground,
        // No top bar: each screen owns its top (status-bar) inset. Zeroing the
        // content insets keeps the Map full-bleed behind the status bar and
        // avoids double-padding the screens that add their own header insets.
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showChrome) {
                Column {
                    if (selectedKid.merged) {
                        com.shahaabapps.watchdog.feature.kids.PhoneSwitcherBar(
                            phones = selectedKid.phones.map {
                                it.childId to com.shahaabapps.watchdog.feature.kids.phoneLabel(it, selectedKid.phones)
                            },
                            selectedId = currentChildId,
                            onSelect = { id -> if (id != currentChildId) switchTab("$currentTab/$id") },
                        )
                    }
                    ParentBottomBar(currentTab = currentTab) { tab ->
                        switchTab("${tab.route}/$currentChildId")
                    }
                    // Back on Map or Apps goes to the Dashboard (it closed the app).
                    androidx.activity.compose.BackHandler(enabled = currentTab != Tab.OVERVIEW.route) {
                        switchTab("${Tab.OVERVIEW.route}/$currentChildId")
                    }
                }
            }
        },
    ) { padding ->
      Box(Modifier.fillMaxSize().padding(padding)) {
        NavHost(
            navController = navController,
            startDestination = "${Tab.OVERVIEW.route}/$initialChild",
            modifier = Modifier.fillMaxSize(),
            // Instant tab switches — no crossfade that would overlap two heavy
            // screens (the Map tab's live map) mid-transition.
            enterTransition = { androidx.compose.animation.EnterTransition.None },
            exitTransition = { androidx.compose.animation.ExitTransition.None },
            popEnterTransition = { androidx.compose.animation.EnterTransition.None },
            popExitTransition = { androidx.compose.animation.ExitTransition.None },
        ) {
            val childArg = listOf(navArgument("childId") { type = NavType.StringType })
            composable("overview/{childId}", childArg) {
                OverviewScreen(
                    onOpenMap = { switchTab("${Tab.MAP.route}/$currentChildId") },
                    onOpenAlerts = { navController.navigate("alerts/$currentChildId") { launchSingleTop = true } },
                    childNames = kids.map { (if (it == selectedKid) currentChildId else phoneToOpen(it)) to it.name },
                    selectedId = currentChildId,
                    onSelectChild = { id ->
                        switchTab("${Tab.OVERVIEW.route}/$id")
                    },
                    onAddChild = { navController.navigate("add") },
                    onManage = { navController.navigate("manage") },
                    // A readable guide (the walk-through, many steps long, is offered from it).
                    onOpenGuide = { navController.navigate("guide") { launchSingleTop = true } },
                    onSettings = { navController.navigate("settings") },
                    onSignOut = { viewModel.signOut() },
                    onVerifyConnection = { navController.navigate("verify/$currentChildId") },
                    onOpenInstallGuard = { navController.navigate("installguard/$currentChildId") },
                    onOpenChildLocks = { navController.navigate("childlocks/$currentChildId") },
                    onOpenPhone = { navController.navigate("phone/$currentChildId") { launchSingleTop = true } },
                    kidKeyOf = { id -> children.firstOrNull { it.childId == id }?.kidKey ?: id },
                )
            }
            composable("childlocks/{childId}", childArg) {
                com.shahaabapps.watchdog.feature.childlocks.ChildLocksScreen(onBack = { navController.popBackStack() })
            }
            composable(
                "installguard/{childId}?guide={guide}",
                childArg + navArgument("guide") { type = NavType.BoolType; defaultValue = false },
            ) { entry ->
                com.shahaabapps.watchdog.feature.installguard.InstallGuardScreen(
                    onBack = { navController.popBackStack() },
                    startGuide = entry.arguments?.getBoolean("guide") == true,
                )
            }
            composable("verify/{childId}", childArg) { entry ->
                com.shahaabapps.core.ui.theme.LighthouseType {
                    VerifyConnectionScreen(
                        childId = entry.arguments?.getString("childId").orEmpty(),
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                    )
                }
            }
            composable("map/{childId}", childArg) { GeofenceScreen(onBack = { }, showBack = false) }
            composable("phone/{childId}", childArg) {
                com.shahaabapps.watchdog.feature.overview.PhoneScreen(onBack = { navController.popBackStack() })
            }
            composable(
                "alerts/{childId}?requestId={requestId}&action={action}",
                listOf(
                    navArgument("childId") { type = NavType.StringType },
                    navArgument("requestId") { type = NavType.StringType; defaultValue = "" },
                    navArgument("action") { type = NavType.StringType; defaultValue = "VIEW" },
                ),
            ) {
                AlertsScreen(onBack = { navController.popBackStack() })
            }
            composable(
                "screentime/{childId}?app={app}",
                childArg + navArgument("app") { type = NavType.StringType; nullable = true; defaultValue = null },
            ) { entry ->
                // ?app= comes from a blocked-app alert: open that app's rule sheet.
                UsageScreen(
                    onBack = { },
                    embedded = true,
                    openApp = entry.arguments?.getString("app"),
                    onOpenWatched = { pkg ->
                        val app = pkg?.let { "?app=${android.net.Uri.encode(it)}" }.orEmpty()
                        navController.navigate("watched/$currentChildId$app") { launchSingleTop = true }
                    },
                )
            }
            composable(
                "watched/{childId}?app={app}",
                childArg + navArgument("app") { type = NavType.StringType; nullable = true; defaultValue = null },
            ) {
                com.shahaabapps.watchdog.feature.watch.WatchShotsScreen(onBack = { navController.popBackStack() })
            }
            composable("settings") {
                SettingsScreen(
                    onBack = { navController.popBackStack() },
                    onOpenSecurity = { navController.navigate("security") },
                    onOpenChangePassword = { navController.navigate("password") },
                    onOpenDiagnostics = { navController.navigate("diagnostics") },
                    onOpenGuide = startWalkthrough,
                    onReadGuide = { navController.navigate("guide") { launchSingleTop = true } },
                )
            }
            // App guide: the index (with the navy cover first when ?tour=true), then
            // one chapter pager per "guide/<chapterId>". No bottom bar on either.
            composable(
                "guide?tour={tour}",
                listOf(navArgument("tour") { type = NavType.BoolType; defaultValue = false }),
            ) { entry ->
                AppGuideIndexScreen(
                    showCover = entry.arguments?.getBoolean("tour") == true,
                    onOpenChapter = { id -> navController.navigate("guide/$id") },
                    onBack = { navController.popBackStack() },
                    onStartWalkthrough = startWalkthrough,
                )
            }
            composable(
                "guide/{chapterId}",
                listOf(navArgument("chapterId") { type = NavType.StringType }),
            ) { entry ->
                AppGuideChapterScreen(
                    startChapterId = entry.arguments?.getString("chapterId").orEmpty(),
                    childName = selectedKid.name,
                    onBack = { navController.popBackStack() },
                    onExit = exitGuide,
                    onShowMe = showFeatureGuide,
                )
            }
            composable("security") {
                com.shahaabapps.watchdog.feature.security.MfaScreen(onBack = { navController.popBackStack() })
            }
            composable("password") {
                com.shahaabapps.watchdog.feature.security.ChangePasswordScreen(onBack = { navController.popBackStack() })
            }
            composable("diagnostics") {
                com.shahaabapps.watchdog.feature.diagnostics.DiagnosticsScreen(onBack = { navController.popBackStack() })
            }
            composable("manage") {
                ManageChildrenScreen(
                    children = children,
                    viewModel = viewModel,
                    onRemove = { viewModel.removeChild(it) },
                    onAdd = { navController.navigate("add") },
                    onBack = { navController.popBackStack() },
                )
            }
            composable("add") {
                com.shahaabapps.core.ui.theme.LighthouseType {
                    AddChildScreen(profile = profile, linkState = linkState, viewModel = viewModel, onBack = { navController.popBackStack() })
                }
            }
        }
        // A newly paired phone: a new child, or another phone of one already here?
        val ls = linkState
        if (ls is LinkState.Success && ls.childId != null) {
            val newPhone = children.firstOrNull { it.childId == ls.childId }
            val others = kids.filter { ls.childId !in it.phoneIds }
            if (newPhone != null && newPhone.kid == null && others.isNotEmpty()) {
                com.shahaabapps.watchdog.feature.kids.AnotherPhoneDialog(
                    kids = others,
                    onPick = { kid ->
                        viewModel.clearLinkState()
                        viewModel.mergePhones(kid.phoneIds.first(), listOf(ls.childId), kid.name)
                    },
                    onNewChild = { viewModel.clearLinkState() },
                )
            }
        }
        val mergeState by viewModel.mergeState.collectAsStateWithLifecycle()
        com.shahaabapps.watchdog.feature.kids.MergeStateDialog(mergeState, onDismiss = viewModel::clearMergeState)
        val syncPending by viewModel.syncPending.collectAsStateWithLifecycle()
        val online by viewModel.online.collectAsStateWithLifecycle()
        val sessionExpired by viewModel.sessionExpired.collectAsStateWithLifecycle()
        if (sessionExpired) {
            SignedOutBanner(
                onSignIn = { viewModel.signOut() },
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = Spacing.md),
            )
        } else {
            SyncPill(
                pending = syncPending,
                online = online,
                childName = selectedKid.name,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = Spacing.md),
            )
        }
      }
    }
    // Over everything, bottom bar included.
    TourHost(tour, tourNavigator)
    }
    }
}

/**
 * Tells the parent when changes haven't reached the child's phone yet: right after
 * an offline save, "Saved – will reach Emma's phone when you're back online",
 * then a small "Waiting to sync"; "Syncing…" once back online, then "Synced".
 */
/** The sign-in stopped working: say so, instead of "Syncing…" forever. */
@Composable
private fun SignedOutBanner(onSignIn: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .padding(horizontal = Spacing.lg)
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(AppTheme.colors.destructive)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
    ) {
        Text(
            "You've been signed out. Sign in again to send your changes.",
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        androidx.compose.material3.TextButton(onClick = onSignIn) {
            Text("Sign in", color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun SyncPill(pending: Boolean, online: Boolean, childName: String, modifier: Modifier = Modifier) {
    var justSaved by remember { mutableStateOf(false) }
    var justSynced by remember { mutableStateOf(false) }
    var wasPending by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(pending) {
        if (pending && !wasPending) {
            justSynced = false
            justSaved = true
            wasPending = true
            kotlinx.coroutines.delay(5_000)
            justSaved = false
        } else if (!pending && wasPending) {
            wasPending = false
            justSaved = false
            justSynced = true
            kotlinx.coroutines.delay(2_500)
            justSynced = false
        }
    }
    val who = childName.ifBlank { "your child" }
    val text = when {
        pending && justSaved && !online -> "Saved – will reach $who's phone when you're back online"
        pending && online -> "Syncing…"
        pending -> "Waiting to sync"
        justSynced -> "Synced"
        else -> null
    }
    androidx.compose.animation.AnimatedVisibility(
        visible = text != null,
        enter = androidx.compose.animation.fadeIn(),
        exit = androidx.compose.animation.fadeOut(),
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .padding(horizontal = Spacing.lg)
                .clip(RoundedCornerShape(50))
                .background(if (pending) Color(0xFF00133F) else AppTheme.colors.success)
                .padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            androidx.compose.material3.Icon(
                if (pending) Icons.Filled.CloudOff else Icons.Filled.CloudDone,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text ?: "",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
}

@Composable
private fun ParentBottomBar(currentTab: String, onSelect: (Tab) -> Unit) {
    // Floating navy pill with a gold chip on the active tab (sign-in palette).
    val barColor = Color(0xFF00133F)
    Surface(
        shape = RoundedCornerShape(34.dp),
        color = barColor,
        shadowElevation = 12.dp,
        modifier = Modifier
            .navigationBarsPadding()
            .padding(horizontal = Spacing.lg, vertical = Spacing.sm)
            .fillMaxWidth()
            .tourTarget("nav.bar"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
            modifier = Modifier.fillMaxWidth().height(68.dp).padding(horizontal = 8.dp),
        ) {
            Tab.entries.forEach { tab ->
                val selected = currentTab == tab.route
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .height(48.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(if (selected) Color(0xFFF5B83D) else Color.Transparent)
                        .selectable(selected = selected, role = androidx.compose.ui.semantics.Role.Tab) { onSelect(tab) }
                        .padding(horizontal = if (selected) 18.dp else 12.dp),
                ) {
                    // Icons with the labels, as in Shield's bar: quicker to recognise.
                    val ink = if (selected) Color(0xFF00133F) else Color(0xFFC7D3F0)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.Icon(tab.icon, contentDescription = null, tint = ink, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            tab.label,
                            fontSize = 14.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                            color = ink,
                        )
                    }
                }
            }
        }
    }
}

/** Lighthouse-styled "child connected" success screen after first pairing. */
@Composable
private fun ConnectedChildScreen(childName: String?, onContinue: () -> Unit, onTour: () -> Unit) {
    val navy = Color(0xFF00133F)
    val gold = Color(0xFFF5B83D)
    val subtitle = Color(0xFFC7D3F0)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(navy)
            .statusBarsPadding()
            .padding(start = 24.dp, end = 24.dp, top = 56.dp, bottom = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        // The lighthouse, with a one-time tick and confetti burst over it.
        var celebrating by remember { mutableStateOf(true) }
        Box(modifier = Modifier.fillMaxWidth().height(230.dp), contentAlignment = Alignment.Center) {
            Image(
                painter = painterResource(R.drawable.ic_lighthouse_scene),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
            androidx.compose.animation.AnimatedVisibility(
                visible = celebrating,
                exit = androidx.compose.animation.fadeOut(),
            ) {
                com.shahaabapps.watchdog.ui.LottieAnim(
                    anim = com.shahaabapps.watchdog.ui.Anim.CONFETTI_CHECK,
                    loop = false,
                    onFinished = { celebrating = false },
                    modifier = Modifier.size(220.dp),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("ALL SET", color = gold, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            Text(
                "${childName?.ifBlank { null } ?: "Your child"} is connected",
                color = Color.White,
                fontFamily = AppFonts.lighthouse,
                fontSize = 30.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.7).sp,
                textAlign = TextAlign.Center,
            )
            Text(
                "Shield is running on their phone. You can adjust their rules any time.",
                color = subtitle,
                fontSize = 15.sp,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.weight(1f))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(gold)
                .clickable(onClick = onContinue),
            contentAlignment = Alignment.Center,
        ) {
            Text("Go to the dashboard", color = navy, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
        // Borderless secondary action, white on navy (the accent text button would vanish here).
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onTour),
            contentAlignment = Alignment.Center,
        ) {
            Text("Take the tour", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun AddChildScreen(
    profile: UserProfile,
    linkState: LinkState,
    viewModel: DashboardViewModel,
    onBack: (() -> Unit)? = null,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var hasCamera by remember {
        mutableStateOf(
            androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.CAMERA) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED,
        )
    }
    val cameraPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasCamera = granted
    }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        if (!hasCamera) cameraPermLauncher.launch(android.Manifest.permission.CAMERA)
    }
    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val contents = withContext(Dispatchers.IO) { QrImageDecoder.decodeFromUri(context, uri) }
                if (contents != null) viewModel.onQrScanned(contents) else viewModel.onImageDecodeFailed()
            }
        }
    }

    val navy = Color(0xFF00133F)
    val gold = Color(0xFFF5B83D)
    val subtitle = Color(0xFFC7D3F0)
    Column(modifier = Modifier.fillMaxSize().background(navy)) {
        // Navy header.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (onBack != null) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .border(BorderStroke(1.5.dp, Color(0xFF3A5AA8)), CircleShape)
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) {
                    androidx.compose.material3.Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
            } else {
                Spacer(Modifier.height(8.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                    Text(
                        "Pair your child's phone",
                        fontFamily = AppFonts.lighthouse,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.7).sp,
                        color = Color.White,
                    )
                    Text(
                        "On the child's phone, open Shield and show its code. Point your camera at it.",
                        fontSize = 14.sp,
                        color = subtitle,
                    )
                }
                com.shahaabapps.watchdog.ui.LottieAnim(
                    anim = com.shahaabapps.watchdog.ui.Anim.CORGI_WALK,
                    modifier = Modifier.size(width = 120.dp, height = 96.dp),
                )
            }
        }
        // White sheet.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(Color.White)
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (linkState is LinkState.AwaitingApproval) {
                // Code accepted; nothing is linked until the child's phone approves.
                Text(
                    "Almost done",
                    color = navy,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    "On your child's phone, Shield is asking to connect your account. Tap Approve there.",
                    color = Color(0xFF5C4A1E),
                    fontSize = 15.sp,
                    textAlign = TextAlign.Center,
                )
                com.shahaabapps.core.ui.components.AppLoader(size = 28.dp, color = navy, strokeWidth = 3.dp)
                Text(
                    "Cancel",
                    color = navy,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { viewModel.clearLinkState() }.padding(8.dp),
                )
                return@Column
            }
            if (linkState is LinkState.Error) {
                Text(linkState.message, color = Color(0xFFC1362B), textAlign = TextAlign.Center)
            }
            QrScanner(
                hasCamera = hasCamera,
                onRequestPermission = { cameraPermLauncher.launch(android.Manifest.permission.CAMERA) },
                onDecoded = { viewModel.onQrScanned(it) },
                modifier = Modifier.padding(top = Spacing.sm),
            )
            Spacer(Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(gold)
                    .clickable {
                        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text("Scan QR from gallery", color = navy, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
            // Shield also shows the code as text ("Or enter this code"): type it here.
            var typedCode by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
            val cleanCode = typedCode.uppercase().filter { it.isLetterOrDigit() }
            Text(
                "Can't scan? Type the 8-character code shown in Shield. You'll be asked to scan it once later, to verify the encrypted connection.",
                color = Color(0xFF4A5878),
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
            )
            androidx.compose.material3.OutlinedTextField(
                value = typedCode,
                onValueChange = { typedCode = it.take(12) },
                placeholder = { Text("ABCD EFGH") },
                singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Characters,
                    autoCorrectEnabled = false,
                    imeAction = androidx.compose.ui.text.input.ImeAction.Go,
                ),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                    onGo = { if (cleanCode.length == 8) viewModel.onManualCode(cleanCode) },
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (cleanCode.length == 8) navy else navy.copy(alpha = 0.3f))
                    .clickable(enabled = cleanCode.length == 8) { viewModel.onManualCode(cleanCode) },
                contentAlignment = Alignment.Center,
            ) {
                Text("Connect with code", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/**
 * Guided re-scan to verify an already-linked child's E2EE key out-of-band: scan
 * the QR shown on the child's phone to pin its key, without re-linking. Pops back
 * on success.
 */
@Composable
private fun VerifyConnectionScreen(
    childId: String,
    viewModel: DashboardViewModel,
    onBack: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val verifyState by viewModel.verifyState.collectAsStateWithLifecycle()
    var hasCamera by remember {
        mutableStateOf(
            androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.CAMERA) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED,
        )
    }
    val cameraPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasCamera = granted
    }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val contents = withContext(Dispatchers.IO) { QrImageDecoder.decodeFromUri(context, uri) }
                viewModel.verifyKeyFromQr(contents, expectedChildId = childId)
            }
        }
    }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        if (!hasCamera) cameraPermLauncher.launch(android.Manifest.permission.CAMERA)
    }
    androidx.compose.runtime.LaunchedEffect(verifyState) {
        if (verifyState is com.shahaabapps.watchdog.feature.dashboard.VerifyState.Success) {
            viewModel.clearVerifyState()
            onBack()
        }
    }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { viewModel.clearVerifyState() } }

    val navy = Color(0xFF00133F)
    val subtitle = Color(0xFFC7D3F0)
    Column(modifier = Modifier.fillMaxSize().background(navy)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .border(BorderStroke(1.5.dp, Color(0xFF3A5AA8)), CircleShape)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.material3.Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Verify secure connection",
                    fontFamily = AppFonts.lighthouse,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.7).sp,
                    color = Color.White,
                )
                Text(
                    "On the child's phone, open Shield → Settings → \"Show secure code\", then scan it here.",
                    fontSize = 14.sp,
                    color = subtitle,
                )
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(Color.White)
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            (verifyState as? com.shahaabapps.watchdog.feature.dashboard.VerifyState.Error)?.let {
                Text(it.message, color = Color(0xFFC1362B), textAlign = TextAlign.Center)
            }
            QrScanner(
                hasCamera = hasCamera,
                onRequestPermission = { cameraPermLauncher.launch(android.Manifest.permission.CAMERA) },
                onDecoded = { viewModel.verifyKeyFromQr(it, expectedChildId = childId) },
                modifier = Modifier.padding(top = Spacing.sm),
            )
            Spacer(Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFFF5B83D))
                    .clickable {
                        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text("Scan QR from gallery", color = navy, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }

            // Recovery path: if encrypted data (location/history) won't load — e.g.
            // after this phone was reinstalled and its key rotated — re-request the
            // child to re-wrap the key, without needing a QR scan.
            val reconcileBusy by viewModel.reconcileBusy.collectAsStateWithLifecycle()
            Spacer(Modifier.height(4.dp))
            Text(
                "Location or history stuck on “unknown”?",
                color = AppTheme.colors.secondaryLabel,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .border(BorderStroke(1.5.dp, Color(0xFF3A5AA8)), RoundedCornerShape(16.dp))
                    .clickable(enabled = !reconcileBusy) { viewModel.reconcileSecureLink(childId) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (reconcileBusy) "Reconnecting…" else "Reconcile secure link",
                    color = navy,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            if (reconcileBusy) {
                Text(
                    "Asked the child device to re-share its key. If it's online, location should return in a moment.",
                    color = AppTheme.colors.secondaryLabel,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/**
 * Live QR scanner inside a dark rounded viewport with a teal frame (prototype
 * Pair). The camera preview runs in-screen via an embedded barcode view, paused
 * and resumed with the composition lifecycle. Falls back to an "Enable camera"
 * prompt until the CAMERA permission is granted.
 */
@Composable
private fun QrScanner(
    hasCamera: Boolean,
    onRequestPermission: () -> Unit,
    onDecoded: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(260.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(Color(0xFF00133F)),
        contentAlignment = Alignment.Center,
    ) {
        if (hasCamera) {
            val barcodeView = remember { mutableStateOf<com.journeyapps.barcodescanner.CompoundBarcodeView?>(null) }
            val decoded = remember { mutableStateOf(false) }
            val currentOnDecoded by androidx.compose.runtime.rememberUpdatedState(onDecoded)
            androidx.compose.ui.viewinterop.AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    com.journeyapps.barcodescanner.CompoundBarcodeView(ctx).apply {
                        setStatusText("")
                        this.barcodeView.decoderFactory =
                            com.journeyapps.barcodescanner.DefaultDecoderFactory(listOf(com.google.zxing.BarcodeFormat.QR_CODE))
                        decodeContinuous(object : com.journeyapps.barcodescanner.BarcodeCallback {
                            override fun barcodeResult(result: com.journeyapps.barcodescanner.BarcodeResult) {
                                val text = result.text ?: return
                                if (!decoded.value) {
                                    decoded.value = true
                                    currentOnDecoded(text)
                                }
                            }
                        })
                        barcodeView.value = this
                    }
                },
            )
            val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
            androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
                val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                    when (event) {
                        androidx.lifecycle.Lifecycle.Event.ON_RESUME -> barcodeView.value?.resume()
                        androidx.lifecycle.Lifecycle.Event.ON_PAUSE -> barcodeView.value?.pause()
                        else -> {}
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                barcodeView.value?.resume()
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                    barcodeView.value?.pause()
                }
            }
            // Teal scan frame over the preview.
            Box(
                modifier = Modifier
                    .size(172.dp)
                    .border(4.dp, AppTheme.colors.accent, RoundedCornerShape(16.dp)),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(172.dp)
                    .border(4.dp, AppTheme.colors.accent, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.material3.Icon(
                    Icons.Filled.QrCodeScanner,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(56.dp),
                )
            }
            Text(
                "Enable camera",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 18.dp)
                    .clip(RoundedCornerShape(50))
                    .background(AppTheme.colors.accent)
                    .clickable(onClick = onRequestPermission)
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun SimpleHeader(title: String, onBack: () -> Unit, guide: String? = null) {
    Surface(color = AppTheme.colors.card) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 6.dp, end = 18.dp, top = 10.dp, bottom = 10.dp),
        ) {
            androidx.compose.material3.IconButton(onClick = onBack) {
                androidx.compose.material3.Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
            Text(
                title,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(start = 4.dp).weight(1f),
            )
            guide?.let { com.shahaabapps.watchdog.feature.guide.ShowMeHowButton(it) }
        }
    }
}

/** Who supervises a child, with a way to ask its phone to remove another parent. */
@Composable
private fun ParentsDialog(
    state: DashboardViewModel.ParentsDialog,
    myUid: String?,
    onRemove: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var confirm by remember { mutableStateOf<com.shahaabapps.core.firebase.child.ParentInfo?>(null) }
    confirm?.let { p ->
        com.shahaabapps.core.ui.components.ConfirmDialog(
            title = "Remove ${p.email.ifBlank { "this parent" }}?",
            message = "${state.childName}'s phone will be asked to approve. Only then does this account stop " +
                "seeing ${state.childName}'s location and activity. Every parent is told.",
            confirmText = "Ask to remove",
            onConfirm = { onRemove(p.uid); confirm = null },
            onDismiss = { confirm = null },
        )
    }
    com.shahaabapps.core.ui.components.AppDialog(
        onDismiss = onDismiss,
        title = "Parents of ${state.childName}",
        icon = Icons.Filled.People,
        dismissText = "Close",
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            val parents = state.parents
            if (parents == null) {
                com.shahaabapps.core.ui.components.AppLoader(size = 22.dp)
            } else {
                parents.forEach { p ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                p.email.ifBlank { "A parent account" } + if (p.uid == myUid) " (you)" else "",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (p.uid in state.pendingRemovals) {
                                Text(
                                    "Removal waiting for approval on ${state.childName}'s phone",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppTheme.colors.secondaryLabel,
                                )
                            }
                        }
                        if (p.uid != myUid && p.uid !in state.pendingRemovals) {
                            androidx.compose.material3.TextButton(enabled = !state.busy, onClick = { confirm = p }) {
                                Text("Remove", color = AppTheme.colors.destructive)
                            }
                        }
                    }
                }
            }
            state.message?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = AppTheme.colors.secondaryLabel)
            }
        }
    }
}

@Composable
private fun ManageChildrenScreen(
    children: List<ChildAccount>,
    viewModel: DashboardViewModel,
    onRemove: (String) -> Unit,
    onAdd: () -> Unit,
    onBack: () -> Unit,
) {
    var confirm by remember { mutableStateOf<ChildAccount?>(null) }
    var pendingReconnectId by remember { mutableStateOf<String?>(null) }
    val reconnectState by viewModel.reconnectState.collectAsStateWithLifecycle()
    val parentsDialog by viewModel.parentsDialog.collectAsStateWithLifecycle()
    val pendingRestores by viewModel.pendingRestores.collectAsStateWithLifecycle()
    val kids = remember(children) { com.shahaabapps.watchdog.feature.kids.groupKids(children) }
    val kidOf = remember(kids) { kids.flatMap { k -> k.phones.map { it.childId to k } }.toMap() }
    // Phones of one child listed together.
    val ordered = remember(kids) { kids.flatMap { it.phones } }
    var merging by remember { mutableStateOf<Set<String>?>(null) }
    var separate by remember { mutableStateOf<ChildAccount?>(null) }
    val mergePreview by viewModel.mergePreview.collectAsStateWithLifecycle()
    merging?.let { pre ->
        com.shahaabapps.watchdog.feature.kids.MergePhonesDialog(
            kids = kids,
            preview = mergePreview,
            preselected = pre,
            onPreview = viewModel::loadMergePreview,
            onMerge = { keep, others, name -> merging = null; viewModel.mergePhones(keep, others, name) },
            onDismiss = { merging = null },
        )
    }
    separate?.let { phone ->
        val kid = kidOf[phone.childId]
        val label = com.shahaabapps.watchdog.feature.kids.phoneLabel(phone, kid?.phones.orEmpty())
        val kidName = kid?.name ?: "the child"
        com.shahaabapps.core.ui.components.ConfirmDialog(
            title = "Separate this phone?",
            message = "$label shows as its own child again. It keeps the rules it has now, " +
                "but changes to the rules of $kidName stop reaching it.",
            confirmText = "Separate",
            onConfirm = { viewModel.unmergePhone(phone.childId); separate = null },
            onDismiss = { separate = null },
        )
    }
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()

    val scanLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
        val id = pendingReconnectId
        if (id != null) viewModel.reconnectChild(id, result.contents)
        pendingReconnectId = null
    }
    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        val id = pendingReconnectId
        pendingReconnectId = null
        if (uri != null && id != null) {
            scope.launch {
                val contents = withContext(Dispatchers.IO) { QrImageDecoder.decodeFromUri(context, uri) }
                viewModel.reconnectChild(id, contents)
            }
        }
    }
    fun launchReconnectScan(childId: String) {
        pendingReconnectId = childId
        scanLauncher.launch(
            ScanOptions().setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                .setPrompt("Scan the QR on the reinstalled Shield").setBeepEnabled(false)
                .setOrientationLocked(false),
        )
    }
    fun launchReconnectFromGallery(childId: String) {
        pendingReconnectId = childId
        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    confirm?.let { child ->
        com.shahaabapps.core.ui.components.ConfirmDialog(
            title = "Remove ${child.profile.name.ifBlank { "this child" }}?",
            message = "This unlinks your account from this phone. If you're its last parent, Shield's restrictions turn off and it shows as no longer supervised. You can re-pair anytime.",
            confirmText = "Remove",
            onConfirm = { onRemove(child.childId); confirm = null },
            onDismiss = { confirm = null },
        )
    }

    parentsDialog?.let { pd ->
        ParentsDialog(pd, myUid = viewModel.myUid, onRemove = viewModel::requestRemoval, onDismiss = viewModel::closeParents)
    }

    when (val rs = reconnectState) {
        is ReconnectState.Working -> com.shahaabapps.core.ui.components.AppDialog(
            onDismiss = { },
            title = "Restoring…",
            dismissText = null,
            dismissOnOutsideTouch = false,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                com.shahaabapps.core.ui.components.AppLoader(size = 22.dp)
                Text("  Handing this child's data back to the phone.")
            }
        }
        is ReconnectState.Success -> com.shahaabapps.core.ui.components.AppDialog(
            onDismiss = viewModel::clearReconnectState,
            title = if (rs.waitMinutes > 0) "Restore waiting" else "Phone restored",
            icon = Icons.Filled.CheckCircle,
            dismissText = "Done",
        ) {
            Text(
                if (rs.waitMinutes > 0)
                    "Another parent also supervises this child, so the restore waits about ${rs.waitMinutes} minutes " +
                        "in case they want to stop it. Keep Shield open on the reinstalled phone; it restarts once when it's done."
                else
                    "The reinstalled phone is becoming this child again, with all its places, rules and history. It takes a minute and Shield restarts once on that phone.",
                textAlign = TextAlign.Center,
            )
        }
        is ReconnectState.Error -> com.shahaabapps.core.ui.components.AppDialog(
            onDismiss = viewModel::clearReconnectState,
            title = "Couldn't restore",
            dismissText = "OK",
        ) {
            Text(rs.message, textAlign = TextAlign.Center)
        }
        ReconnectState.Idle -> Unit
    }

    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    TourScroller(listState)
    Column(modifier = Modifier.fillMaxSize().background(AppTheme.colors.groupedBackground)) {
        SimpleHeader(title = "Children", onBack = onBack, guide = com.shahaabapps.watchdog.feature.guide.FeatureGuides.CHILDREN)
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            items(ordered, key = { it.childId }) { child ->
                val kid = kidOf[child.childId]
                val merged = kid?.merged == true
                if (kid != null && merged && kid.phones.first() == child) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = Spacing.sm, bottom = 2.dp),
                    ) {
                        Avatar(name = kid.name, photoUrl = kid.photoUrl, size = 32.dp, childId = kid.key)
                        Text(
                            "${kid.name} · ${kid.phones.size} phones",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(start = Spacing.sm),
                        )
                    }
                }
                val online = child.device.lastSeenMillis > 0 &&
                    System.currentTimeMillis() - child.device.lastSeenMillis < 5 * 60_000L
                // The tour spotlights the first child's card and its ⋮ menu.
                val first = child.childId == children.first().childId
                fun Modifier.tour(id: String) = if (first) tourTarget(id) else this
                com.shahaabapps.core.ui.components.CupertinoCard(modifier = Modifier.tour("manage.card")) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Avatar(name = child.profile.name.ifBlank { "Child" }, photoUrl = child.profile.photoUrl, size = 48.dp, childId = child.kidKey)
                        Column(modifier = Modifier.weight(1f).padding(start = Spacing.md)) {
                            Text(
                                if (kid != null && merged) com.shahaabapps.watchdog.feature.kids.phoneLabel(child, kid.phones)
                                else child.profile.name.ifBlank { "Child" },
                                style = MaterialTheme.typography.titleMedium,
                            )
                            com.shahaabapps.core.ui.components.StatusChip(
                                text = if (online) "Online" else "Offline",
                                color = if (online) AppTheme.colors.success else AppTheme.colors.secondaryLabel,
                            )
                            if (child.childId in pendingRestores) {
                                androidx.compose.material3.TextButton(
                                    onClick = { viewModel.cancelRestore(child.childId) },
                                    modifier = Modifier.tourTarget("manage.restoreWaiting"),
                                ) {
                                    Text("Restore waiting · Cancel", color = AppTheme.colors.destructive)
                                }
                            }
                        }
                        var menu by remember { mutableStateOf(false) }
                        var renaming by remember { mutableStateOf(false) }
                        if (renaming) {
                            var newName by remember { mutableStateOf(child.profile.name) }
                            var renameError by remember { mutableStateOf<String?>(null) }
                            com.shahaabapps.core.ui.components.AppDialog(
                                onDismiss = { renaming = false },
                                title = "Rename child",
                                confirmText = "Save",
                                confirmEnabled = newName.isNotBlank(),
                                onConfirm = {
                                    viewModel.renameChild(child.childId, newName) { err ->
                                        if (err == null) renaming = false else renameError = err
                                    }
                                },
                            ) {
                                androidx.compose.material3.OutlinedTextField(
                                    value = newName,
                                    onValueChange = { newName = it.take(60) },
                                    singleLine = true,
                                    placeholder = { Text("Name") },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                renameError?.let { Text(it, color = AppTheme.colors.destructive) }
                            }
                        }
                        if (first) TourScene("manage.menu") { menu = it }
                        Box {
                            androidx.compose.material3.IconButton(onClick = { menu = true }, modifier = Modifier.tour("manage.more")) {
                                androidx.compose.material3.Icon(
                                    Icons.Filled.MoreVert,
                                    contentDescription = "More",
                                    tint = AppTheme.colors.secondaryLabel,
                                )
                            }
                            androidx.compose.material3.DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                if (first) TourLayer()
                                androidx.compose.material3.DropdownMenuItem(
                                    modifier = Modifier.tour("menu.rename"),
                                    text = { Text("Rename") },
                                    onClick = { menu = false; renaming = true },
                                    leadingIcon = { androidx.compose.material3.Icon(Icons.Filled.Edit, contentDescription = null, tint = AppTheme.colors.accent) },
                                )
                                androidx.compose.material3.DropdownMenuItem(
                                    modifier = Modifier.tour("menu.parents"),
                                    text = { Text("Parents") },
                                    onClick = {
                                        menu = false
                                        viewModel.openParents(child.childId, child.profile.name.ifBlank { "your child" })
                                    },
                                    leadingIcon = { androidx.compose.material3.Icon(Icons.Filled.People, contentDescription = null, tint = AppTheme.colors.accent) },
                                )
                                androidx.compose.material3.DropdownMenuItem(
                                    modifier = Modifier.tour("menu.restoreScan"),
                                    text = { Text("Restore reinstalled phone: scan its code") },
                                    onClick = { menu = false; launchReconnectScan(child.childId) },
                                    leadingIcon = { androidx.compose.material3.Icon(Icons.Filled.QrCodeScanner, contentDescription = null, tint = AppTheme.colors.accent) },
                                )
                                androidx.compose.material3.DropdownMenuItem(
                                    modifier = Modifier.tour("menu.restoreGallery"),
                                    text = { Text("Restore reinstalled phone: choose a photo of the code") },
                                    onClick = { menu = false; launchReconnectFromGallery(child.childId) },
                                    leadingIcon = { androidx.compose.material3.Icon(Icons.Filled.Image, contentDescription = null, tint = AppTheme.colors.accent) },
                                )
                                if (kid != null && merged) {
                                    androidx.compose.material3.DropdownMenuItem(
                                        text = { Text("Separate from ${kid.name}") },
                                        onClick = { menu = false; separate = child },
                                        leadingIcon = { androidx.compose.material3.Icon(Icons.Filled.PhoneAndroid, contentDescription = null, tint = AppTheme.colors.accent) },
                                    )
                                } else if (kids.size >= 2) {
                                    androidx.compose.material3.DropdownMenuItem(
                                        text = { Text("Merge with another phone…") },
                                        onClick = { menu = false; merging = setOf(kid?.key ?: child.childId) },
                                        leadingIcon = { androidx.compose.material3.Icon(Icons.Filled.PhoneAndroid, contentDescription = null, tint = AppTheme.colors.accent) },
                                    )
                                }
                                androidx.compose.material3.DropdownMenuItem(
                                    modifier = Modifier.tour("menu.remove"),
                                    text = { Text("Remove", color = AppTheme.colors.destructive) },
                                    onClick = { menu = false; confirm = child },
                                    leadingIcon = { androidx.compose.material3.Icon(Icons.Filled.Delete, contentDescription = null, tint = AppTheme.colors.destructive) },
                                )
                            }
                        }
                    }
                }
            }
            item {
                Text(
                    "Shield reinstalled on a child's phone? Don't add it as a new child: use ⋮ → \"Restore reinstalled phone\" on that child and scan its QR. Its places, rules and history stay.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppTheme.colors.secondaryLabel,
                    modifier = Modifier.padding(vertical = Spacing.sm),
                )
                CupertinoPrimaryButton(
                    text = "Add a child",
                    onClick = onAdd,
                    modifier = Modifier.padding(top = Spacing.sm).tourTarget("manage.add"),
                )
                if (kids.size >= 2) {
                    Text(
                        "One child with two phones? Merge them, so they show as one child and share their rules.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppTheme.colors.secondaryLabel,
                        modifier = Modifier.padding(top = Spacing.md),
                    )
                    androidx.compose.material3.OutlinedButton(
                        onClick = { merging = emptySet() },
                        modifier = Modifier.fillMaxWidth().padding(top = Spacing.xs).tourTarget("manage.merge"),
                    ) {
                        androidx.compose.material3.Icon(Icons.Filled.PhoneAndroid, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("  Merge with another phone")
                    }
                }
            }
        }
    }
}

/** The child last selected, so Watch Dog reopens on them. */
private object LastChild {
    private const val PREFS = "shell"
    fun get(context: android.content.Context): String? =
        context.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE).getString("lastChild", null)
    fun set(context: android.content.Context, id: String) {
        context.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE).edit().putString("lastChild", id).apply()
    }
}
