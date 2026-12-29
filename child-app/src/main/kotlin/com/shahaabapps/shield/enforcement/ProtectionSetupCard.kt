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
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.shield.R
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
                Text(
                    str(R.string.ks_uninstall_protection),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppTheme.colors.secondaryLabel,
                )
                StatusChip(text = str(R.string.ks_active), color = AppTheme.colors.success)
                SetupRow(
                    title = str(R.string.ks_allow_removal),
                    subtitle = str(R.string.ks_parent_pin_required),
                    trailing = {
                        SetupActionButton(str(R.string.ks_enter_pin), onClick = {
                            context.startActivity(Intent(context, PinUnlockActivity::class.java))
                        })
                    },
                )
            } else {
                // Watch Dog's name for it ("Uninstall protection is off"); device admin is how.
                Text(str(R.string.ks_uninstall_protection), style = MaterialTheme.typography.titleMedium)
                Text(
                    str(R.string.ks_parent_turned_this_on),
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppTheme.colors.secondaryLabel,
                )
                SetupRow(
                    title = str(R.string.ks_turn_on_uninstall),
                    subtitle = str(R.string.ks_device_admin),
                    leadingIcon = Icons.Filled.Lock,
                    trailing = {
                        SetupActionButton(str(R.string.ks_turn_on), onClick = { context.startActivity(DeviceAdmin.addIntent(context)) })
                    },
                )
            }
        }
    }
}
