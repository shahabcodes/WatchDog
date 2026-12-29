package com.shahaabapps.watchdog.ui.shell

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.components.OkSoftButton
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R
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

    val children by viewModel.children.collectAsStateWithLifecycle()
    val name = children.firstOrNull { it.childId == childId }?.profile?.name.orEmpty()
    Column(Modifier.fillMaxSize().background(AppTheme.colors.groupedBackground)) {
        GuardianHeader(title = str(R.string.p_check_the_connection), onBack = onBack)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 24.dp),
        ) {
            Text(
                if (name.isBlank()) str(R.string.px_scan_the_code_on_their_phone) else str(R.string.px_scan_the_code_on_x_s_phone, name),
                style = OkType.headline.copy(fontSize = 28.sp, lineHeight = 31.sp),
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                str(R.string.px_there_me_settings_secure_code),
                style = OkType.body,
                color = AppTheme.colors.secondaryLabel,
                textAlign = TextAlign.Center,
            )
            (verifyState as? VerifyState.Error)?.let {
                Text(it.message, style = OkType.body, color = AppTheme.colors.destructive, textAlign = TextAlign.Center)
            }
            QrScanner(
                hasCamera = hasCamera,
                onRequestPermission = { cameraPermLauncher.launch(Manifest.permission.CAMERA) },
                onDecoded = { viewModel.verifyKeyFromQr(it, expectedChildId = childId) },
            )
            OkSoftButton(
                str(R.string.p_pick_a_screenshot_of_the_code),
                onClick = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            )

            // Recovery path: if encrypted data (location/history) won't load, for example
            // after this phone was reinstalled and its key changed, ask the child's phone
            // to share the key again, without a scan.
            val reconcileBusy by viewModel.reconcileBusy.collectAsStateWithLifecycle()
            Text(
                str(R.string.p_place_or_history_stuck_on_unknown),
                style = OkType.small,
                color = AppTheme.colors.secondaryLabel,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = Spacing.sm),
            )
            OkSoftButton(
                if (reconcileBusy) str(R.string.p_reconnecting) else str(R.string.p_connect_again),
                onClick = { viewModel.reconcileSecureLink(childId) },
                enabled = !reconcileBusy,
            )
            if (reconcileBusy) {
                Text(
                    str(R.string.p_asked_the_childs_phone_to_share),
                    style = OkType.small,
                    color = AppTheme.colors.secondaryLabel,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
