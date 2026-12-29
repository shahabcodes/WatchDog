package com.shahaabapps.shield.location

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.Disclosures
import com.shahaabapps.shield.R
import com.shahaabapps.shield.enforcement.SetupAction
import com.shahaabapps.shield.enforcement.SetupItem
import com.shahaabapps.shield.enforcement.SetupWhy
import com.shahaabapps.shield.rememberDisclosureGate

/**
 * The two location permissions as rows of the setup list. The checks, launchers
 * and disclosure are the ones [LocationSetupCard] has, line for line.
 */
@Composable
fun rememberLocationSetupItems(): List<SetupItem> {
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

    return listOf(
        locationItem(str(R.string.k_location_access), str(R.string.kq_reason_location), fineGranted) {
            ask(Disclosures.Kind.LOCATION) {
                fineLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                    ),
                )
            }
        },
        locationItem(str(R.string.kq_location_all_the_time), str(R.string.kq_reason_location_always), backgroundGranted) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ask(Disclosures.Kind.LOCATION) {
                    backgroundLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                }
            }
        },
    )
}

/** "Turn on" while it is off; once on, "Why" re-reads the location disclosure. */
private fun locationItem(title: String, reason: String, granted: Boolean, onEnable: () -> Unit) = SetupItem(
    title = title,
    reason = reason,
    on = granted,
    action = if (granted) null else SetupAction(str(R.string.k_turn_on), onEnable),
    why = SetupWhy(Disclosures.Kind.LOCATION.title, Disclosures.Kind.LOCATION.body),
)

private fun hasFineLocation(context: Context): Boolean =
    context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

private fun hasBackgroundLocation(context: Context): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        context.checkSelfPermission(Manifest.permission.ACCESS_BACKGROUND_LOCATION) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }
