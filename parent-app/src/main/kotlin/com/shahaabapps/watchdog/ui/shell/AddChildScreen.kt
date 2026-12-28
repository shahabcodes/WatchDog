package com.shahaabapps.watchdog.ui.shell

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.shahaabapps.core.ui.components.AppLoader
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.components.OkSkyPage
import com.shahaabapps.core.ui.components.OkSoftButton
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.dashboard.DashboardViewModel
import com.shahaabapps.watchdog.feature.dashboard.LinkState
import com.shahaabapps.watchdog.feature.dashboard.QrImageDecoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun AddChildScreen(
    linkState: LinkState,
    viewModel: DashboardViewModel,
    onBack: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var hasCamera by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    val cameraPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasCamera = granted
    }
    LaunchedEffect(Unit) {
        if (!hasCamera) cameraPermLauncher.launch(Manifest.permission.CAMERA)
    }
    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val contents = withContext(Dispatchers.IO) { QrImageDecoder.decodeFromUri(context, uri) }
                if (contents != null) viewModel.onQrScanned(contents) else viewModel.onImageDecodeFailed()
            }
        }
    }

    OkSkyPage(
        title = str(R.string.p_add_a_child),
        subtitle = str(R.string.p_on_the_childs_phone_open_okiddo),
        onBack = onBack,
    ) {
        if (linkState is LinkState.AwaitingApproval) {
            // Code accepted; nothing is linked until the child's phone approves.
            Text(str(R.string.p_almost_done), style = OkType.sheetTitle, color = MaterialTheme.colorScheme.onSurface)
            Text(
                str(R.string.p_on_your_childs_phone_okiddo_kids),
                style = OkType.body,
                color = AppTheme.colors.secondaryLabel,
                textAlign = TextAlign.Center,
            )
            AppLoader(size = 28.dp, color = AppTheme.colors.accent, strokeWidth = 3.dp)
            OkSoftButton(str(R.string.p_cancel), onClick = { viewModel.clearLinkState() })
            return@OkSkyPage
        }
        if (linkState is LinkState.Error) {
            Text(linkState.message, style = OkType.body, color = AppTheme.colors.destructive, textAlign = TextAlign.Center)
        }
        QrScanner(
            hasCamera = hasCamera,
            onRequestPermission = { cameraPermLauncher.launch(Manifest.permission.CAMERA) },
            onDecoded = { viewModel.onQrScanned(it) },
        )
        OkSoftButton(
            str(R.string.p_pick_a_screenshot_of_the_code),
            onClick = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        )
        // Okiddo Kids also shows the code as text ("Or enter this code"): type it here.
        var typedCode by rememberSaveable { mutableStateOf("") }
        val cleanCode = typedCode.uppercase().filter { it.isLetterOrDigit() }
        Text(
            str(R.string.p_cant_scan_type_the_8_character),
            style = OkType.small,
            color = AppTheme.colors.secondaryLabel,
            textAlign = TextAlign.Center,
        )
        OutlinedTextField(
            value = typedCode,
            onValueChange = { typedCode = it.take(MAX_TYPED) },
            placeholder = { Text(str(R.string.p_abcd_efgh)) },
            singleLine = true,
            shape = Shapes.field,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Characters,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Go,
            ),
            keyboardActions = KeyboardActions(
                onGo = { if (cleanCode.length == CODE_LENGTH) viewModel.onManualCode(cleanCode) },
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        CupertinoPrimaryButton(
            str(R.string.p_connect_with_the_code),
            onClick = { viewModel.onManualCode(cleanCode) },
            enabled = cleanCode.length == CODE_LENGTH,
        )
    }
}

private const val CODE_LENGTH = 8
private const val MAX_TYPED = 12
