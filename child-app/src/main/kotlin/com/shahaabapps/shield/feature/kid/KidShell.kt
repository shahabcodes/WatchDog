package com.shahaabapps.shield.feature.kid

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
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
import com.shahaabapps.shield.feature.rules.AddRestrictionScreen
import com.shahaabapps.shield.feature.rules.RulesScreen
import com.shahaabapps.shield.feature.settings.SettingsScreen
import com.shahaabapps.shield.feature.status.ProtectedViewModel

// Kid tabs follow Shield's Appearance setting (light or dark), see KidColors.
private val BG: Color @Composable get() = kidColors.bg

// The words are read each time they are shown: the language can change while the app runs.
private enum class KidTab(
    @StringRes private val labelRes: Int,
    @StringRes private val lineRes: Int,
    val icon: ImageVector,
    val hue: KidHue = KidHues.Blue,
) {
    HOME(R.string.k_home, R.string.k_time_and_apps, OkIcons.Home),
    TIME(R.string.k_my_time, R.string.k_today_and_this_week, OkIcons.Clock),
    APPS(R.string.k_my_apps, R.string.k_open_and_closed, OkIcons.Grid, KidHues.Violet),
    ME(R.string.k_me, R.string.kz_my_picture_and_rules, OkIcons.User),
    ;

    val label: String get() = str(labelRes)
    val line: String get() = str(lineRes)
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
    var showOwnRule by remember { mutableStateOf(false) }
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
    if (showOwnRule) {
        // The same page "All my rules" opens for a rule of the child's own.
        BackHandler { showOwnRule = false }
        AddRestrictionScreen(onBack = { showOwnRule = false })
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
                KidTab.TIME -> KidTime(state = state, onRules = { showRules = true })
                KidTab.APPS -> KidMyApps(today = state.apps, onRules = { showRules = true }, onOwnRule = { showOwnRule = true })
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
                KidMenuEntry(t.label, t.line, t.icon, selected = t == tab, hue = t.hue) { tab = t; menuOpen = false }
            },
            onToggle = { menuOpen = !menuOpen },
            // Home's sheet is white to the bottom; the other pages are the page colour.
            fade = if (tab == KidTab.HOME) kidColors.card else BG,
        )
    }
}
