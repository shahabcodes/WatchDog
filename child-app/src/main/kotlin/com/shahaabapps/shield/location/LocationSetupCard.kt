package com.shahaabapps.shield.location

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.StatusChip
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.shield.Disclosures
import com.shahaabapps.shield.rememberDisclosureGate
import com.shahaabapps.shield.ui.SetupActionButton
import com.shahaabapps.shield.ui.SetupRow

@Composable
fun LocationSetupCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var fineGranted by remember { mutableStateOf(hasFineLocation(context)) }
    var backgroundGranted by remember { mutableStateOf(hasBackgroundLocation(context)) }

    val fineLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        fineGranted = hasFineLocation(context)
        if (fineGranted) GeofenceSyncService.start(context)
    }
    val backgroundLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { backgroundGranted = hasBackgroundLocation(context) }

    // Nothing is asked for until the person taps "Turn on" and agrees to what is collected.
    val ask = rememberDisclosureGate()

    LifecycleResumeEffect(Unit) {
        fineGranted = hasFineLocation(context)
        backgroundGranted = hasBackgroundLocation(context)
        if (fineGranted) GeofenceSyncService.start(context)
        onPauseOrDispose { }
    }

    CupertinoCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            if (fineGranted && backgroundGranted) {
                Text("Location", style = MaterialTheme.typography.bodySmall, color = AppTheme.colors.secondaryLabel)
                StatusChip(text = "Places active", color = AppTheme.colors.success)
            } else {
                Text("Enable places", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Allow location so parents get alerts for the places they set.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppTheme.colors.secondaryLabel,
                )
                PermissionRow(
                    title = "Location access",
                    granted = fineGranted,
                    onEnable = {
                        ask(Disclosures.Kind.LOCATION) {
                            fineLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                ),
                            )
                        }
                    },
                )
                PermissionRow(
                    title = "Allow all the time",
                    granted = backgroundGranted,
                    onEnable = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            ask(Disclosures.Kind.LOCATION) {
                                backgroundLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                            }
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun PermissionRow(title: String, granted: Boolean, onEnable: () -> Unit) {
    SetupRow(
        title = title,
        trailing = {
            if (granted) {
                StatusChip(text = "Granted", color = AppTheme.colors.success)
            } else {
                SetupActionButton("Turn on", onClick = onEnable)
            }
        },
    )
}

private fun hasFineLocation(context: Context): Boolean =
    context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

private fun hasBackgroundLocation(context: Context): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        context.checkSelfPermission(Manifest.permission.ACCESS_BACKGROUND_LOCATION) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }
