package com.shahaabapps.watchdog

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.common.Diag
import com.shahaabapps.core.ui.components.CODE_RING_ACCEPT_MS
import com.shahaabapps.core.ui.components.CODE_RING_WELCOME_MS
import com.shahaabapps.core.ui.components.CelebrationHost
import com.shahaabapps.core.ui.components.OkToasts
import com.shahaabapps.core.ui.components.RisingLetters
import com.shahaabapps.core.ui.components.RisingPage
import com.shahaabapps.core.ui.components.lingering
import com.shahaabapps.core.ui.text.AppText
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.watchdog.billing.PaywallScreen
import com.shahaabapps.watchdog.billing.PaywallViewModel
import com.shahaabapps.watchdog.feature.auth.AuthFlow
import com.shahaabapps.watchdog.feature.auth.BrandMark
import com.shahaabapps.watchdog.feature.auth.LocalCodeAccepted
import com.shahaabapps.watchdog.feature.auth.LocalSignedInAs
import com.shahaabapps.watchdog.feature.auth.PASSWORD_TICK_MS
import com.shahaabapps.watchdog.feature.auth.SignInCode
import com.shahaabapps.watchdog.feature.auth.authSky
import com.shahaabapps.watchdog.feature.dashboard.DashboardViewModel
import com.shahaabapps.watchdog.feature.guide.NavyStatusBar
import com.shahaabapps.watchdog.feature.profile.ProfileSetupScreen
import com.shahaabapps.watchdog.messaging.WatchdogMessagingService
import com.shahaabapps.watchdog.ui.AppLock
import com.shahaabapps.watchdog.ui.AppLockPage
import com.shahaabapps.watchdog.ui.LargeTextScope
import com.shahaabapps.watchdog.ui.ParentAppState
import com.shahaabapps.watchdog.ui.ParentAppViewModel
import com.shahaabapps.watchdog.ui.RequestDeepLink
import com.shahaabapps.watchdog.ui.ThemeViewModel
import com.shahaabapps.watchdog.ui.shell.ParentShell
import com.shahaabapps.watchdog.widget.WidgetRefreshWorker
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    // A pending request deep-link parsed from a notification tap / action button.
    // Read inside setContent (snapshot state) and cleared once handled.
    private val pendingDeepLink = mutableStateOf<RequestDeepLink?>(null)

    // The language chosen in Settings, and its reading direction, for every screen.
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppText.wrap(newBase))
    }

    // Phones stay upright: every screen is a tall column under a map hero with a
    // floating tab bar, and in landscape the hero and bar leave almost no room for
    // content. Tablets (and Android 16's large-screen rule) keep rotating.
    @SuppressLint("SourceLockedOrientationActivity")
    override fun onCreate(savedInstanceState: Bundle?) {
        if (resources.configuration.smallestScreenWidthDp < TABLET_MIN_WIDTH_DP) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        pendingDeepLink.value = parseDeepLink(intent)
        setContent {
            val themeViewModel: ThemeViewModel = hiltViewModel()
            val themeMode by themeViewModel.themeMode.collectAsStateWithLifecycle()
            val accentPalette by themeViewModel.accentPalette.collectAsStateWithLifecycle()

            AppTheme(themeMode = themeMode, accentPalette = accentPalette) {
                // Status and navigation bar icons follow Watch Dog's own Appearance
                // (resolved, so "System" tracks the phone), not the phone's theme.
                val dark = MaterialTheme.colorScheme.background.luminance() < HALF
                LaunchedEffect(dark) { applySystemBars(dark) }
                // With the lock on, the phone's list of open apps keeps no picture of the last page.
                val lockOn = AppLock.on
                LaunchedEffect(lockOn) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) setRecentsScreenshotEnabled(!lockOn)
                }
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    LargeTextScope {
                        CelebrationHost {
                            ParentAppRoot(
                                deepLink = pendingDeepLink.value,
                                onDeepLinkHandled = { pendingDeepLink.value = null },
                            )
                        }
                    }
                }
            }
        }
    }

    private fun applySystemBars(dark: Boolean) {
        val transparent = Color.TRANSPARENT
        enableEdgeToEdge(
            statusBarStyle = if (dark) SystemBarStyle.dark(transparent) else SystemBarStyle.light(transparent, transparent),
            navigationBarStyle = if (dark) {
                SystemBarStyle.dark(DARK_NAV_SCRIM)
            } else {
                SystemBarStyle.light(LIGHT_NAV_SCRIM, DARK_NAV_SCRIM)
            },
        )
    }

    override fun onStart() {
        // Before the page is drawn again, so a locked Okiddo shows nothing of itself first.
        AppLock.returned()
        super.onStart()
    }

    override fun onStop() {
        super.onStop()
        AppLock.left()
        // Leaving Watch Dog: bring the home-screen widgets up to date (or clear them
        // after a sign-out).
        WidgetRefreshWorker.refreshNow(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        parseDeepLink(intent)?.let { pendingDeepLink.value = it }
    }

    private fun parseDeepLink(intent: Intent?): RequestDeepLink? {
        intent ?: return null
        val childId = intent.getStringExtra(WatchdogMessagingService.EXTRA_CHILD_ID) ?: return null
        if (intent.getStringExtra(WatchdogMessagingService.EXTRA_ACTION) == WatchdogMessagingService.ACTION_OPEN_MAP) {
            // The map widget: that child on the Map tab.
            intent.removeExtra(WatchdogMessagingService.EXTRA_CHILD_ID)
            intent.removeExtra(WatchdogMessagingService.EXTRA_ACTION)
            return RequestDeepLink(childId = childId, requestId = "", action = WatchdogMessagingService.ACTION_OPEN_MAP)
        }
        if (intent.getStringExtra(WatchdogMessagingService.EXTRA_ACTION) == WatchdogMessagingService.ACTION_CHILD_LOCKS) {
            intent.removeExtra(WatchdogMessagingService.EXTRA_CHILD_ID)
            intent.removeExtra(WatchdogMessagingService.EXTRA_ACTION)
            return RequestDeepLink(childId = childId, requestId = "", action = WatchdogMessagingService.ACTION_CHILD_LOCKS)
        }
        if (intent.getStringExtra(WatchdogMessagingService.EXTRA_ACTION) == WatchdogMessagingService.ACTION_WEBSITES) {
            intent.removeExtra(WatchdogMessagingService.EXTRA_CHILD_ID)
            intent.removeExtra(WatchdogMessagingService.EXTRA_ACTION)
            return RequestDeepLink(childId = childId, requestId = "", action = WatchdogMessagingService.ACTION_WEBSITES)
        }
        if (intent.getStringExtra(WatchdogMessagingService.EXTRA_ACTION) == WatchdogMessagingService.ACTION_APP_RULES) {
            // Blocked-app alert (a content tap, so it already dismissed itself).
            val appPackage = intent.getStringExtra(WatchdogMessagingService.EXTRA_APP_PACKAGE)
            intent.removeExtra(WatchdogMessagingService.EXTRA_CHILD_ID)
            intent.removeExtra(WatchdogMessagingService.EXTRA_ACTION)
            intent.removeExtra(WatchdogMessagingService.EXTRA_APP_PACKAGE)
            return RequestDeepLink(
                childId = childId,
                requestId = "",
                action = WatchdogMessagingService.ACTION_APP_RULES,
                appPackage = appPackage,
            )
        }
        val requestId = intent.getStringExtra(WatchdogMessagingService.EXTRA_REQUEST_ID) ?: return null
        val action = intent.getStringExtra(WatchdogMessagingService.EXTRA_ACTION)
            ?: WatchdogMessagingService.ACTION_VIEW
        // Acted on — clear the status-bar notification. Action buttons (unlike a
        // content tap with setAutoCancel) never dismiss it on their own.
        runCatching {
            NotificationManagerCompat.from(this).cancel(requestId.hashCode())
        }
        // Don't re-fire this deep-link if the activity is recreated (rotation,
        // process restart) — consume the extras from the intent.
        intent.removeExtra(WatchdogMessagingService.EXTRA_CHILD_ID)
        intent.removeExtra(WatchdogMessagingService.EXTRA_REQUEST_ID)
        intent.removeExtra(WatchdogMessagingService.EXTRA_ACTION)
        return RequestDeepLink(childId = childId, requestId = requestId, action = action)
    }

    private companion object {
        const val HALF = 0.5f
        const val TABLET_MIN_WIDTH_DP = 600

        // The scrims androidx uses behind 3-button navigation (gesture navigation draws none).
        val LIGHT_NAV_SCRIM = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
        val DARK_NAV_SCRIM = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
    }
}

@Composable
private fun ParentAppRoot(
    deepLink: RequestDeepLink?,
    onDeepLinkHandled: () -> Unit,
    viewModel: ParentAppViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Leaving the tabs (sign-out, profile setup) rebuilds them all from the
    // Dashboard: logged, so a rebuild seen on a phone can be traced.
    val stateName = state::class.simpleName
    LaunchedEffect(stateName) {
        Diag.info("app", "state $stateName")
        // The sign-in page asks for the password: the lock does not ask again right after it.
        if (state == ParentAppState.SignedOut) AppLock.passed()
    }

    // Somebody signed in here, just now (not: the app opened signed in): Home greets them once.
    val greeting = remember { Greeting(state) }
    greeting.see(state)
    // Nobody signed in: the opening page plays through before Welcome, unless it is tapped. Signed in, nothing waits.
    val opening = remember { Opening() }
    val held = lingering(state, opening.left(), done = { opening.skipped }) { from, to ->
        from == ParentAppState.Loading && to == ParentAppState.SignedOut
    }
    // A password taken with no code to ask for keeps the sign-in page a moment, for the tick on its button.
    val ticked = lingering(held, PASSWORD_TICK_MS) { from, _ -> from == ParentAppState.SignedOut && SignInCode.passwordTaken }
    // A right sign-in code keeps its page until its petals have circled the mark and spiralled into it, and a
    // moment more for the welcome: the ring says when, and it is never longer than CODE_RING_ACCEPT_MS.
    val shown = lingering(ticked, CODE_RING_ACCEPT_MS, done = { SignInCode.ring.closed }, restMs = CODE_RING_WELCOME_MS) { from, _ ->
        from == ParentAppState.SignedOut && SignInCode.inFlight
    }
    // The welcome page that follows the opening page brings its sky down from the whole screen.
    val opened = remember { booleanArrayOf(false) }
    if (shown == ParentAppState.Loading) opened[0] = true
    val codeAccepted = ticked != ParentAppState.SignedOut
    AppPages(state, shown, codeAccepted, opening, opened[0]) { current, covered, onDrawn ->
        ReadyApp(current, covered, greeting, deepLink, onDeepLinkHandled, onDrawn, viewModel)
    }
}

/**
 * What is on screen for [shown], which lags [state] while a page dwells. After a sign-in the page that
 * did it stays until the app under it ([ready]) can draw itself, then the two change places: no empty
 * page in between. [ready] is told whether the signed-out pages still cover it, and says when it can draw.
 */
@Composable
private fun AppPages(
    state: ParentAppState,
    shown: ParentAppState,
    codeAccepted: Boolean,
    opening: Opening,
    opened: Boolean,
    ready: @Composable (ParentAppState.Ready, covered: Boolean, onDrawn: (Boolean) -> Unit) -> Unit,
) {
    var appDrawn by remember { mutableStateOf(false) }
    val push = state is ParentAppState.NeedsProfile
    val cover = rememberSignInCover(shown, ready = appDrawn || push)
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().underSignIn(cover, push)) {
            when (state) {
                is ParentAppState.NeedsProfile -> ProfileSetupScreen(onSaved = { /* state reacts automatically */ })
                // Its greeting waits until the page that signed in has gone.
                is ParentAppState.Ready -> ready(state, shown == ParentAppState.SignedOut || cover.on) { appDrawn = it }
                else -> LaunchedEffect(Unit) { appDrawn = false }
            }
        }
        when {
            shown == ParentAppState.Loading -> LoadingScreen(onSkip = { opening.skipped = true })
            shown == ParentAppState.SignedOut || cover.on -> Box(Modifier.fillMaxSize().signInLeaving(cover, push)) {
                CompositionLocalProvider(
                    LocalCodeAccepted provides codeAccepted,
                    LocalSignedInAs provides signedInAs(state),
                ) {
                    AuthFlow(opening = opened)
                }
            }
        }
    }
}

/**
 * The app of a parent whose account is set up: the tabs, or the subscribe page. [onDrawn] hears whether
 * it has something to draw yet. While [covered] by the page that signed in, its greeting waits.
 */
@Composable
private fun ReadyApp(
    current: ParentAppState.Ready,
    covered: Boolean,
    greeting: Greeting,
    deepLink: RequestDeepLink?,
    onDeepLinkHandled: () -> Unit,
    onDrawn: (Boolean) -> Unit,
    viewModel: ParentAppViewModel,
) {
    LaunchedEffect(current.profile.id) {
        viewModel.registerFcmToken(current.profile.id)
    }
    // No subscription (Play Store build only): the subscribe screen replaces the tabs.
    val paywall: PaywallViewModel = hiltViewModel()
    val locked by paywall.locked.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        paywall.refresh()
        onPauseOrDispose { }
    }
    if (locked) {
        LaunchedEffect(Unit) { onDrawn(true) }
        PaywallScreen(paywall)
        return
    }
    // The same family the tabs read: once it is here, Home has what it draws.
    val dashboard: DashboardViewModel = hiltViewModel()
    val family by dashboard.childrenOrNull.collectAsStateWithLifecycle()
    val loaded = family != null
    LaunchedEffect(loaded) { onDrawn(loaded) }
    // Said by the shell's own note bar, beside the Menu button.
    LaunchedEffect(covered) {
        if (!covered && greeting.take()) OkToasts.show(str(R.string.qh_welcome_back_x, firstName(current.profile.name)))
    }
    // Locked, the pages are gone from the screen, any sheet or picture over them too; unlocked, the same page is back.
    val pages = rememberSaveableStateHolder()
    if (AppLock.isLocked(current.profile.id)) {
        AppLockPage(onSignOut = viewModel::signOut)
    } else {
        pages.SaveableStateProvider("pages") {
            ParentShell(
                deepLink = deepLink,
                onDeepLinkHandled = onDeepLinkHandled,
            )
        }
    }
}

/** Whether Home owes a "Welcome back": only when the app went from signed out straight to an account that is set up. */
private class Greeting(private var last: ParentAppState) {
    private var owed = false

    fun see(now: ParentAppState) {
        if (now == last) return
        if (now is ParentAppState.Ready && last == ParentAppState.SignedOut) owed = true
        if (now == ParentAppState.SignedOut) owed = false
        last = now
    }

    /** True once for each sign-in. */
    fun take(): Boolean = owed.also { owed = false }
}

/** The first of a person's names. */
private fun firstName(name: String): String = name.trim().substringBefore(' ')

/** Who [state] says is signed in, for the signed-out page still up: null if nobody, empty if their name is not known. */
private fun signedInAs(state: ParentAppState): String? = when (state) {
    is ParentAppState.Ready -> firstName(state.profile.name)
    is ParentAppState.NeedsProfile -> ""
    else -> null
}

/** Opening: the sky, the white mark a little above the middle and the name under it. A tap on it moves on at once. */
@Composable
private fun LoadingScreen(onSkip: () -> Unit) {
    NavyStatusBar()
    // A tap cuts the opening short.
    BoxWithConstraints(
        Modifier.fillMaxSize().authSky(dark = AppTheme.colors.dark).pointerInput(Unit) { detectTapGestures { onSkip() } },
    ) {
        val middle = maxHeight / 2
        BrandMark(
            OPENING_MARK,
            Modifier.align(Alignment.TopCenter).padding(top = (middle - OPENING_MARK_ABOVE).coerceAtLeast(0.dp)),
            arriving = true,
        )
        // The name's letters rise in one by one once the mark has drawn itself.
        RisingPage(page = Unit) {
            RisingLetters(
                str(R.string.py_okiddo),
                style = LocalTextStyle.current.copy(
                    fontSize = 50.sp,
                    lineHeight = 54.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.06).em,
                ),
                color = androidx.compose.ui.graphics.Color.White,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = middle + OPENING_NAME_BELOW),
                startMs = NAME_WAIT_MS,
                stepMs = NAME_STEP_MS,
            )
        }
    }
}

private const val NAME_WAIT_MS = 1250
private const val NAME_STEP_MS = 70
private val OPENING_MARK = 210.dp
private val OPENING_MARK_ABOVE = 190.dp
private val OPENING_NAME_BELOW = 44.dp
