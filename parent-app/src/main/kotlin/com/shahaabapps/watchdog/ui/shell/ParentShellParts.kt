package com.shahaabapps.watchdog.ui.shell

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.model.ChildAccount
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.ChildColor
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.dashboard.DashboardViewModel
import com.shahaabapps.watchdog.feature.dashboard.LinkState
import com.shahaabapps.watchdog.feature.kids.AnotherPhoneDialog
import com.shahaabapps.watchdog.feature.kids.DeviceChoice
import com.shahaabapps.watchdog.feature.kids.DeviceSwitchState
import com.shahaabapps.watchdog.feature.kids.DeviceTimesViewModel
import com.shahaabapps.watchdog.feature.kids.KidView
import com.shahaabapps.watchdog.feature.kids.MergeStateDialog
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
    val find: () -> Unit,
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
        MenuEntry(str(R.string.p_home), str(
            R.string.p_map_and_children,
        ), OkIcons.Home, ChildColor.BLUE, current = screen == HOME_ROUTE, open = goHome),
        MenuEntry(str(R.string.p_apps), str(
            R.string.p_x_s_limits,
            childName,
        ), OkIcons.Grid, ChildColor.VIOLET, current = screen == Tab.SCREENTIME.route) {
            openTab(Tab.SCREENTIME)
        },
        MenuEntry(str(R.string.p_rules), str(
            R.string.p_x_s_bedtime,
            childName,
        ), OkIcons.Moon, ChildColor.VIOLET, current = screen == RULES_ROUTE) {
            openScreen(rules)
        },
        MenuEntry(str(R.string.p_inbox), str(
            R.string.p_asks_and_alerts,
        ), OkIcons.Bell, ChildColor.CORAL, badge = waiting) { openScreen(inbox) },
        MenuEntry(str(R.string.p_map), str(
            R.string.p_where_x_went,
            childName,
        ), OkIcons.Route, ChildColor.BLUE, current = screen == Tab.MAP.route) {
            openTab(Tab.MAP)
        },
        MenuEntry(str(R.string.p_family), str(R.string.p_children_and_parents), OkIcons.Users, ChildColor.CORAL) { openScreen("manage") },
        MenuEntry(str(R.string.p_settings), str(R.string.p_account_and_help), OkIcons.Settings, color = null) { openScreen("settings") },
    )
}

/** The Menu pill. A child's devices are switched at the top of their own pages, not here. */
@Composable
internal fun ShellBottomBar(menu: ShellMenu) {
    Column {
        MenuPill(open = menu.open, waiting = menu.waiting.values.sum(), onToggle = menu.toggle)
        // Back closes the open menu first.
        BackHandler(enabled = menu.open, onBack = menu.toggle)
    }
}

/**
 * The device switch for [selectedKid]'s own pages: each device by its name, with
 * the time left on it. Null for a child with one device, and on Home.
 */
@Composable
internal fun deviceSwitchOf(
    selectedKid: KidView,
    currentChildId: String,
    currentTab: String,
    switchTab: (String) -> Unit,
    times: DeviceTimesViewModel = hiltViewModel(),
): DeviceSwitchState? {
    val ids = selectedKid.phoneIds
    LaunchedEffect(ids) { times.show(ids) }
    val lines by times.lines.collectAsStateWithLifecycle()
    if (!selectedKid.merged || currentTab == HOME_ROUTE) return null
    return DeviceSwitchState(
        devices = selectedKid.phones.map { DeviceChoice(it.childId, phoneLabel(it, selectedKid.phones), lines[it.childId].orEmpty()) },
        selectedId = currentChildId,
        onSelect = { id -> if (id != currentChildId) switchTab("$currentTab/$id") },
    )
}

/** The open menu over the page. Apps, Inbox and Map open for [selectedKid]; each of those pages has its own row to pick another. */
@Composable
internal fun BoxScope.ShellMenuCard(menu: ShellMenu, selectedKid: KidView) {
    MenuCard(open = menu.open, entries = menu.entries(selectedKid), onClose = menu.toggle, onFind = menu.find)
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
