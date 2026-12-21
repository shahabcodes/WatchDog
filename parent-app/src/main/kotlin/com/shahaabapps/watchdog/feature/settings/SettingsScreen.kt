package com.shahaabapps.watchdog.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.ui.components.AboutSection
import com.shahaabapps.core.ui.components.AppDialog
import com.shahaabapps.core.ui.components.ConfirmDialog
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.CupertinoListRow
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.components.SectionHeader
import com.shahaabapps.core.ui.components.ThemeSettingsSection
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.feature.guide.FeatureGuides
import com.shahaabapps.watchdog.feature.guide.ShowMeHowButton
import com.shahaabapps.watchdog.ui.AnimationCredits
import com.shahaabapps.watchdog.util.MapStyle

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenSecurity: () -> Unit = {},
    onOpenChangePassword: () -> Unit = {},
    onOpenDeleteAccount: () -> Unit = {},
    onOpenDiagnostics: () -> Unit = {},
    onOpenGuide: () -> Unit = {},
    onReadGuide: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val mode by viewModel.themeMode.collectAsStateWithLifecycle()
    val palette by viewModel.accentPalette.collectAsStateWithLifecycle()
    val mapStyle by viewModel.mapStyle.collectAsStateWithLifecycle()
    val resetMessage by viewModel.resetMessage.collectAsStateWithLifecycle()
    val sendingReset by viewModel.sendingReset.collectAsStateWithLifecycle()
    var confirmReset by remember { mutableStateOf(false) }
    var confirmSignOut by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(AppTheme.colors.groupedBackground)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            GuardianHeader(title = "Settings", onBack = onBack) { ShowMeHowButton(FeatureGuides.SETTINGS) }

            ThemeSettingsSection(
                mode = mode,
                palette = palette,
                onModeChange = viewModel::setThemeMode,
                onPaletteChange = viewModel::setAccentPalette,
                modifier = Modifier.padding(horizontal = Spacing.lg).tourTarget("settings.appearance"),
            )

            SettingsGroup("Map style", Modifier.tourTarget("settings.mapStyle")) {
                MapStyleRows(selected = mapStyle, onSelect = viewModel::setMapStyle)
            }

            SettingsGroup("Account") {
                if (viewModel.email != null) {
                    CupertinoListRow(
                        title = "Two-factor authentication",
                        subtitle = "Protect sign-in with an authenticator app",
                        leadingIcon = Icons.Filled.Shield,
                        onClick = onOpenSecurity,
                        modifier = Modifier.tourTarget("settings.twoFactor"),
                    )
                    CupertinoListRow(
                        title = "Change password",
                        subtitle = "You know your current one and want a new one",
                        leadingIcon = Icons.Filled.Key,
                        onClick = onOpenChangePassword,
                        modifier = Modifier.tourTarget("settings.password"),
                    )
                    CupertinoListRow(
                        title = if (sendingReset) "Sending reset link…" else "Reset password",
                        subtitle = "Forgot it? We'll email a link to ${viewModel.email}",
                        leadingIcon = Icons.Filled.LockReset,
                        onClick = { if (!sendingReset) confirmReset = true },
                        modifier = Modifier.tourTarget("settings.reset"),
                    )
                    CupertinoListRow(
                        title = "Delete account",
                        subtitle = "Remove your account and everything kept for it",
                        leadingIcon = Icons.Filled.DeleteForever,
                        onClick = onOpenDeleteAccount,
                    )
                }
                CupertinoListRow(
                    title = "Sign out",
                    leadingIcon = Icons.Filled.Logout,
                    showDivider = false,
                    // Asks first: one stray tap signed out straight away.
                    onClick = { confirmSignOut = true },
                    modifier = Modifier.tourTarget("settings.signout"),
                )
            }

            SettingsGroup("Help") {
                // The walk-through first; the chapter guide stays as the reference.
                CupertinoListRow(
                    title = "Walk-through",
                    subtitle = "Every control on the real screens, one at a time",
                    leadingIcon = Icons.Filled.TouchApp,
                    onClick = onOpenGuide,
                    modifier = Modifier.tourTarget("settings.guide"),
                )
                CupertinoListRow(
                    title = "App guide",
                    subtitle = "Every screen, explained in short chapters",
                    leadingIcon = Icons.AutoMirrored.Filled.MenuBook,
                    onClick = onReadGuide,
                    modifier = Modifier.tourTarget("settings.readGuide"),
                )
                CupertinoListRow(
                    title = "Diagnostics",
                    subtitle = "Crash & bug reports to help fix issues",
                    leadingIcon = Icons.Filled.BugReport,
                    showDivider = false,
                    onClick = onOpenDiagnostics,
                    modifier = Modifier.tourTarget("settings.diagnostics"),
                )
            }

            AboutSection(
                appName = "Watch Dog",
                tagline = "Parental controls for your family.",
                modifier = Modifier.padding(horizontal = Spacing.lg).tourTarget("settings.about"),
                credits = { AnimationCredits() },
            )
        }
        // A solid strip behind the clock and icons, so rows don't scroll under them.
        Box(
            Modifier
                .fillMaxWidth()
                .windowInsetsTopHeight(WindowInsets.statusBars)
                .background(AppTheme.colors.groupedBackground),
        )
    }

    if (confirmSignOut) {
        ConfirmDialog(
            title = "Sign out?",
            message = "This phone stops getting alerts until you sign in again.",
            confirmText = "Sign out",
            onConfirm = { confirmSignOut = false; viewModel.signOut() },
            onDismiss = { confirmSignOut = false },
        )
    }

    if (confirmReset) {
        ConfirmDialog(
            title = "Reset password?",
            message = "We'll email a password reset link to ${viewModel.email}.",
            confirmText = "Send link",
            onConfirm = { confirmReset = false; viewModel.sendPasswordReset() },
            onDismiss = { confirmReset = false },
        )
    }

    resetMessage?.let { message ->
        AppDialog(
            onDismiss = viewModel::clearResetMessage,
            title = "Password reset",
            icon = Icons.Filled.LockReset,
            dismissText = "OK",
        ) {
            Text(
                message,
                textAlign = TextAlign.Center,
                color = AppTheme.colors.secondaryLabel,
            )
        }
    }
}

/** One settings section: the shared header over a card, at the screen's margins. */
@Composable
private fun SettingsGroup(title: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier = Modifier.padding(horizontal = Spacing.lg).then(modifier)) {
        SectionHeader(text = title)
        CupertinoCard { content() }
    }
}

@Composable
private fun MapStyleRows(selected: MapStyle, onSelect: (MapStyle) -> Unit) {
    val styles = MapStyle.entries
    styles.forEachIndexed { index, style ->
        CupertinoListRow(
            title = style.label,
            subtitle = style.description,
            // One icon for all six looked like six copies of the same choice.
            leadingIcon = when (style) {
                MapStyle.THREE_D -> Icons.Filled.ViewInAr
                MapStyle.LIBERTY -> Icons.Filled.Map
                MapStyle.BRIGHT -> Icons.Filled.LightMode
                MapStyle.POSITRON -> Icons.Filled.Contrast
                MapStyle.DARK -> Icons.Filled.DarkMode
                MapStyle.AUTO -> Icons.Filled.BrightnessAuto
            },
            showDivider = index < styles.lastIndex,
            onClick = { onSelect(style) },
            trailing = {
                if (style == selected) {
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = "Selected",
                        tint = AppTheme.colors.accent,
                    )
                }
            },
        )
    }
}
