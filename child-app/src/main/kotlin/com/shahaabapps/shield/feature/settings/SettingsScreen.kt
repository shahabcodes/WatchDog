package com.shahaabapps.shield.feature.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Sync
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.ui.components.AppDialog
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.CupertinoListRow
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.components.SectionHeader
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.theme.ThemeMode
import com.shahaabapps.shield.feature.kid.kidColors
import com.shahaabapps.shield.feature.pairing.QrCodeGenerator
import com.shahaabapps.shield.ui.ThemeViewModel

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: ThemeViewModel = hiltViewModel(),
    secureCodeViewModel: SecureCodeViewModel = hiltViewModel(),
) {
    val mode by viewModel.themeMode.collectAsStateWithLifecycle()
    val qrContent by secureCodeViewModel.qrContent.collectAsStateWithLifecycle()
    val resyncBusy by secureCodeViewModel.resyncBusy.collectAsStateWithLifecycle()
    var showCode by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.colors.groupedBackground)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        GuardianHeader(title = "Settings", onBack = onBack)
        // Every section uses the same header at the same inset (Appearance used to sit
        // further right than Security and About).
        Column(modifier = Modifier.padding(horizontal = Spacing.lg)) {
            SectionHeader("Appearance")
            ThemeModeControl(mode = mode, onSelect = viewModel::setThemeMode)
            SectionHeader("Security")
            CupertinoCard {
                CupertinoListRow(
                    title = "Show secure code",
                    subtitle = "Let a parent scan this to verify the encrypted connection",
                    leadingIcon = Icons.Filled.QrCode2,
                    showDivider = true,
                    onClick = { showCode = true },
                )
                CupertinoListRow(
                    title = "Re-sync security",
                    subtitle = if (resyncBusy) "Re-sharing your key with the parent…"
                    else "Fixes a parent stuck on “can't see location”",
                    leadingIcon = Icons.Filled.Sync,
                    showDivider = false,
                    onClick = { if (!resyncBusy) secureCodeViewModel.resyncSecurity() },
                )
            }
            SectionHeader("About")
            ShieldAbout()
        }
    }

    if (showCode) {
        val content = qrContent
        AppDialog(
            onDismiss = { showCode = false },
            title = "Secure code",
            icon = Icons.Filled.QrCode2,
            dismissText = "Done",
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "In Okiddo, tap \"Verify\" on this child, then scan this code.",
                    color = AppTheme.colors.secondaryLabel,
                    textAlign = TextAlign.Center,
                )
                if (content != null) {
                    Image(
                        bitmap = QrCodeGenerator.generate(content, sizePx = 520),
                        contentDescription = "Secure pairing code",
                        modifier = Modifier.padding(top = Spacing.md).size(240.dp),
                    )
                } else {
                    Text(
                        "Preparing…",
                        modifier = Modifier.padding(top = Spacing.md),
                        color = AppTheme.colors.secondaryLabel,
                    )
                }
            }
        }
    }
}

/** Light / Dark / System, as a segmented switch whose selected segment stands out in both themes. */
@Composable
private fun ThemeModeControl(mode: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(kidColors.track)
            .padding(3.dp)
            .selectableGroup(),
    ) {
        ThemeMode.entries.forEach { option ->
            val selected = option == mode
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 40.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (selected) kidColors.segment else Color.Transparent)
                    .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(option) })
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    option.name.lowercase().replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) MaterialTheme.colorScheme.onSurface else AppTheme.colors.secondaryLabel,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/**
 * Shield's About card. Unlike Watch Dog it has no "What's new" list: those notes
 * are written for parents. The version is the installed build's, the same one
 * Watch Dog shows for this phone.
 */
@Composable
private fun ShieldAbout() {
    val context = LocalContext.current
    val version = remember {
        runCatching {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            "Version ${info.versionName} (${androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(info)})"
        }.getOrDefault("Version —")
    }
    CupertinoCard {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Okiddo Kids", style = MaterialTheme.typography.titleLarge)
            Text(
                "Keeps this phone safe and connected to your family.",
                style = MaterialTheme.typography.bodyMedium,
                color = AppTheme.colors.secondaryLabel,
            )
            Text(
                version,
                style = MaterialTheme.typography.bodyMedium,
                color = AppTheme.colors.accent,
                modifier = Modifier.padding(top = 4.dp),
            )
            Text(
                "Maps © OpenFreeMap · OpenStreetMap contributors",
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.colors.secondaryLabel,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}
