package com.shahaabapps.watchdog.feature.screenshot

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.ui.components.OkToasts
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R

/**
 * "See screen" on a child's page: says how the asking is going at the foot of the page, and opens
 * the picture by itself as soon as it arrives, wherever the page is scrolled to.
 */
@Composable
internal fun SeeScreenWatch(viewModel: ScreenshotViewModel) {
    val shots by viewModel.shots.collectAsStateWithLifecycle()
    val arrived by viewModel.arrived.collectAsStateWithLifecycle()
    val capture by viewModel.captureState.collectAsStateWithLifecycle()
    var open by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(arrived, shots) {
        val index = shots.indexOfFirst { it.capturedAtMillis == arrived }
        if (index >= 0) {
            open = index
            viewModel.arrivedShown()
        }
    }
    // The note stays while the device is being asked, and goes when the picture is here.
    var waitingNote by remember { mutableLongStateOf(0L) }
    val again = str(R.string.px_try_again)
    LaunchedEffect(capture) {
        when (val now = capture) {
            is CaptureState.Working -> waitingNote = OkToasts.hold(now.message)
            is CaptureState.Error -> OkToasts.show(now.message, again) {
                viewModel.clearCaptureState()
                viewModel.request()
            }
            CaptureState.Idle -> OkToasts.clear(waitingNote)
        }
    }
    DisposableEffect(Unit) { onDispose { OkToasts.clear(waitingNote) } }
    open?.let { start ->
        ScreenshotViewer(
            shots = shots,
            startIndex = start.coerceIn(0, (shots.size - 1).coerceAtLeast(0)),
            onClose = { open = null },
            onDelete = { viewModel.delete(it) },
        )
    }
}
