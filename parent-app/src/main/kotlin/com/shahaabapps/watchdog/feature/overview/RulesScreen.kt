package com.shahaabapps.watchdog.feature.overview

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.model.AlertSettings
import com.shahaabapps.core.model.InstallGuard
import com.shahaabapps.core.model.PIN_MAX_LEN
import com.shahaabapps.core.model.PIN_MIN_LEN
import com.shahaabapps.core.model.ProtectionSettings
import com.shahaabapps.core.ui.components.StatusChip
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Spacing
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
import com.shahaabapps.watchdog.feature.focus.OpenRow
import com.shahaabapps.watchdog.feature.focus.RuleDivider
import com.shahaabapps.watchdog.feature.focus.RuleRow
import com.shahaabapps.watchdog.feature.focus.RulesFocusCard
import com.shahaabapps.watchdog.feature.focus.zoneCity
import com.shahaabapps.watchdog.feature.installguard.InstallGuardViewModel
import com.shahaabapps.watchdog.feature.kids.ChildChoice
import com.shahaabapps.watchdog.feature.kids.WhichChildRow
import com.shahaabapps.watchdog.feature.protection.ProtectionViewModel
import com.shahaabapps.watchdog.feature.quicksetup.QuickSetupAsk
import com.shahaabapps.watchdog.feature.quicksetup.QuickSetupCard
import com.shahaabapps.watchdog.feature.quicksetup.QuickSetupSheet
import com.shahaabapps.watchdog.feature.quicksetup.QuickSetupViewModel
import com.shahaabapps.watchdog.ui.shell.LocalBottomBarInset

/**
 * A child's rules in one place: bedtime and school, what keeps Shield on the
 * phone, and anything the child added on the phone. Each opens the same sheet
 * as on the child's own page. Rules for apps are on Apps.
 */
@Composable
fun RulesScreen(
    /** The family and the child shown, for the row that picks whose rules these are. */
    children: List<ChildChoice>,
    selectedChildId: String,
    onSelectChild: (String) -> Unit,
    onOpenInstallGuard: () -> Unit,
    onOpenChildLocks: () -> Unit,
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
    var page by rememberSaveable { mutableStateOf<String?>(null) }
    var showZoneSheet by remember { mutableStateOf(false) }
    val quickVm: QuickSetupViewModel = hiltViewModel()
    LaunchedEffect(selectedChildId) { quickVm.show(selectedChildId) }
    val quick by quickVm.state.collectAsStateWithLifecycle()
    var showQuickSetup by rememberSaveable { mutableStateOf(false) }
    val quickContext = LocalContext.current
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
    // Until this child's data arrives, the name from the family list.
    val childName = state.childName.ifBlank { children.firstOrNull { it.id == selectedChildId }?.name.orEmpty() }

    val saveProtection: ProtectionSave = { uninstallBlocked, blockNewApps, newAppsBlocked, lockSettings, multiWindowBlock, newPin, alerts ->
        protectionVm.save(uninstallBlocked, blockNewApps, lockSettings, multiWindowBlock, newPin, alerts, newAppsBlocked)
    }
    val scroll = rememberScrollState()
    when (page) {
        PAGE_BEDTIME -> FocusWindowPage(FocusKind.Bedtime, focusVm, focus, childName, onDismiss = { page = null })
        PAGE_SCHOOL -> FocusWindowPage(FocusKind.School, focusVm, focus, childName, onDismiss = { page = null })
        PAGE_ALERTS -> ProtectionAlertsPage(
            initial = protection,
            initialAlerts = protectionAlerts,
            childName = childName,
            onClose = { page = null },
            onSave = { uninstallBlocked, blockNewApps, newAppsBlocked, lockSettings, multiWindowBlock, newPin, alerts ->
                saveProtection(uninstallBlocked, blockNewApps, newAppsBlocked, lockSettings, multiWindowBlock, newPin, alerts)
                page = null
            },
        )
    }
    if (page != null) return

    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.colors.groupedBackground)
            .statusBarsPadding()
            .verticalScroll(scroll)
            .padding(top = Spacing.sm, bottom = Spacing.lg + LocalBottomBarInset.current),
    ) {
        Column(Modifier.padding(horizontal = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Text(
                str(R.string.p_rules),
                style = OkType.pageTitle,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics {
                    heading()
                    if (childName.isNotBlank()) contentDescription = str(R.string.pa_x_s_rules, childName)
                },
            )
            WhichChildRow(children, selectedChildId, onSelectChild)
            // First rules in one go, offered only while this child has none.
            if (quick?.fresh == true && quick?.childId == selectedChildId) {
                QuickSetupCard(childName, onOpen = { showQuickSetup = true })
            }
            RulesFocusCard(
                settings = focus,
                onOpenBedtime = { page = PAGE_BEDTIME },
                onOpenSchool = { page = PAGE_SCHOOL },
                modifier = Modifier.tourTarget("home.focusCard"),
            )
            Column(Modifier.tourTarget("home.protection")) {
                RulesHeading(str(R.string.px_keep_the_app_on_their_phone))
                KeepCard(protection, state.permissions?.adminActive, childName, openPart)
            }
            Column {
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
                        openZone = { showZoneSheet = true },
                    ),
                )
            }
        }
        // Restrictions the child added in Shield (only a parent removes them).
        val added = phoneLocks.orEmpty()
        if (added.isNotEmpty()) PhoneLocksSection(added, onOpenChildLocks)
        // Still being read: the rows say "Checking…", and this says why. Sealed times never arrive, so they don't count.
        val reading = (focus == null && !focusSealed) || protection == null || protectionAlerts == null
        if (reading) {
            Text(
                str(R.string.px_getting_the_real_settings),
                style = OkType.small.copy(fontSize = 14.5.sp, lineHeight = 20.sp),
                color = AppTheme.colors.secondaryLabel,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg),
            )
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
            Toast.makeText(quickContext, text, Toast.LENGTH_LONG).show()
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

private const val PAGE_BEDTIME = "bedtime"
private const val PAGE_SCHOOL = "school"
private const val PAGE_ALERTS = "alerts"

/** A section's name on Rules: "Keep the app on their phone". */
@Composable
private fun RulesHeading(text: String) {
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
)

/**
 * "Keep the app on their phone": whether removing it needs a PIN, whether the
 * phone's settings are locked, and changing the PIN. Each row opens the sheet
 * where it is changed and saved. [adminActive] is the phone's real state (null
 * while unknown): the setting can be on here before the phone has switched it
 * on, and the row says so. Nothing is shown as off before it has been read.
 */
@Composable
private fun KeepCard(protection: ProtectionSettings?, adminActive: Boolean?, childName: String, openPart: (ProtectionPart) -> Unit) {
    val blocked = protection?.uninstallBlocked
    val waiting = blocked == true && adminActive == false
    ListCard {
        RuleRow(
            icon = OkIcons.Key,
            hue = HueYellow,
            title = str(R.string.px_needs_a_pin_to_remove),
            subtitle = when {
                blocked == null -> str(R.string.p_checking)
                waiting -> str(R.string.p_waiting_for_x_to_switch_it_on, phoneOf(childName))
                else -> pinWords(blocked)
            },
            modifier = Modifier.clickable(role = Role.Button) { openPart(ProtectionPart.Keep) },
            iconOff = blocked == false,
        ) {
            when {
                blocked == null -> StatusChip("…", AppTheme.colors.secondaryLabel)
                waiting -> StatusChip(str(R.string.p_not_active_yet), AppTheme.colors.warn)
                else -> OnOffChip(blocked)
            }
        }
        RuleDivider()
        RuleRow(
            icon = OkIcons.Lock,
            hue = HueBlue,
            title = str(R.string.px_lock_the_phone_settings),
            subtitle = protection?.let { lockWords(it.lockSettings) } ?: str(R.string.p_checking),
            modifier = Modifier.clickable(role = Role.Button) { openPart(ProtectionPart.Keep) },
            iconOff = protection?.lockSettings == false,
        ) {
            if (protection == null) StatusChip("…", AppTheme.colors.secondaryLabel) else OnOffChip(protection.lockSettings)
        }
        if (protection?.uninstallBlocked == true && protection.hasPin) {
            RuleDivider()
            OpenRow(
                icon = OkIcons.Refresh,
                hue = HueBlue,
                title = str(R.string.px_change_the_pin),
                subtitle = str(R.string.px_x_to_x_digits, PIN_MIN_LEN, PIN_MAX_LEN),
                onClick = { openPart(ProtectionPart.Pin) },
            )
        }
    }
}

/** "On" in green or "Off" in grey, at the end of a row whose sheet holds the switch. */
@Composable
private fun OnOffChip(on: Boolean) {
    StatusChip(str(if (on) R.string.p_on else R.string.p_off), if (on) AppTheme.colors.success else AppTheme.colors.secondaryLabel)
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
    ListCard {
        OpenRow(
            icon = OkIcons.Plus,
            hue = HueBlue,
            title = str(R.string.p_new_apps),
            subtitle = protection?.let { newAppsName(it) } ?: checking,
            onClick = { actions.openPart(ProtectionPart.NewApps) },
        )
        RuleDivider()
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
        OpenRow(
            icon = OkIcons.Siren,
            hue = HueCoral,
            title = str(R.string.find_tell_me_when),
            subtitle = alerts?.let { str(R.string.px_x_of_x_alerts_on, alertsOn(it), ALERT_COUNT) } ?: checking,
            onClick = actions.openAlerts,
        )
        RuleDivider()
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
private fun installsWords(guard: InstallGuard): String = when {
    !guard.enabled -> str(R.string.px_anything_goes)
    guard.allowlist -> str(R.string.px_only_x_picked, guard.packages.size)
    else -> str(R.string.px_all_but_the_ones_you_pick)
}
