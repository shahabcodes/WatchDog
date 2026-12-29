package com.shahaabapps.shield.feature.rules

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.shield.R
import com.shahaabapps.shield.feature.kid.MyAppsState
import com.shahaabapps.shield.feature.kid.MyAppsViewModel

/**
 * Every rule the parent set in Watch Dog, laid out like Watch Dog's own controls,
 * but read-only: switches are locked and choices only show a tick.
 */
@Composable
fun RulesScreen(
    onBack: () -> Unit,
    viewModel: RulesViewModel = hiltViewModel(),
    appsViewModel: MyAppsViewModel = hiltViewModel(),
    locksViewModel: PhoneLocksViewModel = hiltViewModel(),
) {
    var adding by rememberSaveable { mutableStateOf(false) }
    if (adding) {
        AddRestrictionScreen(onBack = { adding = false }, viewModel = locksViewModel)
        return
    }
    BackHandler(onBack = onBack)
    val s by viewModel.state.collectAsStateWithLifecycle()
    val apps by appsViewModel.state.collectAsStateWithLifecycle()
    val locks by locksViewModel.state.collectAsStateWithLifecycle()
    RulesContent(s, apps, onBack, locks = locks, onAdd = { adding = true })
}

/** The Rules screen for a given state (no view models), so it can be previewed. */
@Composable
fun RulesContent(
    s: RulesState,
    apps: MyAppsState,
    onBack: () -> Unit,
    locks: PhoneLocksState = PhoneLocksState(),
    onAdd: () -> Unit = {},
) {
    fun label(pkg: String) = s.appLabels[pkg] ?: pkg

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.colors.groupedBackground)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding(),
    ) {
        GuardianHeader(title = str(R.string.kx_rules), onBack = onBack)
        Column(
            modifier = Modifier.padding(horizontal = Spacing.lg).padding(bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.xs),
            ) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = AppTheme.colors.secondaryLabel, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(Spacing.sm))
                Text(
                    str(R.string.kx_these_are_the_rules),
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppTheme.colors.secondaryLabel,
                )
            }
            if (s.phones > 1) {
                Note(
                    if (s.phones == 2) str(R.string.kx_shared_with_your_other_phone)
                    else str(R.string.kx_shared_with_your_other_x_phones, s.phones - 1),
                )
            }

            // ---- Added here (the child can add, never remove) --------------------
            AddedOnPhoneSection(locks, onAdd)

            // ---- Focus times ------------------------------------------------------
            Section(str(R.string.kx_focus_times))
            Loaded(s.focus) { focus ->
                CupertinoCard {
                    FocusRow(str(R.string.k_bedtime), Icons.Filled.Bedtime, focus.bedtime, ::label, divider = true)
                    FocusRow(str(R.string.k_school), Icons.Filled.School, focus.school, ::label, divider = false)
                }
            }
            s.timeZone?.takeIf { it.isNotBlank() }?.let { zone ->
                Note(str(R.string.kx_times_follow_x, zone.replace('_', ' ')))
            }

            // ---- Apps ------------------------------------------------------------
            Section(str(R.string.kx_blocked_apps))
            // Not loaded yet is not "none": an empty note only once the lists are in.
            AppList(apps.blocked.takeUnless { apps.loading }, str(R.string.kx_no_apps_are_blocked))
            Section(str(R.string.k_has_limits))
            AppList(apps.restricted.takeUnless { apps.loading }, str(R.string.k_no_apps_have_a_time_limit_or_set))
            Section(str(R.string.kx_supervised_apps))
            AppList(apps.supervised.takeUnless { apps.loading }, str(R.string.kx_no_apps_are_supervised))
            if (apps.supervised.isNotEmpty()) {
                Note(str(R.string.kx_these_work_but_your_parent_sees))
            }

            // ---- New apps ----------------------------------------------------------
            Section(str(R.string.kx_new_apps))
            Loaded(s.protection) { NewAppsCard(it) }

            // ---- Pop-up and split screen ------------------------------------------
            Section(str(R.string.kx_popup_and_split_screen_view))
            Loaded(s.protection) { MultiWindowCard(it.multiWindowBlock) }

            // ---- Protection ----------------------------------------------------------
            Section(str(R.string.kx_protection))
            Loaded(s.protection) { ProtectionCard(it) }

            // ---- App installs ----------------------------------------------------------
            Section(str(R.string.kx_app_installs))
            Loaded(s.installGuard) { InstallGuardSections(it, s) }

            // ---- Places ----------------------------------------------------------------
            Section(str(R.string.kx_places))
            Loaded(s.places) { PlacesList(it) }

            // ---- Location ----------------------------------------------------------------
            Section(str(R.string.kx_location_accuracy))
            Loaded(s.tracking) { TrackingCard(it) }

            // ---- Alerts ------------------------------------------------------------------
            Section(str(R.string.kx_alerts_your_parent_gets))
            Loaded(s.alerts) { AlertsCard(it) }
        }
    }
}
