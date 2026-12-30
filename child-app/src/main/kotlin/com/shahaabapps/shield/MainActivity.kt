package com.shahaabapps.shield

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.ui.components.CelebrationHost
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.text.AppText
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.LighthouseType
import com.shahaabapps.shield.enforcement.GrantPass
import com.shahaabapps.shield.feature.kid.KidBars
import com.shahaabapps.shield.feature.kid.KidShell
import com.shahaabapps.shield.feature.pairing.PairingScreen
import com.shahaabapps.shield.feature.pairing.ParentRequestPrompt
import com.shahaabapps.shield.feature.profile.ProfileSetupScreen
import com.shahaabapps.shield.ui.ChildAppState
import com.shahaabapps.shield.ui.ChildAppViewModel
import com.shahaabapps.shield.ui.ErrorScreen
import com.shahaabapps.shield.ui.LoadingScreen
import com.shahaabapps.shield.ui.ShieldLaunches
import com.shahaabapps.shield.ui.ShieldSurfaces
import com.shahaabapps.shield.ui.SystemBarIcons
import com.shahaabapps.shield.ui.ThemeViewModel
import com.shahaabapps.shield.ui.isAppDark
import com.shahaabapps.shield.ui.stillPages
import com.shahaabapps.shield.ui.swapPages
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    // The language chosen in Settings, and its reading direction, for every screen.
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppText.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        handlePermissionIntent(intent)
        setContent {
            val themeViewModel: ThemeViewModel = hiltViewModel()
            val themeMode by themeViewModel.themeMode.collectAsStateWithLifecycle()
            val accentPalette by themeViewModel.accentPalette.collectAsStateWithLifecycle()

            AppTheme(themeMode = themeMode, accentPalette = accentPalette) {
                ShieldSurfaces {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background,
                    ) {
                        CelebrationHost {
                            ChildAppRoot()
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handlePermissionIntent(intent)
    }

    /** A "fix a permission" push was tapped — open the exact settings screen for it. */
    private fun handlePermissionIntent(intent: Intent?) {
        val permission = intent?.getStringExtra(PermissionNavigator.EXTRA_PERMISSION) ?: return
        // Not before the person has read and agreed to what that permission collects:
        // Shield's setup list, which is now in front, asks first.
        val disclosure = Disclosures.kindFor(permission)
        if (disclosure != null && !Disclosures.agreed(this, disclosure)) return
        // "Lock Shield's settings" would bounce the page that grants it.
        GrantPass.open(this, permission)
        runCatching { startActivity(PermissionNavigator.intentFor(this, permission)) }
        Toast.makeText(this, str(R.string.k_please_turn_on_x, PermissionNavigator.label(permission)), Toast.LENGTH_LONG).show()
    }
}

@Composable
private fun ChildAppRoot(
    viewModel: ChildAppViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // "Welcome back" has a way back to "Who is this phone for?": the same form, shown again.
    var whoAgain by rememberSaveable { mutableStateOf(false) }
    val pairing = state as? ChildAppState.Pairing
    // A phone that was here before has no name yet.
    val welcomeBack = pairing != null && pairing.child.profile.name.isBlank()

    // The first pairing page is blue sky at the top (white icons) over a card in the page's colour;
    // "Welcome back" and the form follow the theme, as everything else does. Home's night sky at
    // Bedtime is dark even in the light theme.
    val onSky = pairing != null && !welcomeBack
    val lightPage = !isAppDark && !KidBars.nightHome
    SystemBarIcons(lightBackground = lightPage && !onSky, lightNavigation = lightPage)

    val still = rememberReducedMotion()
    AnimatedContent(
        targetState = state,
        // Paired: the pairing page fades and shrinks a touch, then Home is there. Every other change is at once.
        transitionSpec = {
            val paired = initialState is ChildAppState.Pairing && targetState is ChildAppState.Protected
            if (paired && !still) swapPages() else stillPages()
        },
        // The same kind of page stays the same page while what it shows changes.
        contentKey = { it::class },
        label = "childApp",
    ) { current ->
        when (current) {
            // "Setting up Shield…" only before this phone was ever set up; after that a
            // plain "Loading…", so a normal launch doesn't look like a reset.
            ChildAppState.Loading -> LoadingScreen(firstRun = !ShieldLaunches.wasSetUp(LocalContext.current))
            is ChildAppState.Error -> ErrorScreen(message = current.message, onRetry = viewModel::retry)
            is ChildAppState.NeedsProfile -> ProfileSetupScreen(onSaved = { /* state reacts automatically */ })
            is ChildAppState.Pairing -> when {
                // Saving a name there goes on to the first pairing page; "This phone was here before" comes back here.
                current.child.profile.name.isBlank() && whoAgain -> ProfileSetupScreen(onSaved = { whoAgain = false })
                else -> LighthouseType { PairingScreen(child = current.child, onBack = { whoAgain = true }) }
            }
            is ChildAppState.Protected -> {
                val context = LocalContext.current
                LaunchedEffect(Unit) { ShieldLaunches.markSetUp(context) }
                LighthouseType { KidShell(child = current.child) }
            }
        }
    }
    // A parent who redeemed a pairing code waits for approval on this phone
    // (first pairing, or a co-parent joining a supervised phone).
    if (state is ChildAppState.Pairing || state is ChildAppState.Protected) {
        ParentRequestPrompt()
    }
}
