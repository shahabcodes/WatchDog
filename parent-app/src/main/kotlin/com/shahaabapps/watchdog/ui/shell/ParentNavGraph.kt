package com.shahaabapps.watchdog.ui.shell

import android.net.Uri
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.shahaabapps.core.model.ChildAccount
import com.shahaabapps.core.model.UserProfile
import com.shahaabapps.core.ui.theme.LighthouseType
import com.shahaabapps.watchdog.feature.alerts.AlertsScreen
import com.shahaabapps.watchdog.feature.childlocks.ChildLocksScreen
import com.shahaabapps.watchdog.feature.dashboard.DashboardViewModel
import com.shahaabapps.watchdog.feature.dashboard.LinkState
import com.shahaabapps.watchdog.feature.diagnostics.DiagnosticsScreen
import com.shahaabapps.watchdog.feature.geofence.GeofenceScreen
import com.shahaabapps.watchdog.feature.guide.AppGuideChapterScreen
import com.shahaabapps.watchdog.feature.guide.AppGuideIndexScreen
import com.shahaabapps.watchdog.feature.installguard.InstallGuardScreen
import com.shahaabapps.watchdog.feature.kids.KidView
import com.shahaabapps.watchdog.feature.overview.OverviewScreen
import com.shahaabapps.watchdog.feature.overview.PhoneScreen
import com.shahaabapps.watchdog.feature.security.ChangePasswordScreen
import com.shahaabapps.watchdog.feature.security.MfaScreen
import com.shahaabapps.watchdog.feature.settings.SettingsScreen
import com.shahaabapps.watchdog.feature.usage.UsageScreen
import com.shahaabapps.watchdog.feature.watch.WatchShotsScreen

/**
 * The shell's destinations: the three tabs ("<tab>/<childId>") and the screens
 * opened over them. [children] and [linkState] are read when a screen shows.
 */
internal fun NavGraphBuilder.parentNavGraph(
    navController: NavHostController,
    profile: UserProfile,
    viewModel: DashboardViewModel,
    children: () -> List<ChildAccount>,
    linkState: () -> LinkState,
    kids: List<KidView>,
    selectedKid: KidView,
    currentChildId: String,
    phoneToOpen: (KidView) -> String,
    switchTab: (String) -> Unit,
    startWalkthrough: () -> Unit,
    exitGuide: () -> Unit,
    showFeatureGuide: (String) -> Unit,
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
            kidKeyOf = { id -> children().firstOrNull { it.childId == id }?.kidKey ?: id },
        )
    }
    composable("childlocks/{childId}", childArg) {
        ChildLocksScreen(onBack = { navController.popBackStack() })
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
    composable("map/{childId}", childArg) { GeofenceScreen(onBack = { }, showBack = false) }
    composable("phone/{childId}", childArg) {
        PhoneScreen(onBack = { navController.popBackStack() })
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
                val app = pkg?.let { "?app=${Uri.encode(it)}" }.orEmpty()
                navController.navigate("watched/$currentChildId$app") { launchSingleTop = true }
            },
        )
    }
    composable(
        "watched/{childId}?app={app}",
        childArg + navArgument("app") { type = NavType.StringType; nullable = true; defaultValue = null },
    ) {
        WatchShotsScreen(onBack = { navController.popBackStack() })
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
        MfaScreen(onBack = { navController.popBackStack() })
    }
    composable("password") {
        ChangePasswordScreen(onBack = { navController.popBackStack() })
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
            onBack = { navController.popBackStack() },
        )
    }
    composable("add") {
        LighthouseType {
            AddChildScreen(profile = profile, linkState = linkState(), viewModel = viewModel, onBack = { navController.popBackStack() })
        }
    }
}
