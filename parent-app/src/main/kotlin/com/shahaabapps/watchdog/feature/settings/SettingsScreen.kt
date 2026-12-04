package com.shahaabapps.watchdog.feature.settings

import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.ui.components.AboutSection
import com.shahaabapps.core.ui.components.ConfirmDialog
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.CupertinoListRow
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.components.ThemeSettingsSection
import androidx.compose.foundation.background
import com.shahaabapps.core.ui.components.SectionHeader
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.util.MapStyle
import androidx.compose.ui.text.style.TextAlign
import com.shahaabapps.core.ui.components.AppDialog
import com.shahaabapps.watchdog.feature.guide.FeatureGuides
import com.shahaabapps.watchdog.feature.guide.ShowMeHowButton
import com.shahaabapps.watchdog.ui.AnimationCredits

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenSecurity: () -> Unit = {},
    onOpenChangePassword: () -> Unit = {},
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.colors.groupedBackground)
            .verticalScroll(rememberScrollState()),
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

        Column(modifier = Modifier.padding(horizontal = Spacing.lg).tourTarget("settings.mapStyle")) {
            SectionHeader(
                text = "Map style",
                modifier = Modifier.padding(start = Spacing.md, bottom = Spacing.xs),
            )
            CupertinoCard {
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
                        onClick = { viewModel.setMapStyle(style) },
                        trailing = {
                            if (style == mapStyle) {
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
        }

        CupertinoCard(modifier = Modifier.padding(horizontal = Spacing.lg)) {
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
                    subtitle = "Choose a new password for this account",
                    leadingIcon = Icons.Filled.Key,
                    onClick = onOpenChangePassword,
                    modifier = Modifier.tourTarget("settings.password"),
                )
                CupertinoListRow(
                    title = if (sendingReset) "Sending reset link…" else "Reset password",
                    subtitle = viewModel.email,
                    leadingIcon = Icons.Filled.LockReset,
                    onClick = { if (!sendingReset) confirmReset = true },
                    modifier = Modifier.tourTarget("settings.reset"),
                )
            }
            // The walk-through first; the chapter guide stays as the reference.
            CupertinoListRow(
                title = "App guide",
                subtitle = "Walk through every control, one at a time",
                leadingIcon = Icons.Filled.TouchApp,
                onClick = onOpenGuide,
                modifier = Modifier.tourTarget("settings.guide"),
            )
            CupertinoListRow(
                title = "Read the full guide",
                subtitle = "Every screen, explained in short chapters",
                leadingIcon = Icons.AutoMirrored.Filled.MenuBook,
                onClick = onReadGuide,
                modifier = Modifier.tourTarget("settings.readGuide"),
            )
            CupertinoListRow(
                title = "Diagnostics",
                subtitle = "Crash & bug reports to help fix issues",
                leadingIcon = Icons.Filled.BugReport,
                onClick = onOpenDiagnostics,
                modifier = Modifier.tourTarget("settings.diagnostics"),
            )
            CupertinoListRow(
                title = "Sign out",
                leadingIcon = Icons.Filled.Logout,
                showDivider = false,
                // Asks first: one stray tap signed out straight away.
                onClick = { confirmSignOut = true },
                modifier = Modifier.tourTarget("settings.signout"),
            )
        }

        AboutSection(
            appName = "Watch Dog",
            tagline = "Parental controls for your family.",
            modifier = Modifier.padding(horizontal = Spacing.lg).tourTarget("settings.about"),
            credits = { AnimationCredits() },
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
