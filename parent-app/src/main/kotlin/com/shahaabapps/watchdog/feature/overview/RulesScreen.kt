package com.shahaabapps.watchdog.feature.overview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.model.AlertSettings
import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.core.model.InstallGuard
import com.shahaabapps.core.model.PIN_MAX_LEN
import com.shahaabapps.core.model.PIN_MIN_LEN
import com.shahaabapps.core.model.ProtectionSettings
import com.shahaabapps.core.ui.components.ConfirmDialog
import com.shahaabapps.core.ui.components.CupertinoSwitch
import com.shahaabapps.core.ui.components.OkSkeleton
import com.shahaabapps.core.ui.components.OkSkeletonCard
import com.shahaabapps.core.ui.components.OkToasts
import com.shahaabapps.core.ui.components.StatusChip
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.LocalTour
import com.shahaabapps.core.ui.tour.TourScene
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.childlocks.ChildLocksViewModel
import com.shahaabapps.watchdog.feature.focus.ChildZones
import com.shahaabapps.watchdog.feature.focus.FocusKind
import com.shahaabapps.watchdog.feature.focus.FocusViewModel
import com.shahaabapps.watchdog.feature.focus.FocusWindowPage
import com.shahaabapps.watchdog.feature.focus.HomeZoneSheet
import com.shahaabapps.watchdog.feature.focus.HueBlue
import com.shahaabapps.watchdog.feature.focus.HueCoral
import com.shahaabapps.watchdog.feature.focus.HueGreen
import com.shahaabapps.watchdog.feature.focus.HueViolet
import com.shahaabapps.watchdog.feature.focus.HueYellow
import com.shahaabapps.watchdog.feature.focus.ListCard
import com.shahaabapps.watchdog.feature.focus.LongWindowDialog
import com.shahaabapps.watchdog.feature.focus.OpenRow
import com.shahaabapps.watchdog.feature.focus.RuleDivider
import com.shahaabapps.watchdog.feature.focus.RuleRow
import com.shahaabapps.watchdog.feature.focus.RulesFocusCard
import com.shahaabapps.watchdog.feature.focus.SaveNote
import com.shahaabapps.watchdog.feature.focus.isLongWindow
import com.shahaabapps.watchdog.feature.focus.switchedWords
import com.shahaabapps.watchdog.feature.focus.windowOf
import com.shahaabapps.watchdog.feature.focus.withWindowSwitched
import com.shahaabapps.watchdog.feature.focus.zoneCity
import com.shahaabapps.watchdog.feature.installguard.InstallGuardViewModel
import com.shahaabapps.watchdog.feature.kids.ChildChoice
import com.shahaabapps.watchdog.feature.kids.LocalDeviceKind
import com.shahaabapps.watchdog.feature.kids.onComputer
import com.shahaabapps.watchdog.feature.protection.ProtectionViewModel
import com.shahaabapps.watchdog.feature.quicksetup.QuickSetupAsk
import com.shahaabapps.watchdog.feature.quicksetup.QuickSetupCard
import com.shahaabapps.watchdog.feature.quicksetup.QuickSetupSheet
import com.shahaabapps.watchdog.feature.quicksetup.QuickSetupViewModel
import com.shahaabapps.watchdog.ui.shell.LocalBottomBarInset
import com.shahaabapps.watchdog.ui.shell.LocalShellNav
import com.shahaabapps.watchdog.ui.shell.pageWash

/**
 * A child's rules in one place: bedtime and school, what keeps Shield on the
 * phone, and anything the child added on the phone. The four switches on the
 * page save at once, through the same save as the pages and sheets they belong
 * to; everything else opens its own page or sheet. Rules for apps are on Apps.
 */
@Composable
fun RulesScreen(
    /** The family and the child shown, for the row that picks whose rules these are. */
    children: List<ChildChoice>,
    selectedChildId: String,
    onSelectChild: (String) -> Unit,
    onOpenInstallGuard: () -> Unit,
    onOpenChildLocks: () -> Unit,
    /** Opens the child's places from the "Places" row; without it the shell's own way there is used. */
    onPlaces: (() -> Unit)? = null,
    viewModel: OverviewViewModel = hiltViewModel(),
    childLocksViewModel: ChildLocksViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val phoneLocks by childLocksViewModel.locks.collectAsStateWithLifecycle()
    val focusVm: FocusViewModel = hiltViewModel()
    val focus by focusVm.settings.collectAsStateWithLifecycle()
    val focusZones by focusVm.zones.collectAsStateWithLifecycle()
    val focusSealed by focusVm.sealed.collectAsStateWithLifecycle()
    val protectionVm: ProtectionViewModel = hiltViewModel()
    val protection by protectionVm.settings.collectAsStateWithLifecycle()
    val protectionAlerts by protectionVm.alerts.collectAsStateWithLifecycle()
    val installVm: InstallGuardViewModel = hiltViewModel()
    val installGuard by installVm.loadedGuard.collectAsStateWithLifecycle()
    // An inner page drawn in place of Rules: Bedtime, School or Tell me when.
    // "Find anything" may have asked for one of them, or for one of Rules' sheets: Rules then opens on it, once.
    val asked = remember { RulesPageAsk.take(selectedChildId) }
    var page by rememberSaveable { mutableStateOf(asked?.takeIf { it in RULES_PAGES }) }
    // "Both" / "Everyone": the rules of every child at once, in place of this child's. A guide walks through one
    // child's Rules, so it is not shown while one runs.
    var all by rememberSaveable { mutableStateOf(false) }
    val showAll = all && children.size >= BOTH && LocalTour.current?.active != true
    val openPlaces = onPlaces ?: LocalShellNav.current.openPlaces
    var showZoneSheet by remember { mutableStateOf(false) }
    val quickVm: QuickSetupViewModel = hiltViewModel()
    LaunchedEffect(selectedChildId) { quickVm.show(selectedChildId) }
    val quick by quickVm.state.collectAsStateWithLifecycle()
    var showQuickSetup by rememberSaveable { mutableStateOf(false) }
    // Asked for on the connected screen: opens by itself once the child's rules have been read as none.
    LaunchedEffect(quick, selectedChildId) {
        val state = quick ?: return@LaunchedEffect
        if (QuickSetupAsk.childId == selectedChildId && state.childId == selectedChildId) {
            QuickSetupAsk.childId = null
            if (state.fresh) showQuickSetup = true
        }
    }
    var showProtectionSheet by remember { mutableStateOf(false) }
    // The part of Protection a row opened; none when the guide opens the whole sheet.
    var protectionPart by remember { mutableStateOf<ProtectionPart?>(null) }
    // The guides open the protection sheet for its steps: all of it, as they describe it.
    TourScene("home.protection") { protectionPart = null; showProtectionSheet = it }
    val openPart: (ProtectionPart) -> Unit = { protectionPart = it; showProtectionSheet = true }
    LaunchedEffect(asked) {
        when (asked) {
            RULES_SHEET_NEW_APPS -> openPart(ProtectionPart.NewApps)
            RULES_SHEET_POPUPS -> openPart(ProtectionPart.Popups)
            RULES_SHEET_ZONE -> showZoneSheet = true
        }
    }
    // Until this child's data arrives, the name from the family list.
    val childName = state.childName.ifBlank { children.firstOrNull { it.id == selectedChildId }?.name.orEmpty() }

    // "Tell me when": each switch is saved as it is turned. The switch itself is the answer: only a save that
    // failed is told.
    val saveAlerts: ProtectionSave = { uninstallBlocked, blockNewApps, newAppsBlocked, lockSettings, multiWindowBlock, newPin, alerts ->
        protectionVm.save(uninstallBlocked, blockNewApps, lockSettings, multiWindowBlock, newPin, alerts, newAppsBlocked)
    }
    // What is said once a Protection choice is saved, with Undo only where going back takes no protection away.
    val protectionNote: (String, ProtectionSettings?, ProtectionSettings, Boolean) -> SaveNote = { words, before, after, newPin ->
        val undo = before?.takeIf { canUndoProtection(it, after, newPin) }?.let { was -> { protectionVm.putBack(was, after) } }
        SaveNote(words, undo)
    }
    // A choice made in a sheet: "Saved", and for a new PIN that it should be written down.
    val saveProtection: ProtectionSave = { uninstallBlocked, blockNewApps, newAppsBlocked, lockSettings, multiWindowBlock, newPin, alerts ->
        val before = protection
        val after = (before ?: ProtectionSettings()).copy(
            uninstallBlocked = uninstallBlocked,
            blockNewApps = blockNewApps,
            newAppsBlocked = newAppsBlocked,
            lockSettings = lockSettings,
            multiWindowBlock = multiWindowBlock,
        )
        val words = str(if (newPin != null) R.string.pw_pin_saved_write_it_down else R.string.pw_saved)
        val said = protectionNote(words, before, after, newPin != null)
        protectionVm.save(uninstallBlocked, blockNewApps, lockSettings, multiWindowBlock, newPin, alerts, newAppsBlocked, said)
    }
    // A switch of "Keep the app on their phone", saved at once: only that switch changes, the PIN stays as it is.
    val setKeep: (Boolean, Boolean) -> Unit = { blocked, lock ->
        val now = protection
        val tell = protectionAlerts
        if (now != null && tell != null) {
            // Only the PIN switched off has words of its own. Switching one off (asked about first) can be undone:
            // that switches it on again. Switching one on is not undone from the note, which would switch it off unasked.
            val pinOff = now.uninstallBlocked && !blocked
            val words = str(if (pinOff) R.string.pw_anyone_can_remove_okiddo_kids_now else R.string.pw_saved)
            // The lock's switch is its own answer: only a save that failed is told.
            val said = if (now.uninstallBlocked == blocked) {
                null
            } else {
                protectionNote(words, now, now.copy(uninstallBlocked = blocked, lockSettings = lock), false)
            }
            protectionVm.save(blocked, now.blockNewApps, lock, now.multiWindowBlock, null, tell, now.newAppsBlocked, said)
        }
    }
    // Switching one of the two OFF takes protection away, so it is asked about first:
    // true for the PIN, false for the lock.
    var askOff by remember { mutableStateOf<Boolean?>(null) }
    val keepActions = KeepActions(
        setPin = { on ->
            val now = protection
            when {
                now == null -> Unit
                !on -> askOff = true
                // Needing a PIN with none set: the PIN is typed first, and its Save switches this on.
                !now.hasPin -> openPart(ProtectionPart.Pin)
                else -> setKeep(true, now.lockSettings)
            }
        },
        setLock = { on ->
            if (on) {
                protection?.let { setKeep(it.uninstallBlocked, true) }
            } else {
                askOff = false
            }
        },
        changePin = { openPart(ProtectionPart.Pin) },
    )
    askOff?.let { pin ->
        val title = if (pin) R.string.py_rules_let_anyone_remove_it_from_x else R.string.py_rules_unlock_the_settings_on_x
        val what = when (pin) {
            true -> R.string.py_rules_removing_it_will_not_need_your_pin
            false -> R.string.py_rules_the_pages_that_switch_it_off_will_open
        }
        ConfirmDialog(
            title = str(title, phoneOf(childName, LocalDeviceKind.current)),
            message = str(what),
            confirmText = str(R.string.py_rules_turn_it_off),
            cancelText = str(R.string.py_rules_keep_it_on),
            onConfirm = {
                askOff = null
                // Saved only here, and only the one switch that was asked about.
                protection?.let { now -> if (pin) setKeep(false, now.lockSettings) else setKeep(now.uninstallBlocked, false) }
            },
            onDismiss = { askOff = null },
        )
    }
    // Bedtime or School switched on Rules, saved at once as its page would save it. A window that
    // would close the phone most of the day is asked about first, as on the page; so is switching one off.
    var askLong by remember { mutableStateOf<Pair<FocusKind, FocusSettings>?>(null) }
    var askWindowOff by remember { mutableStateOf<Pair<FocusKind, FocusSettings>?>(null) }
    // What is said once a switched window is saved. Off can be undone: the times as they were are written back.
    val switchedNote: (FocusKind, FocusSettings) -> SaveNote = { kind, next ->
        val before = focus
        val on = windowOf(next, kind).enabled
        val name = str(if (kind == FocusKind.Bedtime) R.string.p_bedtime else R.string.p_school)
        SaveNote(switchedWords(name, on, childName), if (on || before == null) null else ({ focusVm.putBack(before) }))
    }
    val switchWindow: (FocusKind, Boolean) -> Unit = { kind, on ->
        val saved = focus
        // Null while unread, and when the times can't be opened on this phone: no switch is drawn then, and nothing is saved.
        if (saved != null && !focusSealed) {
            val next = withWindowSwitched(saved, kind, on)
            when {
                !on -> askWindowOff = kind to next
                isLongWindow(windowOf(next, kind)) -> askLong = kind to next
                else -> focusVm.save(next, switchedNote(kind, next))
            }
        }
    }
    askWindowOff?.let { (kind, next) ->
        ConfirmDialog(
            title = str(R.string.pr5_turn_x_off, str(if (kind == FocusKind.Bedtime) R.string.p_bedtime else R.string.p_school)),
            message = str(R.string.pr5_apps_stay_open_for_x, childName.ifBlank { str(R.string.pb_your_child) }),
            confirmText = str(R.string.py_rules_turn_it_off),
            cancelText = str(R.string.py_rules_keep_it_on),
            // Saved only here.
            onConfirm = { askWindowOff = null; focusVm.save(next, switchedNote(kind, next)) },
            onDismiss = { askWindowOff = null },
        )
    }
    askLong?.let { (kind, next) ->
        LongWindowDialog(
            name = str(if (kind == FocusKind.Bedtime) R.string.p_bedtime else R.string.p_school),
            window = windowOf(next, kind),
            childName = childName,
            onConfirm = { askLong = null; focusVm.save(next, switchedNote(kind, next)) },
            onDismiss = { askLong = null },
        )
    }
    if (showAll && page == null) {
        RulesAllPage(
            children = children,
            // Counted only once the child's data is in; "0 saved" before that would not be true.
            lead = AllLead(selectedChildId, childName, state.placesCount.takeIf { !state.loading }),
            onPick = { id ->
                all = false
                if (id != selectedChildId) onSelectChild(id)
            },
            openPlaces = openPlaces,
        )
        return
    }
    val scroll = rememberScrollState()
    RulesPages(page) { at ->
        when (at) {
            PAGE_BEDTIME -> FocusWindowPage(FocusKind.Bedtime, focusVm, focus, childName, onDismiss = { page = null })
            PAGE_SCHOOL -> FocusWindowPage(FocusKind.School, focusVm, focus, childName, onDismiss = { page = null })
            PAGE_ALERTS -> ProtectionAlertsPage(
                initial = protection,
                initialAlerts = protectionAlerts,
                childName = childName,
                onClose = { page = null },
                // Each switch is saved as it is turned; the page stays open.
                onSave = saveAlerts,
            )
            else -> Column(
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
                modifier = Modifier
                    .fillMaxSize()
                    .background(AppTheme.colors.groupedBackground)
                    .pageWash(AppTheme.colors.wash)
                    .statusBarsPadding()
                    .verticalScroll(scroll)
                    .padding(top = 14.dp, bottom = Spacing.lg + LocalBottomBarInset.current),
            ) {
                Column(Modifier.padding(horizontal = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    RulesTop(childName, children, selectedChildId, all = false, onAll = { all = true }, onSelect = onSelectChild)
                    // First rules in one go, offered only while this child has none.
                    if (quick?.fresh == true && quick?.childId == selectedChildId) {
                        QuickSetupCard(childName, onOpen = { showQuickSetup = true })
                    }
                    // Still being read: grey blocks stand where the cards will be, so nothing is shown as off
                    // before it is known. Sealed times never arrive, so they don't count.
                    val reading = (focus == null && !focusSealed) || protection == null || protectionAlerts == null
                    if (reading) RulesLoading()
                    if (!reading) RulesFocusCard(
                        settings = focus,
                        onOpenBedtime = { page = PAGE_BEDTIME },
                        onOpenSchool = { page = PAGE_SCHOOL },
                        onSwitch = switchWindow,
                        modifier = Modifier.tourTarget("home.focusCard"),
                    )
                    if (!reading) Column(Modifier.tourTarget("home.protection")) {
                        val computer = onComputer
                        val heading = if (computer) R.string.pw_keep_the_app_on_their_computer else R.string.px_keep_the_app_on_their_phone
                        RulesHeading(str(heading))
                        // No switch before both the settings and the alerts are in: a save sends both.
                        if (computer) {
                            ComputerKeepCard(state.permissions?.adminActive)
                        } else {
                            KeepCard(protection.takeIf { protectionAlerts != null }, state.permissions?.adminActive, childName, keepActions)
                        }
                    }
                    if (!reading) Column {
                        RulesHeading(str(R.string.px_apps_and_alerts))
                        AppsAndAlertsCard(
                            protection = protection,
                            alerts = protectionAlerts,
                            installGuard = installGuard,
                            zones = focusZones,
                            childName = childName,
                            actions = RulesActions(
                                openPart = openPart,
                                openInstalls = onOpenInstallGuard,
                                openAlerts = { page = PAGE_ALERTS },
                                openPlaces = openPlaces,
                                // Counted only once the child's data is in; "0 saved" before that would not be true.
                                placesCount = state.placesCount.takeIf { !state.loading },
                                openZone = { showZoneSheet = true },
                            ),
                        )
                    }
                }
                // Restrictions the child added in Shield (only a parent removes them).
                val added = phoneLocks.orEmpty()
                if (added.isNotEmpty()) PhoneLocksSection(added, onOpenChildLocks)
            }
        }
    }

    if (showZoneSheet) {
        HomeZoneSheet(zones = focusZones, onPick = { focusVm.setZone(it); showZoneSheet = false }, onDismiss = { showZoneSheet = false })
    }
    if (showProtectionSheet) {
        ProtectionEditorSheet(
            initial = protection,
            initialAlerts = protectionAlerts,
            onClose = { showProtectionSheet = false },
            onOpenInstallGuard = onOpenInstallGuard,
            onSave = { uninstallBlocked, blockNewApps, newAppsBlocked, lockSettings, multiWindowBlock, newPin, alerts ->
                saveProtection(uninstallBlocked, blockNewApps, newAppsBlocked, lockSettings, multiWindowBlock, newPin, alerts)
                showProtectionSheet = false
            },
            part = protectionPart,
        )
    }
    val quickState = quick
    if (showQuickSetup && quickState != null) {
        val done: (Boolean) -> Unit = { ok ->
            val text = if (ok) str(R.string.p_x_s_first_rules_are_set, childName) else str(R.string.p_some_of_it_didnt_go_through_check)
            OkToasts.show(text)
        }
        QuickSetupSheet(
            childName = childName,
            state = quickState,
            siblings = children.filter { it.id != selectedChildId },
            onUse = { answers -> showQuickSetup = false; quickVm.use(answers, done) },
            onCopy = { other -> showQuickSetup = false; quickVm.copyFrom(other.id, done) },
            onDismiss = { showQuickSetup = false },
        )
    }
}

/**
 * The top of Rules: its name, then who the rules are for ("Both" or "Everyone" first, then each child).
 * With [all] the rules shown are every child's, and the page is not named after one child.
 */
@Composable
internal fun RulesTop(
    childName: String,
    children: List<ChildChoice>,
    selectedChildId: String,
    all: Boolean,
    onAll: () -> Unit,
    onSelect: (String) -> Unit,
) {
    Text(
        str(R.string.p_rules),
        style = OkType.pageTitle,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.heightIn(min = 50.dp).wrapContentHeight().semantics {
            heading()
            if (!all && childName.isNotBlank()) contentDescription = str(R.string.pa_x_s_rules, childName)
        },
    )
    RulesWhoRow(children, selectedChildId, all, onAll, onSelect)
}

private const val PAGE_BEDTIME = "bedtime"
private const val PAGE_SCHOOL = "school"
private const val PAGE_ALERTS = "alerts"

/** "Tell me when", Bedtime and School, as [RulesPageAsk] names them. */
internal const val RULES_PAGE_ALERTS = PAGE_ALERTS
internal const val RULES_PAGE_BEDTIME = PAGE_BEDTIME
internal const val RULES_PAGE_SCHOOL = PAGE_SCHOOL
private val RULES_PAGES = setOf(PAGE_BEDTIME, PAGE_SCHOOL, PAGE_ALERTS)

/** The sheets of Rules that [RulesPageAsk] can ask for: Rules opens with the sheet over it. */
internal const val RULES_SHEET_NEW_APPS = "newapps"
internal const val RULES_SHEET_POPUPS = "popups"
internal const val RULES_SHEET_ZONE = "zone"

/**
 * A page inside Rules (or one of its sheets) that the next Rules screen of one child should open on:
 * "Find anything" sets it just before it opens Rules, and Rules takes it once.
 */
internal object RulesPageAsk {
    @Volatile
    private var asked: Pair<String, String>? = null

    fun ask(childId: String, page: String) {
        asked = childId to page
    }

    /** The page asked for [childId], or null; either way nothing stays asked. */
    fun take(childId: String): String? {
        val (child, page) = asked ?: return null
        asked = null
        return page.takeIf { child == childId }
    }
}

/** How many rows the loading list shows, and how wide their two lines are. */
private const val LOADING_ROWS = 4
private const val LOADING_LINE_1 = 0.58f
private const val LOADING_LINE_2 = 0.82f

/**
 * Rules while its settings are being read: two card-sized blocks and a list of four rows, all grey, as the
 * design has them. TalkBack hears what is being waited for.
 */
@Composable
internal fun RulesLoading() {
    val waiting = str(R.string.px_getting_the_real_settings)
    OkSkeletonCard()
    OkSkeletonCard()
    ListCard(Modifier.clearAndSetSemantics { contentDescription = waiting }) {
        repeat(LOADING_ROWS) { row ->
            if (row > 0) RuleDivider()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 11.dp),
            ) {
                OkSkeleton(Modifier.size(44.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    OkSkeleton(Modifier.fillMaxWidth(LOADING_LINE_1).height(14.dp), radius = 5.dp)
                    OkSkeleton(Modifier.fillMaxWidth(LOADING_LINE_2).height(12.dp), radius = 5.dp)
                }
            }
        }
    }
}

/** A section's name on Rules: "Keep the app on their phone". */
@Composable
internal fun RulesHeading(text: String) {
    Text(
        text,
        style = OkType.childName.copy(fontSize = 20.sp, lineHeight = 25.sp),
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(top = 6.dp, bottom = 12.dp).semantics { heading() },
    )
}

/** What the rows of "Apps and alerts" open. */
private class RulesActions(
    val openPart: (ProtectionPart) -> Unit,
    val openInstalls: () -> Unit,
    val openAlerts: () -> Unit,
    val openZone: () -> Unit,
    val openPlaces: () -> Unit,
    val placesCount: Int?,
)

/** What the rows of "Keep the app on their phone" do: the two switches save at once. */
private class KeepActions(val setPin: (Boolean) -> Unit, val setLock: (Boolean) -> Unit, val changePin: () -> Unit)

/**
 * "Keep the app on their phone": whether removing it needs a PIN, whether the
 * phone's settings are locked, and changing the PIN. The two switches save at
 * once. [adminActive] is the phone's real state (null while unknown): the
 * setting can be on here before the phone has switched it on, and the row says
 * so. No switch is drawn before the settings have been read.
 */
@Composable
private fun KeepCard(protection: ProtectionSettings?, adminActive: Boolean?, childName: String, actions: KeepActions) {
    val blocked = protection?.uninstallBlocked
    val waiting = blocked == true && adminActive == false
    ListCard {
        RuleRow(
            icon = OkIcons.Key,
            hue = HueYellow,
            title = str(R.string.px_needs_a_pin_to_remove),
            subtitle = when {
                blocked == null -> str(R.string.p_checking)
                waiting -> str(R.string.p_waiting_for_x_to_switch_it_on, phoneOf(childName, LocalDeviceKind.current))
                else -> pinWords(blocked)
            },
            iconOff = blocked == false,
        ) { SwitchOrDots(blocked, str(R.string.px_needs_a_pin_to_remove), actions.setPin) }
        RuleDivider()
        RuleRow(
            icon = OkIcons.Lock,
            hue = HueBlue,
            title = str(R.string.px_lock_the_phone_settings),
            subtitle = protection?.let { lockWords(it.lockSettings) } ?: str(R.string.p_checking),
            iconOff = protection?.lockSettings == false,
        ) { SwitchOrDots(protection?.lockSettings, str(R.string.px_lock_the_phone_settings), actions.setLock) }
        if (protection?.uninstallBlocked == true && protection.hasPin) {
            RuleDivider()
            OpenRow(
                icon = OkIcons.Refresh,
                hue = HueBlue,
                title = str(R.string.px_change_the_pin),
                subtitle = str(R.string.px_x_to_x_digits, PIN_MIN_LEN, PIN_MAX_LEN),
                onClick = actions.changePin,
            )
        }
    }
}

/** On a computer there is no PIN and no settings lock: what keeps the app there is the child's own, standard account. */
@Composable
private fun ComputerKeepCard(adminActive: Boolean?) {
    val title = if (adminActive == false) R.string.pw_their_account_is_an_administrator else R.string.pw_only_an_administrator_removes_it
    ListCard {
        RuleRow(
            icon = OkIcons.Lock,
            hue = if (adminActive == false) HueCoral else HueBlue,
            title = str(title),
            subtitle = when (adminActive) {
                null -> str(R.string.p_checking)
                true -> str(R.string.pw_keep_the_password_to_yourself)
                false -> str(R.string.pw_make_it_a_standard_account)
            },
        ) {}
    }
}

/** A row's switch, named [name] for TalkBack; "…" in its place until [checked] has been read. */
@Composable
private fun SwitchOrDots(checked: Boolean?, name: String, onChange: (Boolean) -> Unit) {
    if (checked == null) {
        StatusChip("…", AppTheme.colors.secondaryLabel)
    } else {
        CupertinoSwitch(checked = checked, onCheckedChange = onChange, modifier = Modifier.semantics { contentDescription = name })
    }
}

/** "Apps and alerts": new apps, downloaded files, pop-ups, alerts and the home time zone, each with what is set now. */
@Composable
private fun AppsAndAlertsCard(
    protection: ProtectionSettings?,
    alerts: AlertSettings?,
    installGuard: InstallGuard?,
    zones: ChildZones,
    childName: String,
    actions: RulesActions,
) {
    val checking = str(R.string.p_checking)
    // Downloaded files, pop-ups and places are a phone's.
    val computer = onComputer
    ListCard {
        OpenRow(
            icon = OkIcons.Plus,
            hue = HueBlue,
            title = str(R.string.p_new_apps),
            subtitle = protection?.let { newAppsName(it) } ?: checking,
            onClick = { actions.openPart(ProtectionPart.NewApps) },
        )
        RuleDivider()
        if (!computer) {
            OpenRow(
                icon = OkIcons.Box,
                hue = HueYellow,
                title = str(R.string.px_downloaded_files),
                subtitle = installGuard?.let { installsWords(it) } ?: checking,
                onClick = actions.openInstalls,
            )
            RuleDivider()
            OpenRow(
                icon = OkIcons.Popup,
                hue = HueViolet,
                title = str(R.string.px_pop_ups_split_screen),
                subtitle = protection?.let { popupsName(it.multiWindowBlock) } ?: checking,
                onClick = { actions.openPart(ProtectionPart.Popups) },
            )
            RuleDivider()
        }
        OpenRow(
            icon = OkIcons.Siren,
            hue = HueCoral,
            title = str(R.string.find_tell_me_when),
            subtitle = alerts?.let { str(R.string.px_x_of_x_alerts_on, alertsOn(it), ALERT_COUNT) } ?: checking,
            onClick = actions.openAlerts,
        )
        RuleDivider()
        if (!computer) {
            OpenRow(
                icon = OkIcons.Pin,
                hue = HueCoral,
                title = str(R.string.p_places),
                subtitle = when (val count = actions.placesCount) {
                    null -> checking
                    1 -> str(R.string.pa_t_1_saved)
                    else -> str(R.string.pa_x_saved, count)
                },
                onClick = actions.openPlaces,
            )
            RuleDivider()
        }
        val who = childName.ifBlank { str(R.string.pb_your_child) }
        OpenRow(
            icon = OkIcons.Zone,
            hue = HueGreen,
            title = str(R.string.p_time_zone),
            subtitle = when {
                // The phone is somewhere else: the times are home's, not the phone's.
                zones.away -> str(R.string.p_x_s_phone_is_on_x_time_tap_to, who, zoneCity(zones.phone))
                zones.home.isBlank() -> str(R.string.p_not_set_yet_tap_to_choose)
                else -> zoneCity(zones.home)
            },
            onClick = actions.openZone,
            subtitleColor = if (zones.away) AppTheme.colors.destructive else Color.Unspecified,
        )
    }
}

/** What the downloaded-files guard does now, in a few words. */
internal fun installsWords(guard: InstallGuard): String = when {
    !guard.enabled -> str(R.string.px_anything_goes)
    guard.allowlist -> str(R.string.px_only_x_picked, guard.packages.size)
    else -> str(R.string.px_all_but_the_ones_you_pick)
}
