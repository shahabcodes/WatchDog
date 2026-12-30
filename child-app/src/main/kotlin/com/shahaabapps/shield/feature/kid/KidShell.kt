package com.shahaabapps.shield.feature.kid

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.model.ChildAccount
import com.shahaabapps.core.ui.components.OkToastHost
import com.shahaabapps.core.ui.components.OkToasts
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.R
import com.shahaabapps.shield.feature.ask.AskSaid
import com.shahaabapps.shield.feature.ask.AskViewModel
import com.shahaabapps.shield.feature.rules.AddRestrictionScreen
import com.shahaabapps.shield.feature.rules.RulesScreen
import com.shahaabapps.shield.feature.settings.KidTextScope
import com.shahaabapps.shield.feature.settings.SettingsScreen
import com.shahaabapps.shield.feature.status.ProtectedViewModel
import com.shahaabapps.shield.ui.popPage
import com.shahaabapps.shield.ui.pushPage
import com.shahaabapps.shield.ui.stillPages
import com.shahaabapps.shield.ui.swapPages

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

/** What is in front: the tabs, or one of the pages a tab opens over itself. */
private enum class KidPage { TABS, SETTINGS, SETUP, RULES, OWN_RULE, PICTURE }

/** A page opened over the tabs is drawn above them while the two change places. */
private const val PAGE_OVER = 1f
private const val PAGE_UNDER = 0f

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
    LaunchedEffect(child.childId, child.profile.character, child.profile.colour) {
        // A character that was not picked on this phone: say so once, in the kids' own short note.
        if (pictureVm.stored(child.childId, child.profile)) OkToasts.show(str(R.string.kr_you_have_a_new_picture))
    }
    NewPhotoNote(child.childId)

    // Kept above Settings / Rules / Setup so closing them returns to the tab they were opened from.
    var tab by rememberSaveable { mutableStateOf(KidTab.HOME) }
    var page by remember { mutableStateOf(KidPage.TABS) }

    val kidVm: KidViewModel = hiltViewModel()
    val state by kidVm.uiState.collectAsStateWithLifecycle()
    val onTabs = page == KidPage.TABS
    val rest = restNow(state.focus, liftedUntilMillis = state.restLiftedUntilMillis)
    val nightHome = onTabs && tab == KidTab.HOME && rest?.kind == RestKind.BEDTIME
    DisposableEffect(nightHome) {
        KidBars.nightHome = nightHome
        onDispose { KidBars.nightHome = false }
    }

    val still = rememberReducedMotion()
    Box(Modifier.fillMaxSize()) {
        // A page opened from a tab slides in over it, and slides away again on the way back.
        AnimatedContent(
            targetState = page,
            transitionSpec = {
                when {
                    still -> stillPages()
                    targetState == KidPage.TABS -> popPage(PAGE_UNDER)
                    else -> pushPage(PAGE_OVER)
                }
            },
            label = "kidPage",
        ) { shown ->
            // Each page is whole to its edges, so the one on top hides the one under it.
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                KidPageBody(shown, child, state, tab, onTab = { tab = it }, onPage = { page = it })
            }
        }
        // A parent just gave time: say so once, over whatever page is open.
        GiftHost(child, state.apps)
        AskNotes()
        // Short notes ("Sent to your parents"), above the Menu button.
        OkToastHost(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = NOTE_ABOVE_MENU))
    }
}

@Composable
private fun KidPageBody(
    page: KidPage,
    child: ChildAccount,
    state: KidUiState,
    tab: KidTab,
    onTab: (KidTab) -> Unit,
    onPage: (KidPage) -> Unit,
) {
    val back = { onPage(KidPage.TABS) }
    when (page) {
        KidPage.SETTINGS -> {
            // System Back returns to Me (it used to close Shield).
            BackHandler(onBack = back)
            SettingsScreen(onBack = back)
        }
        KidPage.SETUP -> KidSetupPage(onBack = back)
        KidPage.RULES -> RulesScreen(onBack = back)
        KidPage.OWN_RULE -> {
            // The same page "All my rules" opens for a rule of the child's own.
            BackHandler(onBack = back)
            AddRestrictionScreen(onBack = back)
        }
        KidPage.PICTURE -> KidPicturePage(child, onBack = back)
        KidPage.TABS -> KidTabs(
            child = child,
            state = state,
            tab = tab,
            onTab = onTab,
            open = KidOpens(
                settings = { onPage(KidPage.SETTINGS) },
                rules = { onPage(KidPage.RULES) },
                setup = { onPage(KidPage.SETUP) },
                ownRule = { onPage(KidPage.OWN_RULE) },
                picture = { onPage(KidPage.PICTURE) },
            ),
        )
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
    val still = rememberReducedMotion()
    Box(modifier = Modifier.fillMaxSize().background(BG)) {
        CompositionLocalProvider(LocalKidMenuInset provides KID_MENU_INSET) {
            // The old tab fades and shrinks a touch, then the new one is there.
            AnimatedContent(
                targetState = tab,
                transitionSpec = { if (still) stillPages() else swapPages() },
                modifier = Modifier.fillMaxSize(),
                label = "kidTab",
            ) { shown ->
                when (shown) {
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

/** Says "You have a new picture" when a parent put another photo in place of the one this phone showed last. */
@Composable
private fun NewPhotoNote(childId: String, photoVm: KidPhotoViewModel = hiltViewModel()) {
    val context = LocalContext.current
    // The mark is set when a page that draws the photo reads it: nothing more is read for this.
    val mark by photoVm.mark.collectAsStateWithLifecycle()
    LaunchedEffect(childId, mark) {
        val now = mark ?: return@LaunchedEffect
        if (KidPicture.photoChanged(context, childId, now)) OkToasts.show(str(R.string.kr_you_have_a_new_picture))
    }
}

/** How far above the bottom of the screen a short note sits, clear of the Menu button. */
private val NOTE_ABOVE_MENU = 92.dp

/** Says what became of an ask just sent or cancelled, on whichever page it was sent from. */
@Composable
private fun AskNotes(askVm: AskViewModel = hiltViewModel()) {
    val notes = mapOf(
        AskSaid.SENT to str(R.string.kv_sent_to_your_parents),
        AskSaid.CANCELLED to str(R.string.ky_ask_cancelled),
        AskSaid.FAILED to str(R.string.ky_that_didnt_go_through),
    )
    LaunchedEffect(askVm) { askVm.said.collect { OkToasts.show(notes.getValue(it)) } }
}
