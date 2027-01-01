package com.shahaabapps.watchdog.ui.shell

import android.net.Uri
import androidx.navigation.NavController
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

/** Home: every child at once. The start of the app, under every other screen. */
internal const val HOME_ROUTE = "home"

/** A child's rules, before the child ("rules/<childId>"). */
internal const val RULES_ROUTE = "rules"

/** "Find anything", opened from the Menu. */
internal const val FIND_ROUTE = "find"

/** Bedtime and School as pages of their own, under a child's Rules ("rules/<childId>/bedtime"). */
internal const val BEDTIME_PAGE = "bedtime"
internal const val SCHOOL_PAGE = "school"

/** The route of a child's Bedtime or School page. It stays a "rules" screen, so the guide on the page still runs. */
internal fun focusPageRoute(childId: String, page: String): String = "$RULES_ROUTE/$childId/$page"

/** A child's Bedtime or School page: a full page, with no Menu button. */
internal fun isFocusPageRoute(route: String?): Boolean =
    route != null && tabOfRoute(route) == RULES_ROUTE && (route.endsWith("/$BEDTIME_PAGE") || route.endsWith("/$SCHOOL_PAGE"))

/**
 * Whether the screen [opened] sits beside [under], both main pages: the move is then a fade, else
 * [opened] slides in over it. A child's page opened from Home or from a notice in the Inbox, one app's
 * page ([oneApp]) and a rule's own page are a step deeper, and so is any screen that is no main page.
 */
internal fun besideNotOver(under: String?, opened: String?, oneApp: Boolean = false): Boolean {
    val from = screenOfRoute(under)
    val to = screenOfRoute(opened)
    val deeper = oneApp || isFocusPageRoute(opened) || (to == Tab.OVERVIEW.route && from in OPEN_A_CHILD)
    return from in MAIN_PAGES && to in MAIN_PAGES && !deeper
}

/** The pages the Menu goes between, and a child's own page. */
private val MAIN_PAGES = setOf(HOME_ROUTE, RULES_ROUTE, INBOX_ROUTE, "manage") + Tab.entries.map { it.route }

/** The pages a child's own page is opened over. */
private val OPEN_A_CHILD = setOf(HOME_ROUTE, INBOX_ROUTE)

/** Home itself, or one child's own page: where the walk-through may start. */
internal fun isHomeRoute(route: String): Boolean = route == HOME_ROUTE || tabOfRoute(route) == Tab.OVERVIEW.route

/**
 * One way to open a child's page, Map or Apps ("<tab>/<childId>"): on top of
 * Home, replacing whichever of them was open. Each screen's ViewModel reads its
 * child once, from its own back-stack entry, so an entry is never reused for
 * another child: the old one is popped and a new one made. Back then leads Home.
 */
internal fun navigateToTab(navController: NavController, route: String) {
    navController.navigate(route) { popUpTo(HOME_ROUTE) }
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
    if (link.action == WatchdogMessagingService.ACTION_WEBSITES) {
        // A flagged site on the child's computer: their Websites page.
        navController.navigate("websites/${link.childId}") { launchSingleTop = true }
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
            screen == RULES_ROUTE -> navController.navigate("$RULES_ROUTE/$child") { launchSingleTop = true }
            screen == "phone" -> navController.navigate("phone/$child") { launchSingleTop = true }
            // Stepping back to a screen still on the stack pops to it instead of stacking a copy.
            !navController.popBackStack(screen, inclusive = false) ->
                navController.navigate(screen) { launchSingleTop = true }
        }
    }
}
