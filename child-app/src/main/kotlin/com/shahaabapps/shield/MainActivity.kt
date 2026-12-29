package com.shahaabapps.shield

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.ui.components.CelebrationHost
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

    // The pairing screen is always cream; everything else follows Shield's theme.
    // Home's night sky at Bedtime is dark even in the light theme.
    SystemBarIcons(lightBackground = state is ChildAppState.Pairing || (!isAppDark && !KidBars.nightHome))

    when (val current = state) {
        // "Setting up Shield…" only before this phone was ever set up; after that a
        // plain "Loading…", so a normal launch doesn't look like a reset.
        ChildAppState.Loading -> LoadingScreen(firstRun = !ShieldLaunches.wasSetUp(LocalContext.current))
        is ChildAppState.Error -> ErrorScreen(message = current.message, onRetry = viewModel::retry)
        is ChildAppState.NeedsProfile -> ProfileSetupScreen(onSaved = { /* state reacts automatically */ })
        is ChildAppState.Pairing -> LighthouseType { PairingScreen(child = current.child) }
        is ChildAppState.Protected -> {
            val context = LocalContext.current
            LaunchedEffect(Unit) { ShieldLaunches.markSetUp(context) }
            LighthouseType { KidShell(child = current.child) }
        }
    }
    // A parent who redeemed a pairing code waits for approval on this phone
    // (first pairing, or a co-parent joining a supervised phone).
    if (state is ChildAppState.Pairing || state is ChildAppState.Protected) {
        ParentRequestPrompt()
    }
}
