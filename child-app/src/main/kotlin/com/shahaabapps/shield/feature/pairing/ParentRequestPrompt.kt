package com.shahaabapps.shield.feature.pairing

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
import com.shahaabapps.core.ui.components.OkSky
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.shield.R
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
    val rm = removal
    if (request == null && rm != null) {
        val who = rm.email.ifBlank { str(R.string.kc_a_parent_lower) }
        val by = rm.requestedByEmail.ifBlank { str(R.string.k_another_parent) }
        SkyAsk(
            title = str(R.string.k_remove_x_as_a_parent, who),
            body = str(R.string.k_x_asked_for_this_after_that_x_no, by, who),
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
        title = str(R.string.k_can_a_parent_look_after_this_phone),
        body = str(R.string.k_x_scanned_your_code_they_will_see, who),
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
 * white, what it means, a white "yes" and a see-through "no".
 */
@Composable
private fun SkyAsk(
    title: String,
    body: String,
    error: String?,
    yes: String,
    no: String,
    enabled: Boolean,
    onYes: () -> Unit,
    onNo: () -> Unit,
) {
    Dialog(
        onDismissRequest = { },
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = false, dismissOnClickOutside = false),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().background(OkSky).systemBarsPadding()) {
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
                        .size(168.dp)
                        .border(6.dp, Color.White.copy(alpha = RING_ALPHA), CircleShape)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.2f)),
                ) {
                    Icon(OkIcons.Users, contentDescription = null, tint = Color.White, modifier = Modifier.size(80.dp))
                }
                Spacer(Modifier.weight(1f).heightIn(min = 14.dp))
                Text(
                    title,
                    style = OkType.headline.copy(fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 36.sp),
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
                SkyAnswer(yes, filled = true, enabled = enabled, onClick = onYes)
                Spacer(Modifier.height(14.dp))
                SkyAnswer(no, filled = false, enabled = enabled, onClick = onNo)
            }
        }
    }
}

@Composable
private fun SkyAnswer(text: String, filled: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (filled) Color.White else Color.White.copy(alpha = GHOST_ALPHA))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
    ) {
        Text(
            text,
            style = OkType.button.copy(fontSize = 17.sp),
            color = if (filled) SKY_INK else Color.White,
            textAlign = TextAlign.Center,
        )
    }
}

private val SKY_INK = Color(0xFF14213D)
private val ERROR_INK = Color(0xFFC4321F)

/** From the top of the page to the round picture. */
private val FACE_TOP = 130.dp
private const val RING_ALPHA = 0.8f
private const val GHOST_ALPHA = 0.16f
