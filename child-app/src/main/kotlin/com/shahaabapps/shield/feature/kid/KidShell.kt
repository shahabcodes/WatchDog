package com.shahaabapps.shield.feature.kid

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.model.ChildAccount
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.R
import com.shahaabapps.shield.feature.ask.AskViewModel
import com.shahaabapps.shield.feature.rules.AddRestrictionScreen
import com.shahaabapps.shield.feature.rules.RulesScreen
import com.shahaabapps.shield.feature.settings.KidTextScope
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

/**
 * Whether Home is showing its night sky in the light theme: the status bar icons turn
 * white over it (MainActivity reads this; it changes nothing else).
 */
object KidBars {
    var nightHome by mutableStateOf(false)
        internal set
}

@Composable
fun KidShell(
    child: ChildAccount,
    viewModel: ProtectedViewModel = hiltViewModel(),
) {
    // "Text size" in Settings applies to every page under the Menu.
    KidTextScope { KidPages(child, viewModel) }
}

@Composable
private fun KidPages(child: ChildAccount, viewModel: ProtectedViewModel) {
    LaunchedEffect(child.childId) { viewModel.reportState() }
    // A permission just turned on or off here: tell the parent now, not at the
    // next 2-minute report (Watch Dog kept saying it was off).
    val setupNow = rememberSetupStatus()
    LaunchedEffect(setupNow.missing) { viewModel.reportState() }
    // The character and colour stored with the child (their own, or a parent's choice in Okiddo): this
    // phone keeps a copy, so a closed app's page and a ring draw the same face.
    val pictureVm: KidPictureViewModel = hiltViewModel()
    LaunchedEffect(child.childId, child.profile.character, child.profile.colour) { pictureVm.stored(child.childId, child.profile) }

    // Kept above Settings / Rules / Setup so closing them returns to the tab they were opened from.
    var tab by rememberSaveable { mutableStateOf(KidTab.HOME) }
    var showSettings by remember { mutableStateOf(false) }
    var showRules by remember { mutableStateOf(false) }
    var showSetup by remember { mutableStateOf(false) }
    var showOwnRule by remember { mutableStateOf(false) }
    var showPicture by remember { mutableStateOf(false) }

    val kidVm: KidViewModel = hiltViewModel()
    val state by kidVm.uiState.collectAsStateWithLifecycle()
    val onTabs = !(showSettings || showSetup || showRules || showOwnRule || showPicture)
    val rest = restNow(state.focus, liftedUntilMillis = state.restLiftedUntilMillis)
    val nightHome = onTabs && tab == KidTab.HOME && rest?.kind == RestKind.BEDTIME
    DisposableEffect(nightHome) {
        KidBars.nightHome = nightHome
        onDispose { KidBars.nightHome = false }
    }

    Box(Modifier.fillMaxSize()) {
        when {
            showSettings -> {
                // System Back returns to Me (it used to close Shield).
                BackHandler { showSettings = false }
                SettingsScreen(onBack = { showSettings = false })
            }
            showSetup -> KidSetupPage(onBack = { showSetup = false })
            showRules -> RulesScreen(onBack = { showRules = false })
            showOwnRule -> {
                // The same page "All my rules" opens for a rule of the child's own.
                BackHandler { showOwnRule = false }
                AddRestrictionScreen(onBack = { showOwnRule = false })
            }
            showPicture -> KidPicturePage(child, onBack = { showPicture = false })
            else -> KidTabs(
                child = child,
                state = state,
                tab = tab,
                onTab = { tab = it },
                open = KidOpens(
                    settings = { showSettings = true },
                    rules = { showRules = true },
                    setup = { showSetup = true },
                    ownRule = { showOwnRule = true },
                    picture = { showPicture = true },
                ),
            )
        }
        // A parent just gave time: say so once, over whatever page is open.
        GiftHost(child, state.apps)
    }
}

/** The pages a tab can open on top of itself. */
private class KidOpens(
    val settings: () -> Unit,
    val rules: () -> Unit,
    val setup: () -> Unit,
    val ownRule: () -> Unit,
    val picture: () -> Unit,
)

@Composable
private fun KidTabs(child: ChildAccount, state: KidUiState, tab: KidTab, onTab: (KidTab) -> Unit, open: KidOpens) {
    // Back from another tab returns to Home instead of closing Shield.
    BackHandler(enabled = tab != KidTab.HOME) { onTab(KidTab.HOME) }
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    // Back closes the menu first.
    BackHandler(enabled = menuOpen) { menuOpen = false }
    Box(modifier = Modifier.fillMaxSize().background(BG)) {
        CompositionLocalProvider(LocalKidMenuInset provides KID_MENU_INSET) {
            when (tab) {
                KidTab.HOME -> KidHome(
                    child = child,
                    state = state,
                    onSeeApps = { onTab(KidTab.APPS) },
                    onRules = open.rules,
                    onFinishSetup = open.setup,
                    onPicture = open.picture,
                )
                KidTab.TIME -> KidTime(state = state)
                KidTab.APPS -> KidMyApps(today = state.apps, onRules = open.rules, onOwnRule = open.ownRule)
                KidTab.ME -> KidMe(
                    child = child,
                    onSettings = open.settings,
                    onRules = open.rules,
                    onSetup = open.setup,
                    onPicture = open.picture,
                )
            }
        }
        KidMenu(
            open = menuOpen,
            entries = KidTab.entries.map { t ->
                KidMenuEntry(t.label, t.line, t.icon, selected = t == tab, hue = t.hue) { onTab(t); menuOpen = false }
            },
            onToggle = { menuOpen = !menuOpen },
            // Home's sheet is white to the bottom; the other pages are the page colour.
            fade = if (tab == KidTab.HOME) kidColors.card else BG,
        )
    }
}

/** Shows "More time arrives" when an ask is newly answered yes and still gives something. */
@Composable
private fun GiftHost(child: ChildAccount, apps: List<KidApp>) {
    val askVm: AskViewModel = hiltViewModel()
    val grant by askVm.granted.collectAsStateWithLifecycle()
    val gift = grant ?: return
    if (!giftStillOn(gift, System.currentTimeMillis())) {
        LaunchedEffect(gift.id) { askVm.grantShown() }
        return
    }
    val context = LocalContext.current
    val photo by hiltViewModel<KidPhotoViewModel>().photo.collectAsStateWithLifecycle()
    val look = KidLook(child.childId, remember(gift.id, child.profile.character) { KidPicture.character(context, child) }, photo)
    val app = apps.firstOrNull { it.packageName == gift.appPackage && gift.appPackage.isNotBlank() }
    KidGift(gift, look, app, onDone = askVm::grantShown)
}
