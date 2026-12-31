package com.shahaabapps.watchdog.ui.shell

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.model.ChildAccount
import com.shahaabapps.core.ui.components.OkToastHost
import com.shahaabapps.core.ui.components.OkToasts
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.ChildColor
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.dashboard.DashboardViewModel
import com.shahaabapps.watchdog.feature.dashboard.LinkState
import com.shahaabapps.watchdog.feature.home.mapHeight
import com.shahaabapps.watchdog.feature.kids.AnotherPhoneDialog
import com.shahaabapps.watchdog.feature.kids.DeviceSwitchState
import com.shahaabapps.watchdog.feature.kids.DeviceTimesViewModel
import com.shahaabapps.watchdog.feature.kids.KidView
import com.shahaabapps.watchdog.feature.kids.MergeStateDialog
import com.shahaabapps.watchdog.feature.kids.deviceChoices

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
    /** What the pill and the open menu share while a finger slides from one to the other; null: taps only. */
    val slide: MenuSlide? = null,
)

/** The menu's entries, for the child whose Apps, Inbox and Map it opens. */
// One parameter per place the menu can lead; a holder would only rename them.
@Suppress("LongParameterList")
internal fun menuEntries(
    route: String?,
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
            R.string.py_time_and_limits,
        ), OkIcons.Grid, ChildColor.VIOLET, current = screen == Tab.SCREENTIME.route) {
            openTab(Tab.SCREENTIME)
        },
        MenuEntry(str(R.string.p_rules), str(
            R.string.py_bedtime_school,
        ), OkIcons.Moon, ChildColor.VIOLET, current = screen == RULES_ROUTE) {
            openScreen(rules)
        },
        MenuEntry(str(R.string.p_inbox), str(
            R.string.p_asks_and_alerts,
        ), OkIcons.Bell, ChildColor.CORAL, badge = waiting) { openScreen(inbox) },
        // The Map page, by what the Menu calls it: where they went. The shell opens it on the day's replay.
        MenuEntry(str(R.string.py_history), str(
            R.string.py_where_they_went,
        ), OkIcons.Route, ChildColor.BLUE, current = screen == Tab.MAP.route) {
            openTab(Tab.MAP)
        },
        MenuEntry(str(R.string.p_family), str(R.string.py_people_pictures), OkIcons.Users, ChildColor.CORAL) { openScreen("manage") },
        MenuEntry(str(R.string.p_settings), str(R.string.p_account_and_help), OkIcons.Settings, color = null) { openScreen("settings") },
    )
}

/** The Menu pill. A child's devices are switched at the top of their own pages, not here. */
@Composable
internal fun ShellBottomBar(menu: ShellMenu, page: Color) {
    Column {
        MenuPill(
            open = menu.open,
            waiting = menu.waiting.values.sum(),
            onToggle = menu.toggle,
            page = page,
            slide = menu.slide,
            besideNote = OkToasts.now.collectAsState().value != null,
        )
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
        devices = deviceChoices(selectedKid.phones, lines),
        selectedId = currentChildId,
        onSelect = { id -> if (id != currentChildId) switchTab("$currentTab/$id") },
    )
}

/** The open menu over the page. Apps, Inbox and Map open for [selectedKid]; each of those pages has its own row to pick another. */
@Composable
internal fun BoxScope.ShellMenuCard(menu: ShellMenu, selectedKid: KidView) {
    MenuCard(open = menu.open, entries = menu.entries(selectedKid), onClose = menu.toggle, onFind = menu.find, slide = menu.slide)
}

/** Where a later pairing ends, as the shell shows it: a page for the new child, or for the child who got another device. */
internal class PairingEnds(
    /** "A new child" was chosen (or the device already has its child): "… is connected" comes next. */
    val onNewChild: () -> Unit,
    /** The new device, by its id, is being joined to a child: "… has two devices now" follows once it is done. */
    val onJoined: (String) -> Unit,
    /** That join ended without joining. */
    val onJoinOver: () -> Unit,
    /** A join started from a pairing is under way or just done. */
    val joining: Boolean,
)

/**
 * Over the screens: pairing and merge dialogs, the signed-out note at the bottom,
 * and the sync note. The sync note stands where Home's map meets its cards, on
 * every page; on the Map ([onMap]) it sits under the top controls.
 */
@Composable
internal fun BoxScope.ShellOverlays(
    viewModel: DashboardViewModel,
    linkState: LinkState,
    children: List<ChildAccount>,
    kids: List<KidView>,
    selectedKid: KidView,
    pairing: PairingEnds,
    over: NoteOver = NoteOver.PAGE,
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
                    pairing.onJoined(ls.childId)
                    viewModel.clearLinkState()
                    viewModel.mergePhones(kid.phoneIds.first(), listOf(ls.childId), kid.name)
                },
                onNewChild = pairing.onNewChild,
            )
        } else if (newPhone != null) {
            // Nothing to ask: it is a child of its own (or already has one).
            LaunchedEffect(ls.childId) { pairing.onNewChild() }
        }
    }
    val mergeState by viewModel.mergeState.collectAsStateWithLifecycle()
    // After a pairing the shell shows a whole page once the devices are joined; any other join ends in the dialog.
    MergeStateDialog(
        state = mergeState,
        onDismiss = {
            pairing.onJoinOver()
            viewModel.clearMergeState()
        },
        donePage = pairing.joining,
    )
    val syncPending by viewModel.syncPending.collectAsStateWithLifecycle()
    val online by viewModel.online.collectAsStateWithLifecycle()
    val sessionExpired by viewModel.sessionExpired.collectAsStateWithLifecycle()
    if (sessionExpired) {
        SignedOutBanner(
            onSignIn = { viewModel.signOut() },
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = LocalBottomBarInset.current),
        )
    } else {
        val place = when (over) {
            NoteOver.MAP -> Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = SYNC_FROM_TOP)
            NoteOver.HOME -> {
                val line = mapHeight(LocalConfiguration.current.screenHeightDp.dp, kids.size) - SYNC_ABOVE_CARDS
                Modifier.align(Alignment.TopCenter).height(line).wrapContentHeight(Alignment.Bottom)
            }
            NoteOver.PAGE -> {
                val bar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                Modifier.align(Alignment.BottomCenter).padding(bottom = pillFromBottom(bar) + SYNC_ABOVE_MENU)
            }
        }
        OfflineNote(waiting = syncPending && !online, childName = selectedKid.name, modifier = place)
    }
    // What just happened ("Leo got 15 more minutes"), beside the Menu button, which steps aside for it.
    val bars = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    OkToastHost(
        Modifier.align(Alignment.BottomCenter).padding(bottom = pillFromBottom(bars) - NOTE_BELOW_MENU),
        start = NOTE_BESIDE_MENU,
        end = NOTE_FROM_EDGE,
        minHeight = NOTE_HEIGHT,
    )
}

/** What the note about waiting changes lies over: it keeps clear of Home's cards, the Map's search and a page's words. */
internal enum class NoteOver { HOME, MAP, PAGE }

private val SYNC_ABOVE_MENU = 72.dp
private val NOTE_BELOW_MENU = 3.dp
private val NOTE_FROM_EDGE = 14.dp
private val NOTE_HEIGHT = 62.dp

/** How far above Home's cards the sync note ends, and how far under the status bar it starts on the Map. */
private val SYNC_ABOVE_CARDS = 30.dp
private val SYNC_FROM_TOP = 98.dp
