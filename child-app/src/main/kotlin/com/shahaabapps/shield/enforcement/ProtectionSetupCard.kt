package com.shahaabapps.shield.enforcement

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.StatusChip
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.shield.ui.SetupActionButton
import com.shahaabapps.shield.ui.SetupRow

/**
 * Shown only when a parent has turned on uninstall protection: prompts the child
 * device to enable Shield as a device admin (which disables the Uninstall button).
 */
@Composable
fun ProtectionSetupCard(
    modifier: Modifier = Modifier,
    viewModel: ProtectionStatusViewModel = hiltViewModel(),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    if (!SetupChecks.uninstallWanted(context, settings.uninstallBlocked)) return

    var adminActive by remember { mutableStateOf(DeviceAdmin.isActive(context)) }
    LifecycleResumeEffect(Unit) {
        adminActive = DeviceAdmin.isActive(context)
        onPauseOrDispose { }
    }

    CupertinoCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            if (adminActive) {
                Text("Uninstall protection", style = MaterialTheme.typography.bodySmall, color = AppTheme.colors.secondaryLabel)
                StatusChip(text = "Active", color = AppTheme.colors.success)
                SetupRow(
                    title = "Allow removal",
                    subtitle = "Parent PIN required",
                    trailing = {
                        SetupActionButton("Enter PIN", onClick = {
                            context.startActivity(Intent(context, PinUnlockActivity::class.java))
                        })
                    },
                )
            } else {
                // Watch Dog's name for it ("Uninstall protection is off"); device admin is how.
                Text("Uninstall protection", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Your parent turned this on. Turn on device admin so Okiddo Kids can't be removed.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppTheme.colors.secondaryLabel,
                )
                SetupRow(
                    title = "Turn on uninstall protection",
                    subtitle = "Device admin",
                    leadingIcon = Icons.Filled.Lock,
                    trailing = { SetupActionButton("Turn on", onClick = { context.startActivity(DeviceAdmin.addIntent(context)) }) },
                )
            }
        }
    }
}
