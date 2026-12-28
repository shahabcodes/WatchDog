package com.shahaabapps.watchdog.ui.shell

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.model.ChildAccount
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.theme.ChildColor
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.feature.dashboard.DashboardViewModel
import com.shahaabapps.watchdog.feature.dashboard.LinkState
import com.shahaabapps.watchdog.feature.kids.AnotherPhoneDialog
import com.shahaabapps.watchdog.feature.kids.KidView
import com.shahaabapps.watchdog.feature.kids.MergeStateDialog
import com.shahaabapps.watchdog.feature.kids.PhoneSwitcherBar
import com.shahaabapps.watchdog.feature.kids.phoneLabel

// Pieces of the parent shell: the Menu, and what shows over the screens.

/**
 * The "What's new" pointer may show: not yet shown, no two-factor notice up, not
 * over a notification deep link, and once there are children.
 */
internal fun whatsNewCanShow(alreadyShown: Boolean, mfaNoticeShowing: Boolean, deepLinked: Boolean, hasChildren: Boolean): Boolean =
    !alreadyShown && !mfaNoticeShowing && !deepLinked && hasChildren

/** The menu as the shell holds it: whether it is open, the asks waiting, and where each entry leads for a child. */
internal class ShellMenu(
    val open: Boolean,
    /** Waiting asks, by each child's first phone. */
    val waiting: Map<String, Int>,
    val toggle: () -> Unit,
    val entries: (KidView) -> List<MenuEntry>,
)

/** The menu's entries, for the child whose Apps, Inbox and Map it opens. */
// One parameter per place the menu can lead; a holder would only rename them.
@Suppress("LongParameterList")
internal fun menuEntries(
    route: String?,
    childName: String,
    waiting: Int,
    goHome: () -> Unit,
    openTab: (Tab) -> Unit,
    openScreen: (String) -> Unit,
    inbox: String,
    rules: String,
): List<MenuEntry> {
    val screen = screenOfRoute(route)
    return listOf(
        MenuEntry("Home", "Map and children", OkIcons.Home, ChildColor.BLUE, current = screen == HOME_ROUTE, open = goHome),
        MenuEntry("Apps", "$childName's time and limits", OkIcons.Grid, ChildColor.VIOLET, current = screen == Tab.SCREENTIME.route) {
            openTab(Tab.SCREENTIME)
        },
        MenuEntry("Rules", "$childName's bedtime and protection", OkIcons.Rules, ChildColor.YELLOW, current = screen == RULES_ROUTE) {
            openScreen(rules)
        },
        MenuEntry("Inbox", "$childName's asks and alerts", OkIcons.Bell, ChildColor.CORAL, badge = waiting) { openScreen(inbox) },
        MenuEntry("Map", "Places, and where $childName went", OkIcons.Route, ChildColor.GREEN, current = screen == Tab.MAP.route) {
            openTab(Tab.MAP)
        },
        MenuEntry("Family", "Children and parents", OkIcons.Users, ChildColor.PINK) { openScreen("manage") },
        MenuEntry("Settings", "Account and help", OkIcons.Settings, color = null) { openScreen("settings") },
    )
}

/** The phone switcher (for a child with several phones) above the Menu pill. */
@Composable
internal fun ShellBottomBar(
    selectedKid: KidView,
    currentChildId: String,
    currentTab: String,
    switchTab: (String) -> Unit,
    menu: ShellMenu,
) {
    Column {
        // Only on a child's own pages: Home shows every child.
        if (selectedKid.merged && currentTab != HOME_ROUTE && !menu.open) {
            PhoneSwitcherBar(
                phones = selectedKid.phones.map {
                    it.childId to phoneLabel(it, selectedKid.phones)
                },
                selectedId = currentChildId,
                onSelect = { id -> if (id != currentChildId) switchTab("$currentTab/$id") },
            )
        }
        MenuPill(open = menu.open, waiting = menu.waiting.values.sum(), onToggle = menu.toggle)
        // Back closes the open menu first.
        BackHandler(enabled = menu.open, onBack = menu.toggle)
    }
}

/** The open menu over the page. Apps, Inbox and Map open for [selectedKid]; each of those pages has its own row to pick another. */
@Composable
internal fun BoxScope.ShellMenuCard(menu: ShellMenu, selectedKid: KidView) {
    MenuCard(open = menu.open, entries = menu.entries(selectedKid), onClose = menu.toggle)
}

/** Over the screens: pairing and merge dialogs, and the sync or signed-out pill at the bottom. */
@Composable
internal fun BoxScope.ShellOverlays(
    viewModel: DashboardViewModel,
    linkState: LinkState,
    children: List<ChildAccount>,
    kids: List<KidView>,
    selectedKid: KidView,
) {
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
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = Spacing.md + LocalBottomBarInset.current),
        )
    } else {
        SyncPill(
            pending = syncPending,
            online = online,
            childName = selectedKid.name,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = Spacing.md + LocalBottomBarInset.current),
        )
    }
}
