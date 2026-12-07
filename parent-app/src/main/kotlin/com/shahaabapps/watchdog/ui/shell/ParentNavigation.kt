package com.shahaabapps.watchdog.ui.shell

import android.net.Uri
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import com.shahaabapps.core.model.ChildAccount
import com.shahaabapps.core.ui.tour.TourNavigator
import com.shahaabapps.watchdog.messaging.WatchdogMessagingService
import com.shahaabapps.watchdog.ui.RequestDeepLink

/** The tab of a "<tab>/<childId>?…" route, e.g. "screentime". */
internal fun tabOfRoute(route: String): String = route.substringBefore("/")

/** The child of a "<tab>/<childId>?…" route. */
internal fun childOfRoute(route: String): String = route.substringAfter("/").substringBefore("?")

/** The screen a route is on, without its arguments ("alerts/{childId}?…" → "alerts"). */
internal fun screenOfRoute(route: String?): String? = route?.substringBefore("/")?.substringBefore("?")

/**
 * Whether opening [route] brings its tab back as it was saved: only for a tab
 * other than Home, saved for the same child, and not when the route carries
 * arguments (?app= opens one app's rule sheet: a fresh screen, not the saved one).
 */
internal fun restoresSavedTab(route: String, savedTabChild: Map<String, String>): Boolean {
    val tab = tabOfRoute(route)
    return tab != Tab.OVERVIEW.route && savedTabChild[tab] == childOfRoute(route) && !route.contains("?")
}

/**
 * One consistent way to move between tab destinations ("<tab>/<childId>"),
 * so the saved/restored back stack stays coherent however a tab was opened.
 * Each screen's ViewModel reads its child once, from its own back-stack entry,
 * so an entry must never be reused for another child: launchSingleTop keeps the
 * old entry (new arguments, old ViewModel) and restoreState brings back the tab
 * as it was saved, for whichever child that was. On a change of child the stack
 * is rebuilt from that child's Home, and a tab is restored only when it was
 * saved for the same child.
 */
internal fun navigateToTab(navController: NavController, savedTabChild: MutableMap<String, String>, route: String) {
    val tab = tabOfRoute(route)
    val child = childOfRoute(route)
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
        restoreState = restoresSavedTab(route, savedTabChild)
    }
}

/**
 * Opens a request notification's deep link: the child's Map, Shield restrictions,
 * an app's rule sheet, or the Alerts bell on the ask.
 */
internal fun openDeepLink(
    link: RequestDeepLink,
    children: List<ChildAccount>,
    navController: NavController,
    switchTab: (String) -> Unit,
    onDeepLinkHandled: () -> Unit,
) {
    if (children.none { it.childId == link.childId }) {
        onDeepLinkHandled()
        return
    }
    if (link.action == WatchdogMessagingService.ACTION_OPEN_MAP) {
        switchTab("${Tab.MAP.route}/${link.childId}")
        onDeepLinkHandled()
        return
    }
    if (link.action == WatchdogMessagingService.ACTION_CHILD_LOCKS) {
        // The child added a restriction in Shield: the list, where it can be removed.
        navController.navigate("childlocks/${link.childId}") { launchSingleTop = true }
        onDeepLinkHandled()
        return
    }
    if (link.action == WatchdogMessagingService.ACTION_APP_RULES) {
        // A blocked-app alert: that child's Activity tab, on the app's rule sheet.
        val app = link.appPackage?.let { "?app=${Uri.encode(it)}" }.orEmpty()
        switchTab("${Tab.SCREENTIME.route}/${link.childId}$app")
        onDeepLinkHandled()
        return
    }
    // Replace an open bell rather than reuse it: a reused screen kept the
    // previous link's ask and action, so a notification's Approve didn't
    // open the approval for its own ask.
    navController.navigate(
        "alerts/${link.childId}?requestId=${link.requestId}&action=${link.action}",
    ) { popUpTo("alerts/{childId}?requestId={requestId}&action={action}") { inclusive = true } }
    onDeepLinkHandled()
}

/** Moves the walk-through between the shell's screens, for the child last picked. */
internal class ShellTourNavigator(
    private val navController: NavController,
    private val switchTab: (String) -> Unit,
    private val currentChild: () -> String,
) : TourNavigator {
    /**
     * True while a guide started from an App guide chapter runs: tabs then open on
     * top of the chapter instead of replacing the stack, so Back returns to it.
     */
    var keepStack = false

    override fun isOn(screen: String): Boolean =
        screenOfRoute(navController.currentDestination?.route) == screen

    override fun open(screen: String) {
        val child = currentChild()
        val tab = Tab.entries.any { it.route == screen }
        when {
            tab && keepStack -> navController.navigate("$screen/$child") { launchSingleTop = true }
            tab -> switchTab("$screen/$child")
            screen == "alerts" -> navController.navigate("alerts/$child") { launchSingleTop = true }
            screen == "phone" -> navController.navigate("phone/$child") { launchSingleTop = true }
            // Stepping back to a screen still on the stack pops to it instead of stacking a copy.
            !navController.popBackStack(screen, inclusive = false) ->
                navController.navigate(screen) { launchSingleTop = true }
        }
    }
}
