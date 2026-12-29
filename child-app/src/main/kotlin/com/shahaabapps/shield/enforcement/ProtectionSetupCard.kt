package com.shahaabapps.shield.enforcement

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.R

/**
 * Listed only when a parent has turned on uninstall protection: prompts the child
 * device to enable Shield as a device admin (which disables the Uninstall button).
 * Once it is on, the row's button is the PIN screen that allows removal.
 */
@Composable
fun rememberUninstallSetupItems(viewModel: ProtectionStatusViewModel = hiltViewModel()): List<SetupItem> {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var adminActive by remember { mutableStateOf(DeviceAdmin.isActive(context)) }
    LifecycleResumeEffect(Unit) {
        adminActive = DeviceAdmin.isActive(context)
        onPauseOrDispose { }
    }
    if (!SetupChecks.uninstallWanted(context, settings.uninstallBlocked)) return emptyList()

    val item = if (adminActive) {
        SetupItem(
            title = str(R.string.ks_uninstall_protection),
            reason = str(R.string.ks_parent_pin_required),
            on = true,
            action = SetupAction(str(R.string.ks_allow_removal)) {
                context.startActivity(Intent(context, PinUnlockActivity::class.java))
            },
        )
    } else {
        // Watch Dog's name for it ("Uninstall protection is off"); device admin is how.
        SetupItem(
            title = str(R.string.ks_uninstall_protection),
            reason = str(R.string.ks_parent_turned_this_on),
            on = false,
            action = SetupAction(str(R.string.ks_turn_on)) { context.startActivity(DeviceAdmin.addIntent(context)) },
        )
    }
    return listOf(item)
}
