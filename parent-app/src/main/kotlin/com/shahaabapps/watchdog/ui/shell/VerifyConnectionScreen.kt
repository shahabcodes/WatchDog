package com.shahaabapps.watchdog.ui.shell

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.ui.components.OkSkyPage
import com.shahaabapps.core.ui.components.OkSoftButton
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.feature.dashboard.DashboardViewModel
import com.shahaabapps.watchdog.feature.dashboard.QrImageDecoder
import com.shahaabapps.watchdog.feature.dashboard.VerifyState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Guided re-scan to verify an already-linked child's E2EE key out-of-band: scan
 * the QR shown on the child's phone to pin its key, without re-linking. Pops back
 * on success.
 */
@Composable
internal fun VerifyConnectionScreen(
    childId: String,
    viewModel: DashboardViewModel,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val verifyState by viewModel.verifyState.collectAsStateWithLifecycle()
    var hasCamera by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    val cameraPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasCamera = granted
    }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val contents = withContext(Dispatchers.IO) { QrImageDecoder.decodeFromUri(context, uri) }
                viewModel.verifyKeyFromQr(contents, expectedChildId = childId)
            }
        }
    }
    LaunchedEffect(Unit) {
        if (!hasCamera) cameraPermLauncher.launch(Manifest.permission.CAMERA)
    }
    LaunchedEffect(verifyState) {
        if (verifyState is VerifyState.Success) {
            viewModel.clearVerifyState()
            onBack()
        }
    }
    DisposableEffect(Unit) { onDispose { viewModel.clearVerifyState() } }

    OkSkyPage(
        title = "Check the connection",
        subtitle = "On the child's phone, open Okiddo Kids, Me, Settings, Secure code. Then scan it here.",
        onBack = onBack,
    ) {
        (verifyState as? VerifyState.Error)?.let {
            Text(it.message, style = OkType.body, color = AppTheme.colors.destructive, textAlign = TextAlign.Center)
        }
        QrScanner(
            hasCamera = hasCamera,
            onRequestPermission = { cameraPermLauncher.launch(Manifest.permission.CAMERA) },
            onDecoded = { viewModel.verifyKeyFromQr(it, expectedChildId = childId) },
        )
        OkSoftButton(
            "Pick a screenshot of the code",
            onClick = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        )

        // Recovery path: if encrypted data (location/history) won't load, for example
        // after this phone was reinstalled and its key changed, ask the child's phone
        // to share the key again, without a scan.
        val reconcileBusy by viewModel.reconcileBusy.collectAsStateWithLifecycle()
        Text(
            "Place or history stuck on \u201cunknown\u201d?",
            style = OkType.small,
            color = AppTheme.colors.secondaryLabel,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = Spacing.sm),
        )
        OkSoftButton(
            if (reconcileBusy) "Reconnecting\u2026" else "Connect again",
            onClick = { viewModel.reconcileSecureLink(childId) },
            enabled = !reconcileBusy,
        )
        if (reconcileBusy) {
            Text(
                "Asked the child's phone to share its key again. If it is online, the place comes back in a moment.",
                style = OkType.small,
                color = AppTheme.colors.secondaryLabel,
                textAlign = TextAlign.Center,
            )
        }
    }
}
