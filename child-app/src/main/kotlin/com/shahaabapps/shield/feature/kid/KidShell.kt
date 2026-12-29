package com.shahaabapps.shield.feature.kid

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.filled.Home
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.model.ChildAccount
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.R
import com.shahaabapps.shield.feature.rules.RulesScreen
import com.shahaabapps.shield.feature.settings.SettingsScreen
import com.shahaabapps.shield.feature.status.ProtectedViewModel

// Kid tabs follow Shield's Appearance setting (light or dark), see KidColors.
private val BG: Color @Composable get() = kidColors.bg

private enum class KidTab(val label: String, val line: String, val icon: ImageVector) {
    HOME(str(R.string.k_home), str(R.string.k_time_and_apps), OkIcons.Home),
    TIME(str(R.string.k_my_time), str(R.string.k_today_and_this_week), OkIcons.Clock),
    APPS(str(R.string.k_my_apps), str(R.string.k_open_and_closed), OkIcons.Grid),
    ME(str(R.string.k_me), str(R.string.k_my_rules_and_setup), OkIcons.User),
}

@Composable
fun KidShell(
    child: ChildAccount,
    viewModel: ProtectedViewModel = hiltViewModel(),
) {
    LaunchedEffect(child.childId) { viewModel.reportState() }
    // A permission just turned on or off here: tell the parent now, not at the
    // next 2-minute report (Watch Dog kept saying it was off).
    val setupNow = rememberSetupStatus()
    LaunchedEffect(setupNow.missing) { viewModel.reportState() }

    // Kept above Settings / Rules / Setup so closing them returns to the tab they were opened from.
    var tab by rememberSaveable { mutableStateOf(KidTab.HOME) }
    var showSettings by remember { mutableStateOf(false) }
    var showRules by remember { mutableStateOf(false) }
    var showSetup by remember { mutableStateOf(false) }
    if (showSettings) {
        // System Back returns to Me (it used to close Shield).
        BackHandler { showSettings = false }
        SettingsScreen(onBack = { showSettings = false })
        return
    }
    if (showSetup) {
        KidSetupPage(onBack = { showSetup = false })
        return
    }
    if (showRules) {
        RulesScreen(onBack = { showRules = false })
        return
    }

    // Back from another tab returns to Home instead of closing Shield.
    BackHandler(enabled = tab != KidTab.HOME) { tab = KidTab.HOME }
    val kidVm: KidViewModel = hiltViewModel()
    val state by kidVm.uiState.collectAsStateWithLifecycle()

    var menuOpen by rememberSaveable { mutableStateOf(false) }
    // Back closes the menu first.
    BackHandler(enabled = menuOpen) { menuOpen = false }
    Box(modifier = Modifier.fillMaxSize().background(BG)) {
        CompositionLocalProvider(LocalKidMenuInset provides KID_MENU_INSET) {
            when (tab) {
                KidTab.HOME -> KidHome(
                    child = child,
                    state = state,
                    onSeeApps = { tab = KidTab.APPS },
                    onRules = { showRules = true },
                    onFinishSetup = { showSetup = true },
                )
                KidTab.TIME -> KidTime(state = state)
                KidTab.APPS -> KidMyApps()
                KidTab.ME -> KidMe(
                    child = child,
                    onSettings = { showSettings = true },
                    onRules = { showRules = true },
                    onSetup = { showSetup = true },
                )
            }
        }
        KidMenu(
            open = menuOpen,
            entries = KidTab.entries.map { t ->
                KidMenuEntry(t.label, t.line, t.icon, selected = t == tab) { tab = t; menuOpen = false }
            },
            onToggle = { menuOpen = !menuOpen },
        )
    }
}
