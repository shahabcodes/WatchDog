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
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Shapes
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
        title = "Add a child",
        subtitle = "On the child's phone, open Okiddo Kids and show its code. Point your camera at it.",
        onBack = onBack,
    ) {
        if (linkState is LinkState.AwaitingApproval) {
            // Code accepted; nothing is linked until the child's phone approves.
            Text("Almost done", style = OkType.sheetTitle, color = MaterialTheme.colorScheme.onSurface)
            Text(
                "On your child's phone, Okiddo Kids asks whether you can look after it. Tap Yes, approve there.",
                style = OkType.body,
                color = AppTheme.colors.secondaryLabel,
                textAlign = TextAlign.Center,
            )
            AppLoader(size = 28.dp, color = AppTheme.colors.accent, strokeWidth = 3.dp)
            OkSoftButton("Cancel", onClick = { viewModel.clearLinkState() })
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
            "Pick a screenshot of the code",
            onClick = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        )
        // Okiddo Kids also shows the code as text ("Or enter this code"): type it here.
        var typedCode by rememberSaveable { mutableStateOf("") }
        val cleanCode = typedCode.uppercase().filter { it.isLetterOrDigit() }
        Text(
            "Can't scan? Type the 8-character code shown in Okiddo Kids. You'll be asked to scan it once later, " +
                "to check the connection.",
            style = OkType.small,
            color = AppTheme.colors.secondaryLabel,
            textAlign = TextAlign.Center,
        )
        OutlinedTextField(
            value = typedCode,
            onValueChange = { typedCode = it.take(MAX_TYPED) },
            placeholder = { Text("ABCD EFGH") },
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
            "Connect with the code",
            onClick = { viewModel.onManualCode(cleanCode) },
            enabled = cleanCode.length == CODE_LENGTH,
        )
    }
}

private const val CODE_LENGTH = 8
private const val MAX_TYPED = 12
