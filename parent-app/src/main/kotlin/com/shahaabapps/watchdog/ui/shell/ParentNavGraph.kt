package com.shahaabapps.watchdog.ui.shell

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.shahaabapps.core.model.ChildAccount
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.LighthouseType
import com.shahaabapps.watchdog.BuildConfig
import com.shahaabapps.watchdog.billing.Subscription
import com.shahaabapps.watchdog.feature.alerts.AlertsScreen
import com.shahaabapps.watchdog.feature.alerts.AskAnswerScreen
import com.shahaabapps.watchdog.feature.alerts.HistoryKid
import com.shahaabapps.watchdog.feature.alerts.InboxActions
import com.shahaabapps.watchdog.feature.alerts.InboxAsk
import com.shahaabapps.watchdog.feature.alerts.InboxNotice
import com.shahaabapps.watchdog.feature.childlocks.ChildLocksScreen
import com.shahaabapps.watchdog.feature.dashboard.DashboardViewModel
import com.shahaabapps.watchdog.feature.dashboard.LinkState
import com.shahaabapps.watchdog.feature.deskshots.DeskShotsGalleryScreen
import com.shahaabapps.watchdog.feature.deskshots.DeskShotsScreen
import com.shahaabapps.watchdog.feature.diagnostics.DiagnosticsScreen
import com.shahaabapps.watchdog.feature.find.FindAction
import com.shahaabapps.watchdog.feature.find.FindScreen
import com.shahaabapps.watchdog.feature.find.FindTarget
import com.shahaabapps.watchdog.feature.focus.FocusKind
import com.shahaabapps.watchdog.feature.focus.FocusViewModel
import com.shahaabapps.watchdog.feature.focus.FocusWindowPage
import com.shahaabapps.watchdog.feature.geofence.GeofenceScreen
import com.shahaabapps.watchdog.feature.geofence.MapDayAsk
import com.shahaabapps.watchdog.feature.guide.AppGuideChapterScreen
import com.shahaabapps.watchdog.feature.guide.AppGuideIndexScreen
import com.shahaabapps.watchdog.feature.home.HomeActionSheet
import com.shahaabapps.watchdog.feature.home.HomeActions
import com.shahaabapps.watchdog.feature.home.HomeKid
import com.shahaabapps.watchdog.feature.home.HomeKidIds
import com.shahaabapps.watchdog.feature.home.HomePhone
import com.shahaabapps.watchdog.feature.home.HomeScreen
import com.shahaabapps.watchdog.feature.home.HomeSheet
import com.shahaabapps.watchdog.feature.home.HomeViewModel
import com.shahaabapps.watchdog.feature.home.SeeScreenAsk
import com.shahaabapps.watchdog.feature.home.closedDevice
import com.shahaabapps.watchdog.feature.home.gapTitle
import com.shahaabapps.watchdog.feature.home.gapWhose
import com.shahaabapps.watchdog.feature.home.gapsOf
import com.shahaabapps.watchdog.feature.home.waitingAsks
import com.shahaabapps.watchdog.feature.installguard.InstallGuardScreen
import com.shahaabapps.watchdog.feature.kids.ChildChoice
import com.shahaabapps.watchdog.feature.kids.KidView
import com.shahaabapps.watchdog.feature.kids.deviceChoices
import com.shahaabapps.watchdog.feature.overview.OverviewScreen
import com.shahaabapps.watchdog.feature.overview.PhoneScreen
import com.shahaabapps.watchdog.feature.overview.ProtectionGap
import com.shahaabapps.watchdog.feature.overview.RulesPageAsk
import com.shahaabapps.watchdog.feature.overview.RulesScreen
import com.shahaabapps.watchdog.feature.profile.ProfileSetupScreen
import com.shahaabapps.watchdog.feature.quicksetup.QuickSetupPage
import com.shahaabapps.watchdog.feature.security.ChangePasswordScreen
import com.shahaabapps.watchdog.feature.security.DeleteAccountScreen
import com.shahaabapps.watchdog.feature.security.MfaScreen
import com.shahaabapps.watchdog.feature.settings.SettingsScreen
import com.shahaabapps.watchdog.feature.usage.UsageScreen
import com.shahaabapps.watchdog.feature.watch.WatchShotsScreen
import com.shahaabapps.watchdog.feature.websites.WebsitesScreen
import com.shahaabapps.watchdog.util.Presence
import androidx.navigation.compose.composable as plainComposable

/** The children as the shell shows them: every kid, the one picked, and the phone on screen. */
internal class KidSelection(
    val kids: List<KidView>,
    val selectedKid: KidView,
    val currentChildId: String,
    /** The phone to open for a kid in the switcher. */
    val phoneToOpen: (KidView) -> String,
) {
    /** The family as a page's "which child" row wants it: the child shown keeps the phone that is open. */
    fun choices(): List<ChildChoice> = kids.map { kid ->
        ChildChoice(id = if (kid == selectedKid) currentChildId else phoneToOpen(kid), key = kid.key, name = kid.name)
    }
}

/** What the App guide can start or leave. */
internal class GuideActions(
    val startWalkthrough: () -> Unit,
    val exitGuide: () -> Unit,
    val showFeatureGuide: (String) -> Unit,
)

private val childArg = listOf(navArgument("childId") { type = NavType.StringType })

/**
 * A destination laid on the app's own ground. A page slides in over the one before it, the
 * whole width, so each has to hide what is under it, also where it paints no ground itself.
 */
private fun NavGraphBuilder.composable(
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    content: @Composable AnimatedContentScope.(NavBackStackEntry) -> Unit,
) {
    plainComposable(route, arguments) { entry ->
        Box(Modifier.fillMaxSize().background(AppTheme.colors.groupedBackground)) { content(entry) }
    }
}

/**
 * The shell's destinations: Home, each child's pages ("<tab>/<childId>") and the
 * screens opened over them. [children] and [linkState] are read when a screen shows.
 */
internal fun NavGraphBuilder.parentNavGraph(
    navController: NavHostController,
    viewModel: DashboardViewModel,
    children: () -> List<ChildAccount>,
    linkState: () -> LinkState,
    selection: KidSelection,
    switchTab: (String) -> Unit,
    guide: GuideActions,
) {
    homeRoute(navController, children, selection, switchTab, guide.startWalkthrough)
    overviewRoute(navController, children, selection, switchTab)
    childRoutes(navController, viewModel, selection, switchTab)
    inboxRoute(navController, children, selection, switchTab)
    askRoute(navController)
    guideRoutes(navController, selection.selectedKid.name, guide)
    findRoute(navController, children, selection, switchTab, guide.startWalkthrough)
    quickSetupRoute(navController, selection)
    accountRoutes(navController, viewModel, children, linkState, guide.startWalkthrough)
}

/** The family as Home and its sheets know it: each child with the device opened for them and every device they have. */
internal fun homeKids(children: List<ChildAccount>, selection: KidSelection): List<HomeKid> {
    val phones = children.associateBy { it.childId }
    return selection.kids.map { kid ->
        val shown = phones[selection.phoneToOpen(kid)] ?: kid.phones.first()
        // "Phone" and "Tablet" for a child with one of each, as on the switch at the top of their page.
        val devices = deviceChoices(kid.phones, emptyMap())
        HomeKid(
            key = kid.key,
            name = kid.name,
            phoneId = shown.childId,
            phones = devices.map { HomePhone(it.id, it.label, it.kind) },
            permissions = kid.phones.mapNotNull { p -> p.device.permissions?.let { p.childId to it } }.toMap(),
            presence = Presence.of(kid.phones.mapNotNull { p -> Presence.of(p.device.lastSeenMillis, p.device.permissions) }),
        )
    }
}

/**
 * "Find anything", from the Menu: a found thing opens for the child picked on the page, which starts
 * on the child the Menu was on. What is done at once (give time, close apps, ring, see the screen)
 * opens Home's own sheet over the search page, through Home's view model, so closing it is back on Find.
 */
private fun NavGraphBuilder.findRoute(
    navController: NavHostController,
    children: () -> List<ChildAccount>,
    selection: KidSelection,
    switchTab: (String) -> Unit,
    startTour: () -> Unit,
) {
    composable(FIND_ROUTE) { entry ->
        // Home is under every page, so its view model is the one already holding the family's live state.
        val owner = remember(entry) { runCatching { navController.getBackStackEntry(HOME_ROUTE) }.getOrNull() ?: entry }
        val home: HomeViewModel = hiltViewModel(owner)
        val kids = homeKids(children(), selection)
        val ids = remember(kids) { kids.map { HomeKidIds(it.key, it.name, it.phoneId, it.phones) } }
        LaunchedEffect(ids) { home.show(ids) }
        val live by home.live.collectAsStateWithLifecycle()
        var sheet by rememberSaveable { mutableStateOf(HomeSheet.NONE) }
        var sheetFor by rememberSaveable { mutableStateOf("") }
        val see = remember { SeeScreenAsk() }
        FindScreen(
            children = selection.choices(),
            selectedChildId = selection.currentChildId,
            onBack = { navController.popBackStack() },
            appsClosed = { key -> closedDevice(live[key]) != null },
            kindOf = { key -> kids.firstOrNull { it.key == key }?.phones?.singleOrNull()?.kind },
            onOpen = { target, picked ->
                val child = picked.id
                // The search page stays on the stack: Back from the found page returns to what was found.
                when (target) {
                    is FindTarget.ChildTab -> switchTab("${target.tab}/$child")
                    is FindTarget.ChildPage -> navController.navigate("${target.page}/$child") { launchSingleTop = true }
                    is FindTarget.RulesPage -> {
                        RulesPageAsk.ask(child, target.page)
                        navController.navigate("$RULES_ROUTE/$child") { launchSingleTop = true }
                    }
                    is FindTarget.Page -> navController.navigate(target.route) { launchSingleTop = true }
                    FindTarget.Tour -> {
                        navController.popBackStack()
                        startTour()
                    }
                    is FindTarget.Do -> {
                        sheetFor = picked.key
                        sheet = homeSheetOf(target.action)
                    }
                    FindTarget.Replay -> {
                        MapDayAsk.ask(child)
                        switchTab("${Tab.MAP.route}/$child")
                    }
                    FindTarget.QuickSetup -> navController.navigate("$QUICK_SETUP_ROUTE/$child") { launchSingleTop = true }
                }
            },
        )
        HomeActionSheet(
            sheet = sheet,
            // The child is already picked on the page: the sheet is theirs alone, with no one to choose.
            kids = kids.filter { it.key == sheetFor }.ifEmpty { kids },
            live = live,
            viewModel = home,
            onDismiss = { sheet = HomeSheet.NONE },
            openApps = { phone -> switchTab("${Tab.SCREENTIME.route}/$phone") },
            see = see,
            first = sheetFor,
        )
    }
}

/** Quick setup as a page of its own ("quicksetup/<childId>"), for the child picked on "Find anything". */
private const val QUICK_SETUP_ROUTE = "quicksetup"

/** Quick setup, opened by itself: the child of the route, and the other children whose rules can be copied. */
private fun NavGraphBuilder.quickSetupRoute(navController: NavHostController, selection: KidSelection) {
    composable("$QUICK_SETUP_ROUTE/{childId}", childArg) { entry ->
        val childId = entry.arguments?.getString("childId").orEmpty()
        val choices = selection.choices()
        val kid = selection.kids.firstOrNull { k -> k.phoneIds.contains(childId) } ?: selection.selectedKid
        QuickSetupPage(
            childId = childId,
            childName = kid.name,
            siblings = choices.filter { it.key != kid.key },
            onDone = { navController.popBackStack() },
        )
    }
}

/** Home's sheet for something "Find anything" does at once. */
private fun homeSheetOf(action: FindAction): HomeSheet = when (action) {
    FindAction.GIVE -> HomeSheet.GIVE
    FindAction.CLOSE -> HomeSheet.CLOSE
    FindAction.RING -> HomeSheet.RING
    FindAction.SCREEN -> HomeSheet.SCREEN
}

/** Home: every child at once. */
private fun NavGraphBuilder.homeRoute(
    navController: NavHostController,
    children: () -> List<ChildAccount>,
    selection: KidSelection,
    switchTab: (String) -> Unit,
    startTour: () -> Unit,
) {
    composable(HOME_ROUTE) {
        val kids = homeKids(children(), selection)
        HomeScreen(
            kids = kids,
            actions = HomeActions(
                openChild = { phone -> switchTab("${Tab.OVERVIEW.route}/$phone") },
                openApps = { phone -> switchTab("${Tab.SCREENTIME.route}/$phone") },
                openMap = { switchTab("${Tab.MAP.route}/${selection.currentChildId}") },
                // The ask's own page, over Home: Back from it is Home again.
                openAsk = { phone, requestId -> navController.openAsk(phone, requestId) },
                // That app's rule page in the child's Apps, as a closed-app alert opens it.
                openApp = { phone, pkg -> switchTab("${Tab.SCREENTIME.route}/$phone?app=${Uri.encode(pkg)}") },
                openInbox = { phone -> navController.navigate("alerts/$phone") { launchSingleTop = true } },
                // A place line of Today: the Map on that day's replay, standing at that minute.
                openPlace = { phone, at ->
                    MapDayAsk.ask(phone, at)
                    switchTab("${Tab.MAP.route}/$phone")
                },
                openSettings = { navController.navigate("settings") },
                openGuide = { navController.navigate("guide") { launchSingleTop = true } },
                startTour = startTour,
            ),
        )
    }
}

private fun NavGraphBuilder.overviewRoute(
    navController: NavHostController,
    children: () -> List<ChildAccount>,
    selection: KidSelection,
    switchTab: (String) -> Unit,
) {
    val currentChildId = selection.currentChildId
    composable("overview/{childId}", childArg) {
        OverviewScreen(
            onOpenMap = { switchTab("${Tab.MAP.route}/$currentChildId") },
            onOpenAlerts = { navController.navigate("alerts/$currentChildId") { launchSingleTop = true } },
            // One ask on its own page, with its answers.
            onOpenAsk = { phone, requestId -> navController.openAsk(phone, requestId) },
            childNames = selection.kids.map {
                (if (it == selection.selectedKid) currentChildId else selection.phoneToOpen(it)) to it.name
            },
            selectedId = currentChildId,
            onSelectChild = { id ->
                switchTab("${Tab.OVERVIEW.route}/$id")
            },
            onAddChild = { navController.navigate("add") },
            onManage = { navController.navigate("manage") },
            // Their face and "Name and picture": their page in Family.
            onOpenFamilyPage = {
                FamilyPageAsk.ask(currentChildId)
                navController.navigate("manage")
            },
            // A readable guide (the walk-through, many steps long, is offered from it).
            onOpenGuide = { navController.navigate("guide") { launchSingleTop = true } },
            onSettings = { navController.navigate("settings") },
            onVerifyConnection = { navController.navigate("verify/$currentChildId") },
            onOpenPhone = { navController.navigate("phone/$currentChildId") { launchSingleTop = true } },
            onBack = { navController.popBackStack(HOME_ROUTE, inclusive = false) },
            onReplayDay = {
                MapDayAsk.ask(currentChildId)
                switchTab("${Tab.MAP.route}/$currentChildId")
            },
            onOpenChildLocks = { navController.navigate("childlocks/$currentChildId") },
            onOpenWebsites = { navController.navigate("websites/$currentChildId") { launchSingleTop = true } },
            onOpenShots = { navController.navigate("watched/$currentChildId") { launchSingleTop = true } },
            onOpenApp = { pkg ->
                switchTab("${Tab.SCREENTIME.route}/$currentChildId" + if (pkg.isBlank()) "" else "?app=${Uri.encode(pkg)}")
            },
            kidKeyOf = { id -> children().firstOrNull { it.childId == id }?.kidKey ?: id },
            phonesOf = { id ->
                val key = children().firstOrNull { it.childId == id }?.kidKey
                children().filter { key != null && it.kidKey == key }.map { it.childId }.ifEmpty { listOf(id) }
            },
        )
    }
}

/** Screens about one child's phone (the Map and Apps tabs among them). */
private fun NavGraphBuilder.childRoutes(
    navController: NavHostController,
    viewModel: DashboardViewModel,
    selection: KidSelection,
    switchTab: (String) -> Unit,
) {
    val currentChildId = selection.currentChildId
    composable("childlocks/{childId}", childArg) {
        ChildLocksScreen(onBack = { navController.popBackStack() }, childName = selection.selectedKid.name)
    }
    composable("websites/{childId}", childArg) {
        WebsitesScreen(onBack = { navController.popBackStack() }, childName = selection.selectedKid.name)
    }
    composable(
        "installguard/{childId}?guide={guide}",
        childArg + navArgument("guide") { type = NavType.BoolType; defaultValue = false },
    ) { entry ->
        InstallGuardScreen(
            onBack = { navController.popBackStack() },
            startGuide = entry.arguments?.getBoolean("guide") == true,
        )
    }
    composable("verify/{childId}", childArg) { entry ->
        LighthouseType {
            VerifyConnectionScreen(
                childId = entry.arguments?.getString("childId").orEmpty(),
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
            )
        }
    }
    composable("map/{childId}", childArg) {
        GeofenceScreen(
            onBack = { },
            showBack = false,
            children = selection.choices(),
            selectedChildId = currentChildId,
            onSelectChild = { id -> switchTab("${Tab.MAP.route}/$id") },
        )
    }
    composable("phone/{childId}", childArg) {
        PhoneScreen(onBack = { navController.popBackStack() })
    }
    appsRoute(navController, selection, switchTab)
    rulesRoute(navController, selection, switchTab)
    composable(
        "watched/{childId}?app={app}",
        childArg + navArgument("app") { type = NavType.StringType; nullable = true; defaultValue = null },
    ) {
        WatchShotsScreen(onBack = { navController.popBackStack() }, childName = selection.selectedKid.name)
    }
}

/**
 * The Inbox: every child's waiting asks and what needs a look on the family's devices now, then
 * the family's history in one list. The asks and notices are the ones Home shows (an ask, a
 * protection that is off, USB debugging on), read from Home's own view model, and "How to fix"
 * leads where Home's does: that device's page.
 */
private fun NavGraphBuilder.inboxRoute(
    navController: NavHostController,
    children: () -> List<ChildAccount>,
    selection: KidSelection,
    switchTab: (String) -> Unit,
) {
    composable(
        "alerts/{childId}?requestId={requestId}&action={action}",
        listOf(
            navArgument("childId") { type = NavType.StringType },
            navArgument("requestId") { type = NavType.StringType; defaultValue = "" },
            navArgument("action") { type = NavType.StringType; defaultValue = "VIEW" },
        ),
    ) { entry ->
        // Home is under every page, so its view model is the one already holding the family's live state.
        val owner = remember(entry) { runCatching { navController.getBackStackEntry(HOME_ROUTE) }.getOrNull() ?: entry }
        val home: HomeViewModel = hiltViewModel(owner)
        val kids = homeKids(children(), selection)
        val ids = remember(kids) { kids.map { HomeKidIds(it.key, it.name, it.phoneId, it.phones) } }
        LaunchedEffect(ids) { home.show(ids) }
        val live by home.live.collectAsStateWithLifecycle()
        val asks = waitingAsks(kids, live).map { (kid, ask) ->
            // An ask from one of several devices says which: "3 min ago, on Tablet".
            val device = kid.phones.firstOrNull { it.id == ask.childId }?.label.orEmpty()
            InboxAsk(ask.copy(childId = ask.childId.ifBlank { kid.phoneId }, phone = if (kid.merged) device else ""), kid.name, kid.key)
        }
        val notices = kids.flatMap { gapsOf(it, live[it.key]) }.map { gap ->
            InboxNotice(
                icon = if (gap.gap == ProtectionGap.USB_DEBUGGING) OkIcons.Usb else OkIcons.Alert,
                title = gapTitle(gap.gap),
                whose = gapWhose(gap),
                onFix = { switchTab("${Tab.OVERVIEW.route}/${gap.phoneId}") },
            )
        }
        // "Earlier" is the whole family's too: every child, on every device of theirs.
        val family = remember(selection.kids) { selection.kids.map { HistoryKid(it.key, it.name, it.phoneIds) } }
        AlertsScreen(
            family = family,
            asks = asks,
            notices = notices,
            actions = InboxActions(
                openAsk = { phone, requestId -> navController.openAsk(phone, requestId) },
                // That app's rule page in the child's Apps, as a closed-app alert opens it.
                openApp = { phone, pkg -> switchTab("${Tab.SCREENTIME.route}/$phone?app=${Uri.encode(pkg)}") },
                // An arrival or a leaving: the Map on that day's replay, standing at that minute.
                openPlace = { phone, at ->
                    MapDayAsk.ask(phone, at)
                    switchTab("${Tab.MAP.route}/$phone")
                },
            ),
        )
    }
}

/** One ask on a page of its own ("ask/<phone>/<requestId>"), opened from Home, the Inbox or a child's page. */
internal const val ASK_ROUTE = "ask"

internal fun NavHostController.openAsk(phoneId: String, requestId: String) {
    navigate("$ASK_ROUTE/$phoneId/${Uri.encode(requestId)}") { launchSingleTop = true }
}

/** The page that answers one ask: a length of time, or the other ways to say yes. It closes itself once answered. */
private fun NavGraphBuilder.askRoute(navController: NavHostController) {
    composable(
        "$ASK_ROUTE/{childId}/{requestId}",
        childArg + navArgument("requestId") { type = NavType.StringType },
    ) {
        AskAnswerScreen(onBack = { navController.popBackStack() })
    }
}

/**
 * App guide: the index (with the navy cover first when ?tour=true), then one
 * chapter pager per "guide/<chapterId>". No bottom bar on either.
 */
private fun NavGraphBuilder.guideRoutes(navController: NavHostController, childName: String, guide: GuideActions) {
    composable(
        "guide?tour={tour}",
        listOf(navArgument("tour") { type = NavType.BoolType; defaultValue = false }),
    ) { entry ->
        AppGuideIndexScreen(
            showCover = entry.arguments?.getBoolean("tour") == true,
            onOpenChapter = { id -> navController.navigate("guide/$id") },
            onBack = { navController.popBackStack() },
            onStartWalkthrough = guide.startWalkthrough,
        )
    }
    composable(
        "guide/{chapterId}",
        listOf(navArgument("chapterId") { type = NavType.StringType }),
    ) { entry ->
        AppGuideChapterScreen(
            startChapterId = entry.arguments?.getString("chapterId").orEmpty(),
            childName = childName,
            onBack = { navController.popBackStack() },
            onExit = guide.exitGuide,
            onShowMe = guide.showFeatureGuide,
        )
    }
    composable("settings") {
        // The Google Play version only: the plan is managed on Google Play's own page, as the subscribe screen does.
        val context = LocalContext.current
        val manage: (() -> Unit)? = if (BuildConfig.SUBSCRIPTION_REQUIRED) {
            { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Subscription.MANAGE_URL))) } }
        } else {
            null
        }
        SettingsScreen(
            onBack = { navController.popBackStack() },
            onOpenSecurity = { navController.navigate("security") },
            onOpenChangePassword = { navController.navigate("password") },
            onOpenDeleteAccount = { navController.navigate("deleteAccount") },
            onOpenDiagnostics = { navController.navigate("diagnostics") },
            onOpenGuide = guide.startWalkthrough,
            onReadGuide = { navController.navigate("guide") { launchSingleTop = true } },
            onOpenSubscription = manage,
        )
    }
}

/** Settings' sub-screens, and managing or adding children. */
private fun NavGraphBuilder.accountRoutes(
    navController: NavHostController,
    viewModel: DashboardViewModel,
    children: () -> List<ChildAccount>,
    linkState: () -> LinkState,
    startTour: () -> Unit,
) {
    composable("security") {
        MfaScreen(onBack = { navController.popBackStack() })
    }
    composable("password") {
        ChangePasswordScreen(onBack = { navController.popBackStack() })
    }
    composable("deleteAccount") {
        DeleteAccountScreen(onBack = { navController.popBackStack() })
    }
    composable("diagnostics") {
        DiagnosticsScreen(onBack = { navController.popBackStack() })
    }
    composable("manage") {
        ManageChildrenScreen(
            children = children(),
            viewModel = viewModel,
            onRemove = { viewModel.removeChild(it) },
            onAdd = { navController.navigate("add") },
            onVerify = { navController.navigate("verify/$it") },
            onTour = startTour,
            onSettings = { navController.navigate("settings") { launchSingleTop = true } },
            onPhone = { phone -> navController.navigate("phone/$phone") { launchSingleTop = true } },
            onDeskShots = { device -> navController.navigate("deskshots/$device") { launchSingleTop = true } },
            onProfile = { navController.navigate("profile") { launchSingleTop = true } },
            onBackToChild = { navController.popBackStack() },
        )
    }
    composable("deskshots/{childId}", childArg) { entry ->
        val childId = entry.arguments?.getString("childId").orEmpty()
        DeskShotsGalleryScreen(
            onBack = { navController.popBackStack() },
            onSettings = { navController.navigate("deskshotsSettings/$childId") { launchSingleTop = true } },
        )
    }
    composable("deskshotsSettings/{childId}", childArg) {
        DeskShotsScreen(onBack = { navController.popBackStack() })
    }
    composable("profile") {
        ProfileSetupScreen(
            onSaved = { navController.popBackStack() },
            onBack = { navController.popBackStack() },
        )
    }
    composable("add") {
        LighthouseType {
            AddChildScreen(linkState = linkState(), viewModel = viewModel, onBack = { navController.popBackStack() })
        }
    }
}

/** The Apps tab: the child's apps, and (tap one) that app's rule page. */
private fun NavGraphBuilder.appsRoute(navController: NavHostController, selection: KidSelection, switchTab: (String) -> Unit) {
    val currentChildId = selection.currentChildId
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
                val app = pkg?.let { "?app=${Uri.encode(it)}" }.orEmpty()
                navController.navigate("watched/$currentChildId$app") { launchSingleTop = true }
            },
            children = selection.choices(),
            selectedChildId = currentChildId,
            onSelectChild = { id -> switchTab("${Tab.SCREENTIME.route}/$id") },
        )
    }
}

/** A child's rules: bedtime, school and protection. */
private fun NavGraphBuilder.rulesRoute(navController: NavHostController, selection: KidSelection, switchTab: (String) -> Unit) {
    val currentChildId = selection.currentChildId
    composable("$RULES_ROUTE/{childId}", childArg) {
        RulesScreen(
            children = selection.choices(),
            selectedChildId = currentChildId,
            onSelectChild = { id -> switchTab("$RULES_ROUTE/$id") },
            onOpenInstallGuard = { navController.navigate("installguard/$currentChildId") },
            onOpenChildLocks = { navController.navigate("childlocks/$currentChildId") },
        )
    }
    // Bedtime and School as pages of their own (LocalShellNav opens them): the same editor, with no Menu button.
    listOf(BEDTIME_PAGE to FocusKind.Bedtime, SCHOOL_PAGE to FocusKind.School).forEach { (page, kind) ->
        composable("$RULES_ROUTE/{childId}/$page", childArg) {
            val focusVm: FocusViewModel = hiltViewModel()
            val focus by focusVm.settings.collectAsStateWithLifecycle()
            FocusWindowPage(kind, focusVm, focus, selection.selectedKid.name, onDismiss = { navController.popBackStack() })
        }
    }
}
