package com.shahaabapps.watchdog.ui.shell

import androidx.activity.compose.BackHandler
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Map
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.shahaabapps.core.common.Diag
import com.shahaabapps.core.model.UserProfile
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.LighthouseType
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.LocalTour
import com.shahaabapps.core.ui.tour.TourController
import com.shahaabapps.core.ui.tour.TourExit
import com.shahaabapps.core.ui.tour.TourHost
import com.shahaabapps.watchdog.feature.dashboard.DashboardViewModel
import com.shahaabapps.watchdog.feature.dashboard.LinkState
import com.shahaabapps.watchdog.feature.guide.AppGuidePrefs
import com.shahaabapps.watchdog.feature.guide.FeatureGuides
import com.shahaabapps.watchdog.feature.guide.Walkthrough
import com.shahaabapps.watchdog.feature.installguard.InstallGuide
import com.shahaabapps.watchdog.feature.kids.AnotherPhoneDialog
import com.shahaabapps.watchdog.feature.kids.KidView
import com.shahaabapps.watchdog.feature.kids.MergeStateDialog
import com.shahaabapps.watchdog.feature.kids.PhoneSwitcherBar
import com.shahaabapps.watchdog.feature.kids.groupKids
import com.shahaabapps.watchdog.feature.kids.phoneLabel
import com.shahaabapps.watchdog.ui.PawLoading
import com.shahaabapps.watchdog.ui.RequestDeepLink
import kotlinx.coroutines.delay

internal enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    OVERVIEW("overview", "Dashboard", Icons.Filled.GridView),
    MAP("map", "Map", Icons.Filled.Map),
    SCREENTIME("screentime", "Apps", Icons.Filled.Apps),
}

@Composable
fun ParentShell(
    profile: UserProfile,
    deepLink: RequestDeepLink? = null,
    onDeepLinkHandled: () -> Unit = {},
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    // One source for both, so "loaded" and "the list" can never disagree.
    val childrenOrNull by viewModel.childrenOrNull.collectAsStateWithLifecycle()
    val children = childrenOrNull.orEmpty()
    val loading = childrenOrNull == null
    val linkState by viewModel.linkState.collectAsStateWithLifecycle()

    // After signing in with a 2FA backup code, 2FA is off: prompt once to set it up again.
    var showMfaOffNotice by rememberSaveable { mutableStateOf(viewModel.consumeBackupCodeSignInNotice()) }

    // Show a one-time "connected" screen after the first child is paired during
    // onboarding (we only arrived here from the empty/first-run state).
    var justConnected by rememberSaveable { mutableStateOf(false) }
    var sawEmpty by rememberSaveable { mutableStateOf(false) }
    // "Take the tour" on the connected screen starts the walk-through once the shell is up.
    var pendingTour by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(children) { if (children.isEmpty()) sawEmpty = true }
    // The child just linked, so "… is connected" names them, not the first child.
    var connectedChildId by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(linkState) {
        val state = linkState
        if (state is LinkState.Success) {
            connectedChildId = state.childId
            if (sawEmpty) justConnected = true
        }
    }

    // Ask for notification permission on first launch (Android 13+).
    val notifContext = LocalContext.current
    RequestNotificationPermission(notifContext)

    // The App guide's "seen" flag (it auto-opens once per phone).
    val guidePrefs = remember { AppGuidePrefs(notifContext) }

    if (loading && children.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            PawLoading(label = "Loading your family…")
        }
        return
    }

    if (children.isEmpty()) {
        LighthouseType {
            AddChildScreen(profile = profile, linkState = linkState, viewModel = viewModel)
        }
        return
    }

    if (justConnected) {
        LighthouseType {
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
    val shellContext = LocalContext.current
    val initialChild = rememberSaveable {
        LastChild.get(shellContext)?.takeIf { id -> children.any { it.childId == id } } ?: children.first().childId
    }
    val navController = rememberNavController()
    val signingOut by viewModel.signingOut.collectAsStateWithLifecycle()
    if (signingOut) SigningOutDialog()
    // Diagnostics: which screen the parent is on (route only, no ids' contents).
    LaunchedEffect(navController) {
        navController.currentBackStackEntryFlow.collect { entry ->
            Diag.info("screen", entry.destination.route ?: "?")
        }
    }
    val backEntry by navController.currentBackStackEntryAsState()
    val route = backEntry?.destination?.route
    val currentTab = route?.substringBefore("/") ?: Tab.OVERVIEW.route
    // Routes without a child (guide, settings, …) keep the child last picked on a tab.
    val routeChildId = backEntry?.arguments?.getString("childId")
    var lastChildId by rememberSaveable { mutableStateOf(initialChild) }
    SideEffect { if (routeChildId != null) lastChildId = routeChildId }
    val currentChildId = routeChildId ?: lastChildId
    LaunchedEffect(currentChildId) { LastChild.set(shellContext, currentChildId) }
    val showChrome = Tab.entries.any { it.route == currentTab }

    val selectedChild = children.firstOrNull { it.childId == currentChildId } ?: children.first()
    // Phones of the same child show as one child, with a phone switcher.
    val kids = remember(children) { groupKids(children) }
    val selectedKid = kids.firstOrNull { currentChildId in it.phoneIds } ?: kids.first()
    // The phone last open for each child, so picking the child goes back to it.
    val lastPhone = remember { mutableMapOf<String, String>() }
    SideEffect { lastPhone[selectedKid.key] = selectedChild.childId }
    fun phoneToOpen(kid: KidView): String =
        lastPhone[kid.key]?.takeIf { it in kid.phoneIds } ?: kid.phoneIds.first()
    // Bring the child's phones back in line if a save reached only some of them.
    LaunchedEffect(selectedKid.key, selectedKid.phoneIds) {
        viewModel.repairKid(selectedKid.key, selectedKid.phoneIds)
    }

    // One consistent way to move between tab destinations: see navigateToTab.
    val savedTabChild = remember(navController) { mutableMapOf<String, String>() }
    val switchTab: (String) -> Unit = remember(navController) {
        { route -> navigateToTab(navController, savedTabChild, route) }
    }

    // If the selected child no longer exists (e.g. after a reconnect replaced its
    // id, or a remove), move the UI to a child that does — otherwise the screens
    // keep observing a deleted child and show "offline / no data".
    LaunchedEffect(children, currentChildId, currentTab) {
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
    LaunchedEffect(deepLink, children) {
        val link = deepLink ?: return@LaunchedEffect
        if (children.isEmpty()) return@LaunchedEffect
        openDeepLink(link, children, navController, switchTab, onDeepLinkHandled)
    }

    // The walk-through: coach marks over the real screens, one control at a time.
    // It moves between screens itself; when it ends (Done or Skip) it returns to
    // Home, or opens the chapter guide from the last step's "Read the full guide".
    val tour = remember { TourController() }
    val tourNavigator = remember(navController) {
        ShellTourNavigator(navController, switchTab) { lastChildId }
    }
    val startWalkthrough: () -> Unit = {
        if (!tour.active) {
            tour.start(Walkthrough.steps, finalLink = "Read the full guide") { exit ->
                guidePrefs.markWalkthroughSeen()
                // The walk-through shows App installs, so the "new" note isn't needed.
                guidePrefs.markFeatureTourSeen(InstallGuide.ID)
                switchTab("${Tab.OVERVIEW.route}/$lastChildId")
                if (exit == TourExit.FinalLink) navController.navigate("guide") { launchSingleTop = true }
            }
        }
    }

    // The walk-through starts by itself once per phone, the first time the family
    // dashboard shows (not over a notification deep link), or on "Take the tour".
    // It waits for the "Two-factor is off" notice, and only starts over Home.
    var tourAutoShown by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(pendingTour, showMfaOffNotice) {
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
    LaunchedEffect(showMfaOffNotice, children.isNotEmpty()) {
        if (whatsNewShown || showMfaOffNotice || deepLink != null || children.isEmpty()) return@LaunchedEffect
        if (!guidePrefs.walkthroughSeen ||
            guidePrefs.featureTourSeen(InstallGuide.ID)
        ) return@LaunchedEffect
        delay(800) // let Home settle
        val onHome = navController.currentDestination?.route?.startsWith(Tab.OVERVIEW.route) ?: false
        if (!onHome || tour.active) return@LaunchedEffect
        whatsNewShown = true
        tour.start(
            InstallGuide.whatsNew,
            finalLink = "Show me how",
        ) { exit ->
            guidePrefs.markFeatureTourSeen(InstallGuide.ID)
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
        if (id == FeatureGuides.INSTALLS) {
            navController.navigate("installguard/$lastChildId?guide=true") { launchSingleTop = true }
        } else if (!tour.active) {
            tour.start(FeatureGuides.steps(id))
        }
    }

    if (showMfaOffNotice) {
        MfaOffNotice(
            onDismiss = { showMfaOffNotice = false },
            onSetUp = {
                showMfaOffNotice = false
                navController.navigate("security") { launchSingleTop = true }
            },
        )
    }

    CompositionLocalProvider(LocalTour provides tour) {
        Box(Modifier.fillMaxSize()) {
            Scaffold(
                containerColor = AppTheme.colors.groupedBackground,
                // No top bar: each screen owns its top (status-bar) inset. Zeroing the
                // content insets keeps the Map full-bleed behind the status bar and
                // avoids double-padding the screens that add their own header insets.
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    if (showChrome) {
                        Column {
                            if (selectedKid.merged) {
                                PhoneSwitcherBar(
                                    phones = selectedKid.phones.map {
                                        it.childId to phoneLabel(it, selectedKid.phones)
                                    },
                                    selectedId = currentChildId,
                                    onSelect = { id -> if (id != currentChildId) switchTab("$currentTab/$id") },
                                )
                            }
                            ParentBottomBar(currentTab = currentTab) { tab ->
                                switchTab("${tab.route}/$currentChildId")
                            }
                            // Back on Map or Apps goes to the Dashboard (it closed the app).
                            BackHandler(enabled = currentTab != Tab.OVERVIEW.route) {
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
                        enterTransition = { EnterTransition.None },
                        exitTransition = { ExitTransition.None },
                        popEnterTransition = { EnterTransition.None },
                        popExitTransition = { ExitTransition.None },
                    ) {
                        parentNavGraph(
                            navController = navController,
                            profile = profile,
                            viewModel = viewModel,
                            children = { children },
                            linkState = { linkState },
                            kids = kids,
                            selectedKid = selectedKid,
                            currentChildId = currentChildId,
                            phoneToOpen = { phoneToOpen(it) },
                            switchTab = switchTab,
                            startWalkthrough = startWalkthrough,
                            exitGuide = exitGuide,
                            showFeatureGuide = showFeatureGuide,
                        )
                    }
                    // A newly paired phone: a new child, or another phone of one already here?
                    val ls = linkState
                    if (ls is LinkState.Success && ls.childId != null) {
                        val newPhone = children.firstOrNull { it.childId == ls.childId }
                        val others = kids.filter { ls.childId !in it.phoneIds }
                        if (newPhone != null && newPhone.kid == null && others.isNotEmpty()) {
                            AnotherPhoneDialog(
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
                    MergeStateDialog(mergeState, onDismiss = viewModel::clearMergeState)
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
