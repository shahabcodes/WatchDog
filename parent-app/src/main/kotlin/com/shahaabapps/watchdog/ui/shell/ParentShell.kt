package com.shahaabapps.watchdog.ui.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.shahaabapps.core.common.Diag
import com.shahaabapps.core.model.DeviceKind
import com.shahaabapps.core.ui.components.LocalChildCharacters
import com.shahaabapps.core.ui.components.LocalChildPhotos
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.LighthouseType
import com.shahaabapps.core.ui.theme.LocalChildColors
import com.shahaabapps.core.ui.tour.LocalTour
import com.shahaabapps.core.ui.tour.TourController
import com.shahaabapps.core.ui.tour.TourExit
import com.shahaabapps.core.ui.tour.TourHost
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.alerts.HistoryKid
import com.shahaabapps.watchdog.feature.character.ChildCharacterViewModel
import com.shahaabapps.watchdog.feature.character.childCharactersOf
import com.shahaabapps.watchdog.feature.character.childColoursOf
import com.shahaabapps.watchdog.feature.childphoto.ChildPhotosViewModel
import com.shahaabapps.watchdog.feature.dashboard.DashboardViewModel
import com.shahaabapps.watchdog.feature.dashboard.LinkState
import com.shahaabapps.watchdog.feature.dashboard.MergeState
import com.shahaabapps.watchdog.feature.geofence.MapDayAsk
import com.shahaabapps.watchdog.feature.geofence.MapPlacesAsk
import com.shahaabapps.watchdog.feature.guide.AppGuidePrefs
import com.shahaabapps.watchdog.feature.guide.FeatureGuides
import com.shahaabapps.watchdog.feature.guide.Walkthrough
import com.shahaabapps.watchdog.feature.installguard.InstallGuide
import com.shahaabapps.watchdog.feature.kids.KidView
import com.shahaabapps.watchdog.feature.kids.LocalDeviceKind
import com.shahaabapps.watchdog.feature.kids.LocalDeviceSwitch
import com.shahaabapps.watchdog.feature.kids.groupKids
import com.shahaabapps.watchdog.feature.kids.kindOf
import com.shahaabapps.watchdog.feature.kids.phoneLabel
import com.shahaabapps.watchdog.feature.overview.PendingAsksViewModel
import com.shahaabapps.watchdog.feature.quicksetup.LocalChildAge
import com.shahaabapps.watchdog.feature.quicksetup.QuickSetupAsk
import com.shahaabapps.watchdog.feature.settings.ReturnToSettings
import com.shahaabapps.watchdog.ui.PawLoading
import com.shahaabapps.watchdog.ui.RequestDeepLink
import com.shahaabapps.watchdog.util.backEnter
import com.shahaabapps.watchdog.util.backExit
import com.shahaabapps.watchdog.util.forwardEnter
import com.shahaabapps.watchdog.util.forwardExit
import com.shahaabapps.watchdog.util.tabBackEnter
import com.shahaabapps.watchdog.util.tabBackExit
import com.shahaabapps.watchdog.util.tabEnter
import com.shahaabapps.watchdog.util.tabExit
import com.shahaabapps.watchdog.widget.WidgetFaces
import com.shahaabapps.watchdog.widget.WidgetRefreshWorker
import kotlinx.coroutines.delay

/** The pages about one child ("<route>/<childId>"), opened over Home. */
internal enum class Tab(val route: String) {
    OVERVIEW("overview"),
    MAP("map"),
    SCREENTIME("screentime"),
}

@Composable
fun ParentShell(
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

    // "… is connected" follows every new child: the first as soon as it links, a later one once
    // "Whose device is this?" has been answered with "A new child".
    var justConnected by rememberSaveable { mutableStateOf(false) }
    var sawEmpty by rememberSaveable { mutableStateOf(false) }
    // "Set the first rules" on the connected screen opens that child's Rules with Quick setup, once the shell is up.
    var pendingRules by rememberSaveable { mutableStateOf<String?>(null) }
    // Only a family really read as empty counts: while it loads the list is empty too,
    // which made every later child look like the first.
    LaunchedEffect(children, loading) { if (!loading && children.isEmpty()) sawEmpty = true }
    // The child just linked, so "… is connected" names them, not the first child.
    var connectedChildId by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(linkState) {
        val state = linkState
        if (state is LinkState.Success) {
            connectedChildId = state.childId
            if (sawEmpty) justConnected = true
        }
    }
    // The device just paired and joined to a child already here: "… has two devices now" once the join is done.
    var joinedPhoneId by rememberSaveable { mutableStateOf<String?>(null) }
    // That join is done. Kept with the page's own state, so "… has two devices now" is still there
    // after the phone is turned, or the app is brought back, when the join's own state is gone.
    var joinDone by rememberSaveable { mutableStateOf(false) }
    // "Open Leo's page" on that screen opens the new device's page, once the shell is up.
    var pendingPage by rememberSaveable { mutableStateOf<String?>(null) }
    val mergeState by viewModel.mergeState.collectAsStateWithLifecycle()
    LaunchedEffect(mergeState, joinedPhoneId) {
        if (joinedPhoneId != null && mergeState is MergeState.Done) joinDone = true
    }

    // Ask for notification permission on first launch (Android 13+).
    val notifContext = LocalContext.current
    RequestNotificationPermission(notifContext)

    // The App guide's "seen" flag (it auto-opens once per phone).
    val guidePrefs = remember { AppGuidePrefs(notifContext) }

    if (loading && children.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            PawLoading(label = str(R.string.p_loading_your_family))
        }
        return
    }

    if (children.isEmpty()) {
        LighthouseType {
            AddChildScreen(linkState = linkState, viewModel = viewModel)
        }
        return
    }

    if (justConnected) {
        // The shell's own colours and characters are set further down: this page is drawn before them.
        val family = remember(children) { groupKids(children) }
        val connectedKey = (family.firstOrNull { connectedChildId in it.phoneIds } ?: family.lastOrNull())?.key
        LighthouseType {
            CompositionLocalProvider(
                LocalChildColors provides childColoursOf(family),
                LocalChildCharacters provides childCharactersOf(family, emptyMap()),
            ) {
                ConnectedChildScreen(
                    childKey = connectedKey,
                    kind = kindOf(children.firstOrNull { it.childId == connectedChildId } ?: children.firstOrNull()),
                    childName = (children.firstOrNull { it.childId == connectedChildId } ?: children.firstOrNull())?.profile?.name,
                    // Like "Later, go home" it declines the tour; Quick setup opens on the child's Rules.
                    onRules = {
                        guidePrefs.markSeen()
                        guidePrefs.markWalkthroughSeen()
                        pendingRules = connectedChildId ?: children.firstOrNull()?.childId
                        justConnected = false; sawEmpty = false
                        viewModel.clearLinkState()
                    },
                    // "Later, go home" declines the tour, so it doesn't auto-start.
                    onContinue = {
                        guidePrefs.markSeen()
                        guidePrefs.markWalkthroughSeen()
                        justConnected = false; sawEmpty = false
                        viewModel.clearLinkState()
                    },
                )
            }
        }
        return
    }

    // Shown once the join is done and the list has it: until then the child still reads as two.
    val joinedKid = joinedPhoneId?.takeIf { joinDone || mergeState is MergeState.Done }
        ?.let { id -> groupKids(children).firstOrNull { it.merged && id in it.phoneIds } }
    if (joinedKid != null) {
        val family = remember(children) { groupKids(children) }
        val leave: (String?) -> Unit = { page ->
            pendingPage = page
            joinedPhoneId = null
            joinDone = false
            viewModel.clearMergeState()
        }
        LighthouseType {
            CompositionLocalProvider(
                LocalChildColors provides childColoursOf(family),
                LocalChildCharacters provides childCharactersOf(family, emptyMap()),
            ) {
                JoinedDeviceScreen(
                    childName = joinedKid.name,
                    childKey = joinedKid.key,
                    devices = joinedKid.phones.map { phoneLabel(it, joinedKid.phones) },
                    onHome = { leave(null) },
                    onOpenPage = { leave(joinedPhoneId) },
                    kinds = joinedKid.phones.map(::kindOf),
                )
            }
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
    // Once Home is there to go back to.
    LaunchedEffect(backEntry != null) {
        if (backEntry != null && ReturnToSettings.take(shellContext)) navController.navigate("settings")
    }
    val route = backEntry?.destination?.route
    val currentTab = route?.substringBefore("/") ?: HOME_ROUTE
    // Routes without a child (guide, settings, …) keep the child last picked on a tab.
    val routeChildId = backEntry?.arguments?.getString("childId")
    var lastChildId by rememberSaveable { mutableStateOf(initialChild) }
    SideEffect { if (routeChildId != null) lastChildId = routeChildId }
    val currentChildId = routeChildId ?: lastChildId
    LaunchedEffect(currentChildId) { LastChild.set(shellContext, currentChildId) }
    // The Menu pill shows on Home, Family and on a child's page, Map, Apps, Rules and Inbox.
    // A full page (Bedtime, School, or one a page draws in its own place and reports with HideMenu) has none.
    val chrome = remember { ShellChrome() }
    val mainPage = route == HOME_ROUTE || route == "manage" || currentTab == INBOX_ROUTE || currentTab == RULES_ROUTE ||
        Tab.entries.any { it.route == currentTab }
    val showChrome = mainPage && !isFocusPageRoute(route) && chrome.fullPages == 0
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(route) { menuOpen = false }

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

    // One consistent way to open a child's page, Map or Apps: see navigateToTab.
    val switchTab: (String) -> Unit = remember(navController) {
        { route -> navigateToTab(navController, route) }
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
            tour.start(Walkthrough.steps, finalLink = str(R.string.p_read_the_full_guide)) { exit ->
                guidePrefs.markWalkthroughSeen()
                // The walk-through shows App installs, so the "new" note isn't needed.
                guidePrefs.markFeatureTourSeen(InstallGuide.ID)
                navController.popBackStack(HOME_ROUTE, inclusive = false)
                if (exit == TourExit.FinalLink) navController.navigate("guide") { launchSingleTop = true }
            }
        }
    }

    // The walk-through starts by itself once per phone, the first time the family
    // dashboard shows (not over a notification deep link), or on "Show me how it works".
    // It waits for the "Two-factor is off" notice, and only starts over Home.
    var tourAutoShown by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(pendingRules) {
        val id = pendingRules?.takeIf { wanted -> children.any { it.childId == wanted } } ?: return@LaunchedEffect
        pendingRules = null
        QuickSetupAsk.childId = id
        switchTab("$RULES_ROUTE/$id")
    }
    LaunchedEffect(pendingPage) {
        val id = pendingPage?.takeIf { wanted -> children.any { it.childId == wanted } } ?: return@LaunchedEffect
        pendingPage = null
        switchTab("${Tab.OVERVIEW.route}/$id")
    }
    LaunchedEffect(showMfaOffNotice) {
        val onHome = navController.currentDestination?.route?.let(::isHomeRoute) ?: true
        val firstTime = !tourAutoShown && !guidePrefs.walkthroughSeen && deepLink == null &&
            !showMfaOffNotice && onHome
        if (firstTime) {
            tourAutoShown = true
            startWalkthrough()
        }
    }
    // What's new, once per phone after the update: points at App installs on Home,
    // and "Show me how" opens it with its live guide. Only for parents who already
    // had the walk-through, over Home, not over a deep link.
    var whatsNewShown by rememberSaveable { mutableStateOf(false) }
    val lastChild = children.firstOrNull { it.childId == lastChildId }
    val lastSaid = lastChild?.device?.permissions != null
    LaunchedEffect(showMfaOffNotice, children.isNotEmpty(), lastSaid) {
        if (!whatsNewCanShow(whatsNewShown, showMfaOffNotice, deepLink != null, children.isNotEmpty())) return@LaunchedEffect
        if (!guidePrefs.walkthroughSeen ||
            guidePrefs.featureTourSeen(InstallGuide.ID)
        ) return@LaunchedEffect
        // A computer has no downloaded files to hold back: the tip waits for a phone that has said what it is.
        if (!lastSaid || kindOf(lastChild) == DeviceKind.COMPUTER) return@LaunchedEffect
        delay(800) // let Home settle
        val onHome = navController.currentDestination?.route?.let(::isHomeRoute) ?: false
        if (!onHome || tour.active) return@LaunchedEffect
        whatsNewShown = true
        tour.start(
            InstallGuide.whatsNew,
            finalLink = str(R.string.p_show_me_how),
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
    // A chapter's "Show me": run that feature's live guide, which opens its screen
    // on top of the chapter, so Back afterwards returns to the chapter.
    val showFeatureGuide: (String) -> Unit = { id ->
        if (id == FeatureGuides.INSTALLS) {
            navController.navigate("installguard/$lastChildId?guide=true") { launchSingleTop = true }
        } else if (!tour.active) {
            tourNavigator.keepStack = true
            tour.start(FeatureGuides.steps(id)) { tourNavigator.keepStack = false }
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

    val childPhotos by hiltViewModel<ChildPhotosViewModel>().byKey.collectAsStateWithLifecycle()
    // Each child's colour: the one stored with the child (their own "My colour"), else by their
    // place in the family, so no two share one until a child chooses.
    val childColors = remember(kids) { childColoursOf(kids) }
    // And a character for a child with no photo: the one stored with the child (chosen here or in
    // Okiddo Kids), else the pick kept on this phone, else by their place in the family.
    val pickedCharacters by hiltViewModel<ChildCharacterViewModel>().picked.collectAsStateWithLifecycle()
    val childCharacters = remember(kids, pickedCharacters) { childCharactersOf(kids, pickedCharacters) }
    // The widgets draw the same faces: tell them when a colour or character changes.
    LaunchedEffect(childColors, childCharacters) {
        if (WidgetFaces.save(shellContext, childColors, childCharacters)) WidgetRefreshWorker.refreshNow(shellContext.applicationContext)
    }
    // Asks waiting across the family, for the dot on the Menu pill.
    val asksVm: PendingAsksViewModel = hiltViewModel()
    val askPhones = remember(kids) { kids.map { it.phoneIds.first() } }
    val waitingByPhone by remember(askPhones) { asksVm.counts(askPhones) }.collectAsStateWithLifecycle(emptyMap())
    // Shared by the pill and the open menu: press the pill, slide onto an entry, let go.
    val menuSlide = remember { MenuSlide() }
    val menu = ShellMenu(
        open = menuOpen,
        slide = menuSlide,
        waiting = waitingByPhone,
        toggle = { menuOpen = !menuOpen },
        find = { navController.navigate(FIND_ROUTE) { launchSingleTop = true } },
        entries = { kid ->
            val phone = phoneToOpen(kid)
            menuEntries(
                route = route,
                // Every child's waiting asks, as the dot on the Menu pill counts them.
                waiting = waitingByPhone.values.sum(),
                goHome = { navController.popBackStack(HOME_ROUTE, inclusive = false) },
                openTab = { tab ->
                    // The Menu's Map tile is "History", where they went: the Map opens on the day, ready to replay.
                    if (tab == Tab.MAP) MapDayAsk.ask(phone)
                    switchTab("${tab.route}/$phone")
                },
                openScreen = { screen -> navController.navigate(screen) { launchSingleTop = true } },
                inbox = "alerts/$phone",
                rules = "$RULES_ROUTE/$phone",
            )
        },
    )
    val shellNav = ShellNav(
        openBedtime = { navController.navigate(focusPageRoute(currentChildId, BEDTIME_PAGE)) { launchSingleTop = true } },
        openSchool = { navController.navigate(focusPageRoute(currentChildId, SCHOOL_PAGE)) { launchSingleTop = true } },
        // The Map, on its list of saved places.
        openPlaces = {
            MapPlacesAsk.ask(currentChildId)
            switchTab("${Tab.MAP.route}/$currentChildId")
        },
        openApps = { switchTab("${Tab.SCREENTIME.route}/$currentChildId") },
        openGuide = { navController.navigate("guide") { launchSingleTop = true } },
        startTour = startWalkthrough,
        openSettings = { navController.navigate("settings") { launchSingleTop = true } },
        openFamily = { navController.navigate("manage") { launchSingleTop = true } },
    )
    CompositionLocalProvider(
        LocalShellChrome provides chrome,
        LocalShellNav provides shellNav,
        LocalCurrentKidKey provides selectedKid.key,
        LocalDeviceSwitch provides deviceSwitchOf(selectedKid, currentChildId, currentTab, switchTab),
        LocalDeviceKind provides kindOf(selectedKid.phones.firstOrNull { it.childId == currentChildId }),
        LocalChildAge provides ageInYears(
            selectedKid.phones.firstNotNullOfOrNull { it.profile.dateOfBirthMillis },
            System.currentTimeMillis(),
        ),
        LocalTour provides tour,
        LocalChildPhotos provides childPhotos,
        LocalChildColors provides childColors,
        LocalChildCharacters provides childCharacters,
    ) {
        Box(Modifier.fillMaxSize()) {
            Scaffold(
                containerColor = AppTheme.colors.groupedBackground,
                // No top bar: each screen owns its top (status-bar) inset. Zeroing the
                // content insets keeps the Map full-bleed behind the status bar and
                // avoids double-padding the screens that add their own header insets.
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    // Home, a child's page and the Map end in a white sheet; the other pages in the page's own grey.
                    val white = route == HOME_ROUTE || currentTab == Tab.OVERVIEW.route || currentTab == Tab.MAP.route
                    if (showChrome) ShellBottomBar(menu, if (white) AppTheme.colors.card else AppTheme.colors.groupedBackground)
                },
            ) { padding ->
                // The tab bar floats: screens run on behind it (no band of background
                // above the pill cutting the list off) and pad their own lists by its height.
                val bar = padding.calculateBottomPadding()
                CompositionLocalProvider(LocalBottomBarInset provides if (bar > 0.dp) bar + MENU_CLEAR else bar) {
                    Box(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
                        val mirrored = LocalLayoutDirection.current == LayoutDirection.Rtl
                        NavHost(
                            navController = navController,
                            startDestination = HOME_ROUTE,
                            // Black under the pages, seen only through one that dims as another covers it.
                            modifier = Modifier.fillMaxSize().background(Color.Black),
                            // Main pages fade from one to the next; a screen opened from one slides in, and back out.
                            enterTransition = { if (sideways(initialState, targetState)) tabEnter() else forwardEnter(mirrored) },
                            exitTransition = { if (sideways(initialState, targetState)) tabExit() else forwardExit(mirrored) },
                            popEnterTransition = { if (sideways(targetState, initialState)) tabBackEnter() else backEnter(mirrored) },
                            popExitTransition = { if (sideways(targetState, initialState)) tabBackExit() else backExit(mirrored) },
                        ) {
                            parentNavGraph(
                                navController = navController,
                                viewModel = viewModel,
                                children = { children },
                                linkState = { linkState },
                                selection = KidSelection(kids, selectedKid, currentChildId) { phoneToOpen(it) },
                                switchTab = switchTab,
                                guide = GuideActions(startWalkthrough, exitGuide, showFeatureGuide),
                            )
                        }
                        ShellOverlays(
                            viewModel = viewModel,
                            linkState = linkState,
                            children = children,
                            kids = kids,
                            selectedKid = selectedKid,
                            pairing = PairingEnds(
                                onNewChild = { justConnected = true },
                                onJoined = {
                                    joinDone = false
                                    joinedPhoneId = it
                                },
                                // A join that failed is over: the device stays a child of its own.
                                onJoinOver = {
                                    joinedPhoneId = null
                                    joinDone = false
                                },
                                joining = joinedPhoneId != null,
                            ),
                            over = when {
                                currentTab == Tab.MAP.route -> NoteOver.MAP
                                route == HOME_ROUTE -> NoteOver.HOME
                                else -> NoteOver.PAGE
                            },
                        )
                        if (showChrome) ShellMenuCard(menu, selectedKid)
                        // An ask, a message, a place or a notice that comes in while the app is open, over whatever page that is.
                        ArrivalBannerHost(
                            family = remember(kids) { kids.map { HistoryKid(it.key, it.name, it.phoneIds) } },
                            // What each device reports about its protection, as Home reads it for its warning card.
                            guards = remember(children, kids, currentChildId) {
                                homeKids(children, KidSelection(kids, selectedKid, currentChildId) { phoneToOpen(it) })
                            },
                            place = ArrivalPlace(
                                onInbox = currentTab == INBOX_ROUTE,
                                askOnScreen = backEntry?.arguments?.getString("requestId")?.takeIf { currentTab == ASK_ROUTE },
                                childPage = routeChildId?.takeIf { currentTab == Tab.OVERVIEW.route },
                                mapOf = routeChildId?.takeIf { currentTab == Tab.MAP.route },
                                quiet = tour.active,
                                open = { arrival -> openArrival(arrival, navController, switchTab) },
                            ),
                        )
                    }
                }
            }
            // Over everything, bottom bar included.
            TourHost(tour, tourNavigator)
        }
    }
}

/** The Inbox's route, before its child ("alerts/<childId>"). */
internal const val INBOX_ROUTE = "alerts"

/** Whether [opened] sits beside [under] rather than over it ([besideNotOver]). */
private fun sideways(under: NavBackStackEntry, opened: NavBackStackEntry): Boolean =
    besideNotOver(under.destination.route, opened.destination.route, oneApp = !opened.arguments?.getString("app").isNullOrEmpty())
