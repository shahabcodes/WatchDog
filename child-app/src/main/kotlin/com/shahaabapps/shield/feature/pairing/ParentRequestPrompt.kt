package com.shahaabapps.shield.feature.pairing

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
                is AppResult.Failure -> _error.value = r.error.message ?: "Couldn't answer. Try again."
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
                is AppResult.Failure -> _error.value = r.error.message ?: "Couldn't answer. Try again."
            }
            _busy.value = false
        }
    }
}

/** Shows "Link <email> as a parent?" while a parent request is waiting. */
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
        val who = rm.email.ifBlank { "A parent account" }
        val by = rm.requestedByEmail.ifBlank { "Another parent" }
        AlertDialog(
            onDismissRequest = { },
            title = { Text("Remove a parent?") },
            text = {
                Text(
                    "$by asked to remove $who as a parent of this phone. If you approve, $who " +
                        "will no longer see this phone's location and activity.\n\n" +
                        "Only approve if you agree this account should stop supervising this phone." +
                        (error?.let { "\n\n$it" } ?: ""),
                )
            },
            confirmButton = {
                TextButton(enabled = !busy, onClick = { viewModel.respondRemoval(rm, approve = true) }) { Text("Remove") }
            },
            dismissButton = {
                TextButton(enabled = !busy, onClick = { viewModel.respondRemoval(rm, approve = false) }) { Text("Keep") }
            },
        )
        return
    }
    val change = keyChange
    if (request == null && change != null && change.first !in dismissed) {
        val who = change.second.ifBlank { "One of your parents" }
        AlertDialog(
            onDismissRequest = { },
            title = { Text("Approve a parent's phone?") },
            text = {
                Text(
                    "$who signed in to Watch Dog on a new phone (or reinstalled it). Until you approve, " +
                        "that phone can't see this phone's location and activity.\n\n" +
                        "Only approve if you know your parent is using that phone.",
                )
            },
            confirmButton = { TextButton(onClick = { viewModel.approveKeyChange(change.first) }) { Text("Approve") } },
            dismissButton = { TextButton(onClick = { viewModel.dismissKeyChange(change.first) }) { Text("Not now") } },
        )
        return
    }
    val r = request ?: return
    val who = r.email.ifBlank { "A parent account" }
    AlertDialog(
        onDismissRequest = { },
        title = { Text("Connect a parent?") },
        text = {
            Text(
                "$who wants to supervise this phone. They will see its location and activity " +
                    "and can set limits.\n\nOnly approve if you know this is your parent or guardian." +
                    (error?.let { "\n\n$it" } ?: ""),
            )
        },
        confirmButton = {
            TextButton(enabled = !busy, onClick = { viewModel.respond(r, approve = true) }) { Text("Approve") }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = { viewModel.respond(r, approve = false) }) { Text("Deny") }
        },
    )
}
