package com.shahaabapps.watchdog.ui.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.zxing.BarcodeFormat
import com.journeyapps.barcodescanner.BarcodeCallback
import com.journeyapps.barcodescanner.BarcodeResult
import com.journeyapps.barcodescanner.CompoundBarcodeView
import com.journeyapps.barcodescanner.DefaultDecoderFactory
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.watchdog.R

/**
 * Live QR scanner inside a dark rounded window with a blue frame. The camera preview runs in-screen via an embedded barcode view, paused
 * and resumed with the composition lifecycle. Falls back to an "Enable camera"
 * prompt until the CAMERA permission is granted.
 */
@Composable
internal fun QrScanner(
    hasCamera: Boolean,
    onRequestPermission: () -> Unit,
    onDecoded: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(260.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(Color(0xFF14213D)),
        contentAlignment = Alignment.Center,
    ) {
        if (hasCamera) {
            val barcodeView = remember { mutableStateOf<CompoundBarcodeView?>(null) }
            val decoded = remember { mutableStateOf(false) }
            val currentOnDecoded by rememberUpdatedState(onDecoded)
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    CompoundBarcodeView(ctx).apply {
                        setStatusText("")
                        this.barcodeView.decoderFactory =
                            DefaultDecoderFactory(listOf(BarcodeFormat.QR_CODE))
                        decodeContinuous(object : BarcodeCallback {
                            override fun barcodeResult(result: BarcodeResult) {
                                val text = result.text ?: return
                                if (!decoded.value) {
                                    decoded.value = true
                                    currentOnDecoded(text)
                                }
                            }
                        })
                        barcodeView.value = this
                    }
                },
            )
            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_RESUME -> barcodeView.value?.resume()
                        Lifecycle.Event.ON_PAUSE -> barcodeView.value?.pause()
                        else -> {}
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                barcodeView.value?.resume()
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                    barcodeView.value?.pause()
                }
            }
            // Teal scan frame over the preview.
            Box(
                modifier = Modifier
                    .size(172.dp)
                    .border(4.dp, AppTheme.colors.accent, RoundedCornerShape(16.dp)),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(172.dp)
                    .border(4.dp, AppTheme.colors.accent, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.QrCodeScanner,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(56.dp),
                )
            }
            Text(
                str(R.string.p_enable_camera),
                color = Color.White,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 18.dp)
                    .clip(RoundedCornerShape(50))
                    .background(AppTheme.colors.accent)
                    .clickable(onClick = onRequestPermission)
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            )
        }
    }
}
