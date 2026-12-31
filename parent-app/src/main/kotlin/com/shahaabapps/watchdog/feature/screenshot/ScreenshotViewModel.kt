package com.shahaabapps.watchdog.feature.screenshot

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.common.Diag
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.firebase.screenshot.ScreenshotRepository
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.util.DAY_MS
import com.shahaabapps.watchdog.util.SECOND_MS
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Collections
import javax.inject.Inject

/** Progress of a capture the parent just requested. */
sealed interface CaptureState {
    data object Idle : CaptureState
    data class Working(val message: String) : CaptureState
    data class Error(val message: String) : CaptureState
}

@HiltViewModel
class ScreenshotViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    @ApplicationContext private val context: Context,
    private val repository: ScreenshotRepository,
    authRepository: AuthRepository,
) : ViewModel() {

    private val childId: String = checkNotNull(savedStateHandle["childId"])

    /** This parent account; local screenshots are stored per-account. */
    private val parentUid: String = authRepository.currentUserIdOrNull() ?: "unknown"

    private val _shots = MutableStateFlow<List<LocalShot>>(emptyList())
    val shots: StateFlow<List<LocalShot>> = _shots.asStateFlow()

    private val _captureState = MutableStateFlow<CaptureState>(CaptureState.Idle)
    val captureState: StateFlow<CaptureState> = _captureState.asStateFlow()

    private val _arrived = MutableStateFlow<Long?>(null)

    /** The picture the parent asked for, once it is here: the page opens it by itself, then calls [arrivedShown]. */
    val arrived: StateFlow<Long?> = _arrived.asStateFlow()

    // Whether the parent is waiting on a capture. A capture is matched by the
    // CHILD's own timestamps (newer than the child's last status / screenshot seen
    // before the request), never against this phone's clock: the two phones'
    // clocks can be half a minute apart, which left the spinner running after the
    // screenshot had already arrived.
    @Volatile
    private var waiting: Boolean = false

    /** The child's latest status time and screenshot time seen so far (child clock). */
    @Volatile
    private var lastStatusAt: Long = 0L
    @Volatile
    private var statusAtRequest: Long = 0L
    @Volatile
    private var newestShotAtRequest: Long = 0L

    private var timeoutJob: Job? = null

    /** When the current request was sent (this phone's clock; only for "done in Ns"). */
    private var requestedAt: Long = 0L
    /** When this phone last sent a request, so a quick second one isn't swallowed. */
    private var lastSentAt: Long = 0L

    // Guards against downloading the same screenshot twice while in flight.
    private val inFlight = Collections.synchronizedSet(mutableSetOf<Long>())

    init {
        // Surface the child's reported capture status (and failures) so a capture
        // that goes wrong shows an error instead of spinning forever.
        viewModelScope.launch {
            repository.observeStatus(childId).collect { status ->
                if (status == null) return@collect
                lastStatusAt = maxOf(lastStatusAt, status.atMillis)
                if (!waiting || status.atMillis <= statusAtRequest) return@collect
                val s = status.status.lowercase()
                _captureState.value = when {
                    s.startsWith("capturing") -> { armTimeout(PROGRESS_TIMEOUT_MS); CaptureState.Working(str(
                        R.string.p_capturing_the_screen,
                    )) }
                    s.startsWith("ok") -> { armTimeout(PROGRESS_TIMEOUT_MS); CaptureState.Working(str(R.string.p_receiving)) }
                    s.startsWith("hidden") -> fail(str(R.string.p_the_app_on_screen_hides_its))
                    s.contains("upload failed") -> fail(str(R.string.p_couldnt_upload_the_screenshot))
                    s.contains("decode") -> fail(str(R.string.p_the_device_captured_the_screen_but))
                    s.contains("takescreenshot") -> fail(str(R.string.p_the_device_couldnt_capture_the))
                    else -> _captureState.value
                }
            }
        }
        // Move any pre-namespacing downloads into this account's folder, auto-delete
        // old local screenshots, then show what remains.
        LocalScreenshotStore.migrateLegacyLayout(context, parentUid, childId)
        LocalScreenshotStore.pruneOlderThan(context, parentUid, childId, LOCAL_RETENTION_MS)
        refresh()
        // Pull any new backend screenshots down to local storage, then clear them
        // from the backend so nothing is kept server-side.
        viewModelScope.launch {
            repository.observeScreenshots(childId).collect { pending ->
                pending.forEach { shot ->
                    val millis = shot.capturedAtMillis
                    if (millis <= 0L) return@forEach
                    if (LocalScreenshotStore.hasShot(context, parentUid, childId, millis)) return@forEach
                    if (!inFlight.add(millis)) return@forEach
                    launch {
                        when (val r = repository.fetchAndClear(childId, shot)) {
                            is AppResult.Success -> {
                                LocalScreenshotStore.save(context, parentUid, childId, millis, r.data)
                                refresh()
                                // This is the capture the parent was waiting on — done.
                                if (waiting && millis > newestShotAtRequest) {
                                    Diag.info(
                                        "screenshot",
                                        "arrived in ${(System.currentTimeMillis() - requestedAt) / SECOND_MS}s",
                                    )
                                    waiting = false
                                    timeoutJob?.cancel()
                                    _captureState.value = CaptureState.Idle
                                    _arrived.value = millis
                                }
                            }
                            is AppResult.Failure -> {
                                // It used to be ignored, so the wait timed out as
                                // "Couldn't reach the device" though the shot had arrived.
                                Diag.warn(
                                    "screenshot",
                                    "arrived but couldn't be opened: ${r.error.message}",
                                )
                                if (waiting && millis > newestShotAtRequest) {
                                    fail(
                                        str(R.string.p_the_screenshot_arrived_but_this),
                                    )
                                }
                            }
                        }
                        inFlight.remove(millis)
                    }
                }
            }
        }
    }

    /** The page has opened the picture that arrived. */
    fun arrivedShown() {
        _arrived.value = null
    }

    fun request() {
        // One capture at a time: a second tap while one is on its way would only
        // wake the child's phone again for the same screen.
        if (waiting) return
        requestedAt = System.currentTimeMillis()
        statusAtRequest = lastStatusAt
        newestShotAtRequest = _shots.value.maxOfOrNull { it.capturedAtMillis } ?: 0L
        waiting = true
        _captureState.value = CaptureState.Working(str(R.string.p_waking_the_device))
        viewModelScope.launch {
            // Requests within a few seconds of each other share one capture (so two
            // parents tapping at once wake the phone once). A second screenshot of
            // our own that soon would get nothing new and time out: send it once
            // the window has passed instead.
            val wait = lastSentAt + MIN_REQUEST_GAP_MS - System.currentTimeMillis()
            if (wait > 0) delay(wait)
            lastSentAt = System.currentTimeMillis()
            send(requestedAt)
        }
    }

    /**
     * Sends the ask, saying "Still sending…" while it hasn't left this phone. The wait for the child's
     * phone starts once it has: a slow connection here read as "Couldn't reach the device".
     */
    private suspend fun send(ask: Long) {
        // The parent may have given this ask up, or asked again, while it was on its way.
        fun mine() = waiting && requestedAt == ask
        val slow = viewModelScope.launch {
            delay(SLOW_SEND_MS)
            if (mine()) _captureState.value = CaptureState.Working(str(R.string.ss_still_sending))
            delay(SEND_TIMEOUT_MS - SLOW_SEND_MS)
            if (mine()) fail(str(R.string.p_couldnt_send_the_request_check))
        }
        val result = repository.requestCapture(childId)
        slow.cancel()
        if (!mine()) return
        when (result) {
            is AppResult.Failure -> fail(str(R.string.p_couldnt_send_the_request_check))
            is AppResult.Success -> {
                // Its answer may be here already ("Capturing the screen…"): that one stays.
                if (lastStatusAt <= statusAtRequest) {
                    _captureState.value = CaptureState.Working(str(R.string.p_waking_the_device))
                    armTimeout(CAPTURE_TIMEOUT_MS)
                }
            }
        }
    }

    /**
     * Give up after a while instead of spinning forever (device offline, Shield not
     * running, accessibility off, etc.). Restarted on each sign of progress, since the
     * wake-up push alone can take half a minute to reach the child's phone.
     */
    private fun armTimeout(ms: Long) {
        timeoutJob?.cancel()
        timeoutJob = viewModelScope.launch {
            delay(ms)
            if (waiting && _captureState.value is CaptureState.Working) {
                fail(str(R.string.p_couldnt_reach_the_device_make_sure))
            }
        }
    }

    /** Dismiss a capture error so the control returns to its normal state. */
    fun clearCaptureState() {
        waiting = false
        timeoutJob?.cancel()
        _captureState.value = CaptureState.Idle
    }

    private fun fail(message: String): CaptureState.Error {
        if (waiting) {
            Diag.warn(
                "screenshot",
                "failed after ${(System.currentTimeMillis() - requestedAt) / SECOND_MS}s: $message",
            )
        }
        waiting = false
        timeoutJob?.cancel()
        val state = CaptureState.Error(message)
        _captureState.value = state
        return state
    }

    fun delete(shot: LocalShot) {
        LocalScreenshotStore.delete(shot)
        refresh()
    }

    /** Deletes every local screenshot for this child. */
    fun deleteAll() {
        _shots.value.forEach { LocalScreenshotStore.delete(it) }
        refresh()
    }

    private fun refresh() {
        _shots.value = LocalScreenshotStore.list(context, parentUid, childId)
    }

    private companion object {
        // Keep local screenshots for two weeks, then auto-delete.
        const val LOCAL_RETENTION_MS = 14 * DAY_MS
        const val CAPTURE_TIMEOUT_MS = 45_000L
        /** An ask that has not left this phone by then says so. */
        const val SLOW_SEND_MS = 4_000L
        /** How long the ask may take to leave this phone before the page gives up. */
        const val SEND_TIMEOUT_MS = 120_000L
        /**
         * Gap kept between this phone's requests: just over the server's and
         * Shield's repeat window (3 s; Shield before 0.1.378 used 10 s).
         */
        const val MIN_REQUEST_GAP_MS = 3_500L
        // After the child reports progress, how long to wait for the image itself.
        const val PROGRESS_TIMEOUT_MS = 30_000L
    }
}
