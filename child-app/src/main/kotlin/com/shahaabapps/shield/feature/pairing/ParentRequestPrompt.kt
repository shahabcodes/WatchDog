package com.shahaabapps.shield.feature.pairing

import android.view.Gravity
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.firebase.child.ChildRepository
import com.shahaabapps.core.firebase.child.ParentRemoval
import com.shahaabapps.core.firebase.child.ParentRequest
import com.shahaabapps.core.firebase.e2ee.E2eeManager
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.shield.R
import com.shahaabapps.shield.ui.PageButton
import com.shahaabapps.shield.ui.PageButtonKind
import com.shahaabapps.shield.ui.StartSky
import com.shahaabapps.shield.ui.serverWords
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Parents who redeemed this phone's pairing code wait here for approval. Nothing
 * is linked (and no data key is shared) until the person holding this phone taps
 * Approve, so a leaked or overheard code alone can't connect a stranger.
 */
@HiltViewModel
class ParentRequestViewModel @Inject constructor(
    private val childRepository: ChildRepository,
    authRepository: AuthRepository,
    private val e2eeManager: E2eeManager,
) : ViewModel() {

    private val childId = authRepository.currentUserIdOrNull()

    /** The oldest unexpired request, or null. */
    val pending: StateFlow<ParentRequest?> =
        (if (childId == null) flowOf(emptyList()) else childRepository.observeParentRequests(childId))
            .map { list -> list.sortedBy { it.expiresAtMillis }.firstOrNull() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** The oldest waiting request to remove a parent, or null. */
    val removal: StateFlow<ParentRemoval?> =
        (if (childId == null) flowOf(emptyList()) else childRepository.observeParentRemovals(childId))
            .map { list -> list.sortedBy { it.expiresAtMillis }.firstOrNull() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Whether a parent already looks after this phone: the one asking would be another. Read only. */
    val supervised: StateFlow<Boolean> =
        (if (childId == null) flowOf(false) else childRepository.observeChild(childId).map { it?.isLinked == true })
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    /** Linked parents' emails from the server, for naming accounts pinned without one. */
    private val serverEmails = MutableStateFlow<Map<String, String>>(emptyMap())

    /**
     * A parent device waiting for approval: (change key, "email · phone model").
     * The key is "uid" (older Watch Dog) or "uid/deviceId" (one per device).
     */
    val keyChange: StateFlow<Pair<String, String>?> =
        combine(e2eeManager.parentKeyChanges, serverEmails) { changes, emails ->
            changes.keys.firstOrNull()?.let { key ->
                val uid = key.substringBefore('/')
                val email = e2eeManager.parentEmail(uid).ifBlank { emails[uid].orEmpty() }
                if (email.isBlank()) loadServerEmails()
                val model = e2eeManager.pendingDeviceModel(key)
                key to listOf(email, model).filter { it.isNotBlank() }.joinToString(" · ")
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    @Volatile private var loadingEmails = false
    private fun loadServerEmails() {
        if (loadingEmails) return
        loadingEmails = true
        viewModelScope.launch {
            val r = childRepository.linkedParentInfo()
            if (r is AppResult.Success) serverEmails.value = r.data.associate { it.uid to it.email }
            loadingEmails = false
        }
    }

    private val dismissedKeyChanges = MutableStateFlow<Set<String>>(emptySet())
    val dismissed: StateFlow<Set<String>> = dismissedKeyChanges.asStateFlow()

    fun approveKeyChange(parentUid: String) = e2eeManager.approveParentKeyChange(parentUid)

    /** Not now: hide the prompt this session (sharing stays paused, parents stay alerted). */
    fun dismissKeyChange(parentUid: String) { dismissedKeyChanges.value = dismissedKeyChanges.value + parentUid }

    fun respondRemoval(removal: ParentRemoval, approve: Boolean) {
        if (_busy.value) return
        _busy.value = true
        _error.value = null
        viewModelScope.launch {
            when (val r = childRepository.respondToParentRemoval(removal.parentId, approve)) {
                is AppResult.Success -> Unit
                is AppResult.Failure -> _error.value = serverWords(r.error) ?: r.error.message ?: str(R.string.k_couldnt_answer_try_again)
            }
            _busy.value = false
        }
    }

    fun respond(request: ParentRequest, approve: Boolean) {
        if (_busy.value) return
        _busy.value = true
        _error.value = null
        viewModelScope.launch {
            // Pin the parent's key at the moment a person approves it, so a later
            // key swap can't silently receive this phone's data.
            if (approve) runCatching { e2eeManager.pinParentKey(request.parentId, request.email) }
            when (val r = childRepository.respondToParentRequest(request.parentId, approve)) {
                is AppResult.Success -> Unit
                is AppResult.Failure -> _error.value = serverWords(r.error) ?: r.error.message ?: str(R.string.k_couldnt_answer_try_again)
            }
            _busy.value = false
        }
    }
}

/**
 * A full blue page while a parent is waiting for an answer on this phone: a new
 * parent, a parent's new phone, or a parent being removed. It can't be swiped
 * away; one of its two buttons answers it.
 */
@Composable
fun ParentRequestPrompt(viewModel: ParentRequestViewModel = hiltViewModel()) {
    val request by viewModel.pending.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val keyChange by viewModel.keyChange.collectAsStateWithLifecycle()
    val dismissed by viewModel.dismissed.collectAsStateWithLifecycle()
    val removal by viewModel.removal.collectAsStateWithLifecycle()
    val supervised by viewModel.supervised.collectAsStateWithLifecycle()
    val rm = removal
    if (request == null && rm != null) {
        val who = rm.email.ifBlank { str(R.string.kc_a_parent_lower) }
        val by = rm.requestedByEmail.ifBlank { str(R.string.k_another_parent) }
        SkyAsk(
            title = str(R.string.k_remove_x_as_a_parent, who),
            body = str(R.string.k_x_asked_for_this_after_that_x_no, by, who),
            parentUid = rm.parentId,
            error = error,
            yes = str(R.string.k_remove),
            no = str(R.string.k_keep),
            enabled = !busy,
            onYes = { viewModel.respondRemoval(rm, approve = true) },
            onNo = { viewModel.respondRemoval(rm, approve = false) },
        )
        return
    }
    val change = keyChange
    if (request == null && change != null && change.first !in dismissed) {
        val who = change.second.ifBlank { str(R.string.k_one_of_your_parents) }
        SkyAsk(
            title = str(R.string.k_is_this_your_parents_new_phone),
            body = str(R.string.k_x_signed_in_to_okiddo_on_a_new, who),
            parentUid = change.first.substringBefore('/'),
            error = null,
            yes = str(R.string.k_yes_approve),
            no = str(R.string.k_not_now),
            enabled = true,
            onYes = { viewModel.approveKeyChange(change.first) },
            onNo = { viewModel.dismissKeyChange(change.first) },
        )
        return
    }
    val r = request ?: return
    val who = r.email.ifBlank { str(R.string.k_a_parent) }
    SkyAsk(
        title = if (supervised) {
            str(R.string.kv_can_another_parent_look_after_this_phone_too)
        } else {
            str(R.string.k_can_a_parent_look_after_this_phone)
        },
        body = str(R.string.k_x_scanned_your_code_they_will_see, who),
        parentUid = r.parentId,
        error = error,
        yes = str(R.string.k_yes_approve),
        no = str(R.string.k_no),
        enabled = !busy,
        onYes = { viewModel.respond(r, approve = true) },
        onNo = { viewModel.respond(r, approve = false) },
    )
}

/**
 * The blue page: a round picture near the top, then at the bottom one question in
 * white, what it means, a white "yes" and a see-through "no". The picture is the character of
 * the parent the question is about ([parentUid]); with no account id it is the plain people icon.
 */
@Composable
private fun SkyAsk(
    title: String,
    body: String,
    parentUid: String,
    error: String?,
    yes: String,
    no: String,
    enabled: Boolean,
    onYes: () -> Unit,
    onNo: () -> Unit,
) {
    Dialog(
        onDismissRequest = { },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            // The blue runs under the status bar and the bottom bar; the page keeps clear of them itself.
            decorFitsSystemWindows = false,
        ),
    ) {
        SkyWindow()
        BoxWithConstraints(Modifier.fillMaxSize().background(StartSky).systemBarsPadding()) {
            // As tall as the page at least, so the question sits at the bottom; taller, it scrolls.
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    .padding(start = 22.dp, end = 22.dp, bottom = 52.dp),
            ) {
                Spacer(Modifier.height(FACE_TOP))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        // 168 across, with the white ring 6 wide around it.
                        .size(180.dp)
                        .border(6.dp, Color.White.copy(alpha = RING_ALPHA), CircleShape)
                        .padding(6.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.2f)),
                ) {
                    if (parentUid.isBlank()) {
                        Icon(OkIcons.Users, contentDescription = null, tint = Color.White, modifier = Modifier.size(80.dp))
                    } else {
                        AskingParentFace(parentUid, size = FACE_SIZE)
                    }
                }
                Spacer(Modifier.weight(1f).heightIn(min = 14.dp))
                Text(
                    title,
                    style = OkType.headline.copy(fontSize = 34.sp, lineHeight = 36.sp, letterSpacing = TITLE_TRACKING.em),
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() },
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    body,
                    style = OkType.body.copy(fontSize = 18.sp, lineHeight = 25.sp),
                    color = Color.White,
                    textAlign = TextAlign.Center,
                )
                if (error != null) {
                    Spacer(Modifier.height(14.dp))
                    Text(
                        error,
                        style = OkType.label,
                        color = ERROR_INK,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
                Spacer(Modifier.height(28.dp))
                PageButton(yes, PageButtonKind.White, enabled = enabled, onClick = onYes)
                Spacer(Modifier.height(14.dp))
                PageButton(no, PageButtonKind.Ghost, enabled = enabled, onClick = onNo)
            }
        }
    }
}

/** The blue page's window: it fills the screen to the top, and the status-bar icons are white on the blue. */
@Composable
private fun SkyWindow() {
    val view = LocalView.current
    SideEffect {
        val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
        // Nothing of the page under it: where the window ends a hair short of the screen's edge it is dark, like the edge.
        window.setDimAmount(1f)
        // The whole screen, the strip beside the camera included: a dialog is otherwise kept out of the
        // status bar, and the page under it shows there.
        window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN)
        window.setGravity(Gravity.TOP)
        val bars = WindowCompat.getInsetsController(window, view)
        bars.isAppearanceLightStatusBars = false
        bars.isAppearanceLightNavigationBars = false
    }
}

private val ERROR_INK = Color(0xFFC4321F)

/** From under the status bar to the picture's ring: 130 px from the top of the prototype's phone, less its 46 px bar and the 6 px ring. */
private val FACE_TOP = 78.dp
private val FACE_SIZE = 168.dp
private const val RING_ALPHA = 0.8f
private const val TITLE_TRACKING = -0.028
