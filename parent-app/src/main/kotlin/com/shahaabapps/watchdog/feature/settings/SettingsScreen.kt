package com.shahaabapps.watchdog.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.ui.components.AboutSection
import com.shahaabapps.core.ui.components.AppDialog
import com.shahaabapps.core.ui.components.ConfirmDialog
import com.shahaabapps.core.ui.components.ThemeSettingsSection
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.feature.guide.FeatureGuides
import com.shahaabapps.watchdog.feature.guide.ShowMeHowButton
import com.shahaabapps.watchdog.ui.AnimationCredits
import com.shahaabapps.watchdog.ui.shell.FamilyGroup
import com.shahaabapps.watchdog.ui.shell.FamilyRow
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 6.dp),
            ) {
                // A page reached from another page: a bare arrow and a small centred title.
                IconButton(onClick = onBack) {
                    Icon(OkIcons.Back, contentDescription = "Back", tint = MaterialTheme.colorScheme.onBackground)
                }
                Text(
                    "Settings",
                    style = OkType.label.copy(fontSize = 18.sp),
                    fontWeight = OkWeight.Title,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                ShowMeHowButton(FeatureGuides.SETTINGS)
            }

            ThemeSettingsSection(
                mode = mode,
                palette = palette,
                onModeChange = viewModel::setThemeMode,
                onPaletteChange = viewModel::setAccentPalette,
                modifier = Modifier.padding(horizontal = Spacing.lg).tourTarget("settings.appearance"),
            )

            SettingsGroup("Map", Modifier.tourTarget("settings.mapStyle")) {
                MapStyleChips(selected = mapStyle, onSelect = viewModel::setMapStyle)
            }

            SettingsGroup("Account") {
                if (viewModel.email != null) {
                    FamilyRow(
                        OkIcons.Shield, "Two-factor authentication", "Protect sign-in with an authenticator app", onOpenSecurity,
                        Modifier.tourTarget("settings.twoFactor"),
                    )
                    FamilyRow(
                        OkIcons.Key, "Change password", "You know your current one and want a new one", onOpenChangePassword,
                        Modifier.tourTarget("settings.password"),
                    )
                    FamilyRow(
                        OkIcons.Mail,
                        if (sendingReset) "Sending reset link…" else "Reset password",
                        "Forgot it? We'll email a link to ${viewModel.email}",
                        { if (!sendingReset) confirmReset = true },
                        Modifier.tourTarget("settings.reset"),
                    )
                    FamilyRow(
                        OkIcons.Trash, "Delete account", "Remove your account and everything kept for it", onOpenDeleteAccount,
                        danger = true,
                    )
                }
                // Asks first: one stray tap signed out straight away.
                FamilyRow(
                    OkIcons.Door, "Sign out", "This phone stops getting alerts", { confirmSignOut = true },
                    Modifier.tourTarget("settings.signout"),
                )
            }

            SettingsGroup("Help") {
                // The walk-through first; the chapter guide stays as the reference.
                FamilyRow(
                    OkIcons.Tour, "Show me how it works", "Every control on the real screens, one at a time", onOpenGuide,
                    Modifier.tourTarget("settings.guide"),
                )
                FamilyRow(
                    OkIcons.Book, "App guide", "Every screen, explained in short chapters", onReadGuide,
                    Modifier.tourTarget("settings.readGuide"),
                )
                FamilyRow(
                    OkIcons.Log, "Diagnostics", "Crash and bug reports to help fix issues", onOpenDiagnostics,
                    Modifier.tourTarget("settings.diagnostics"),
                )
            }

            AboutSection(
                appName = "Okiddo",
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

/** One settings section: a heading over a white card, at the screen's margins. */
@Composable
private fun SettingsGroup(title: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier = Modifier.padding(horizontal = Spacing.lg).then(modifier)) {
        Text(
            title,
            style = OkType.label,
            fontWeight = OkWeight.Title,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(bottom = 8.dp).semantics { heading() },
        )
        FamilyGroup { content() }
    }
}

/** The map styles as chips in one row that scrolls, with what the chosen one does under it. */
@Composable
private fun MapStyleChips(selected: MapStyle, onSelect: (MapStyle) -> Unit) {
    Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()).selectableGroup(),
        ) {
            // Chosen is navy with white words (the other way round on dark), like every other chip.
            val chosenFill = if (AppTheme.colors.dark) Color.White else CHIP_NAVY
            val chosenInk = if (AppTheme.colors.dark) CHIP_NAVY else Color.White
            MapStyle.entries.forEach { style ->
                val on = style == selected
                Text(
                    style.label,
                    style = OkType.small,
                    fontWeight = OkWeight.Label,
                    color = if (on) chosenInk else MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier
                        .clip(CHIP)
                        .background(if (on) chosenFill else AppTheme.colors.card)
                        .then(if (on) Modifier else Modifier.border(1.dp, AppTheme.colors.separator, CHIP))
                        .selectable(selected = on, role = Role.RadioButton, onClick = { onSelect(style) })
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 16.dp)
                        .wrapContentHeight(),
                )
            }
        }
        Text(
            selected.description,
            style = OkType.small,
            color = AppTheme.colors.secondaryLabel,
            modifier = Modifier.padding(top = 10.dp, start = 2.dp),
        )
    }
}

private val CHIP = RoundedCornerShape(16.dp)
private val CHIP_NAVY = Color(0xFF14213D)
