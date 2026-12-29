package com.shahaabapps.watchdog.feature.overview

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.TourScene
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.childlocks.ChildLocksViewModel
import com.shahaabapps.watchdog.feature.focus.FocusCard
import com.shahaabapps.watchdog.feature.focus.FocusViewModel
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
    val protectionVm: ProtectionViewModel = hiltViewModel()
    val protection by protectionVm.settings.collectAsStateWithLifecycle()
    val protectionAlerts by protectionVm.alerts.collectAsStateWithLifecycle()
    var showFocusSheet by remember { mutableStateOf(false) }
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
    // The guides open the protection sheet for its steps.
    TourScene("home.protection") { showProtectionSheet = it }
    // Until this child's data arrives, the name from the family list.
    val childName = state.childName.ifBlank { children.firstOrNull { it.id == selectedChildId }?.name.orEmpty() }

    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.colors.groupedBackground)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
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
            DashSection(str(R.string.p_focus_times), modifier = Modifier.tourTarget("home.focusCard")) {
                FocusCard(settings = focus, onEdit = { showFocusSheet = true }, zones = focusZones, childName = childName)
            }
            DashSection(str(R.string.p_protection), modifier = Modifier.tourTarget("home.protection")) {
                ProtectionCard(
                    blocked = protection?.uninstallBlocked,
                    adminActive = state.permissions?.adminActive,
                    childName = childName,
                    onClick = { showProtectionSheet = true },
                )
            }
        }
        // Restrictions the child added in Shield (only a parent removes them).
        val added = phoneLocks.orEmpty()
        if (added.isNotEmpty()) PhoneLocksSection(added, onOpenChildLocks)
        Text(
            str(R.string.p_limits_hours_and_screenshots_for),
            style = OkType.small,
            color = AppTheme.colors.secondaryLabel,
            modifier = Modifier.padding(horizontal = Spacing.lg),
        )
    }

    if (showProtectionSheet) {
        ProtectionEditorSheet(
            initial = protection,
            initialAlerts = protectionAlerts,
            onClose = { showProtectionSheet = false },
            onOpenInstallGuard = onOpenInstallGuard,
            onSave = { uninstallBlocked, blockNewApps, newAppsBlocked, lockSettings, multiWindowBlock, newPin, alerts ->
                protectionVm.save(uninstallBlocked, blockNewApps, lockSettings, multiWindowBlock, newPin, alerts, newAppsBlocked)
                showProtectionSheet = false
            },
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
    if (showFocusSheet) {
        FocusSheet(focusVm, focus, focusZones, childName, onDismiss = { showFocusSheet = false })
    }
}
