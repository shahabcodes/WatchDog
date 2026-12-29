package com.shahaabapps.watchdog.feature.dashboard

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.functions.FirebaseFunctions
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.firebase.callSafely
import com.shahaabapps.core.firebase.e2ee.E2eeManager
import com.shahaabapps.core.model.ChildAccount
import com.shahaabapps.core.model.PairingCodec
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.messaging.serverWords
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Restoring a reinstalled Shield as the same child, for [DashboardViewModel] (runs in its [scope]). */
@OptIn(ExperimentalCoroutinesApi::class)
internal class ChildRestore(
    private val scope: CoroutineScope,
    private val authRepository: AuthRepository,
    private val e2eeManager: E2eeManager,
    children: Flow<List<ChildAccount>>,
) {
    private val _state = MutableStateFlow<ReconnectState>(ReconnectState.Idle)
    val state: StateFlow<ReconnectState> = _state.asStateFlow()

    /**
     * Restore a reinstalled Shield as the same child: [oldChildId] is the child in
     * the list, [contents] the QR scanned on the reinstalled phone. Encrypted data
     * is bound to the child's id and key, so the reinstalled phone takes over the
     * old record (a one-time sign-in from the server) and this phone hands it the
     * old data key, wrapped for the new install's key from the QR.
     */
    fun reconnect(oldChildId: String, contents: String?) {
        val pairing = PairingCodec.decode(contents)
        val newKey = pairing?.childPublicKey
        if (pairing == null || newKey == null) {
            _state.value = ReconnectState.Error(str(R.string.pc_that_qr_isnt_valid_scan_the_qr))
            return
        }
        val me = authRepository.currentUserIdOrNull() ?: return
        _state.value = ReconnectState.Working
        scope.launch {
            // Without the old key the restored phone couldn't read its places and rules.
            val ring = e2eeManager.ringForRestore(oldChildId, me)
            if (ring == null) {
                _state.value = ReconnectState.Error(str(R.string.pc_couldnt_read_childs_key))
                return@launch
            }
            if (!e2eeManager.handRingToRestoredChild(oldChildId, me, newKey, ring)) {
                _state.value = ReconnectState.Error(str(R.string.pc_couldnt_prepare_restore))
                return@launch
            }
            val data = hashMapOf(
                "oldChildId" to oldChildId,
                "newChildId" to pairing.childId,
                "code" to pairing.code,
            )
            _state.value = runCatching {
                FirebaseFunctions.getInstance().getHttpsCallable("restoreChild").callSafely(name = "restoreChild", data = data)
            }.fold(
                onSuccess = { r -> ReconnectState.Success(restoreWaitMinutes(r.getData(), System.currentTimeMillis())) },
                onFailure = {
                    runCatching { e2eeManager.cancelRingHandoff(oldChildId, me) }
                    ReconnectState.Error(serverWords(it) ?: it.message ?: str(R.string.pc_couldnt_restore_this_phone))
                },
            )
        }
    }

    fun clear() { _state.value = ReconnectState.Idle }

    /** Children with a restore waiting for the other parents (cancellable). */
    val pendingRestores: StateFlow<Set<String>> = children
        .map { list -> list.map { it.childId } }
        .distinctUntilChanged()
        .flatMapLatest { ids ->
            if (ids.isEmpty()) flowOf(emptySet())
            else combine(ids.map { id -> observePendingRestore(id) }) { flags -> flaggedIds(ids, flags) }
        }
        .stateIn(scope, SharingStarted.WhileSubscribed(5_000), emptySet())

    private fun observePendingRestore(childId: String) = callbackFlow {
        val reg = FirebaseFirestore.getInstance()
            .collection("pendingRestores").document(childId)
            .addSnapshotListener { snap, err -> trySend(err == null && snap?.exists() == true) }
        awaitClose { reg.remove() }
    }

    fun cancel(childId: String) {
        scope.launch {
            _state.value = runCatching {
                FirebaseFunctions.getInstance().getHttpsCallable("cancelRestore")
                    .callSafely(name = "cancelRestore", data = hashMapOf("childId" to childId))
            }.fold(
                onSuccess = { ReconnectState.Idle },
                onFailure = { ReconnectState.Error(serverWords(it) ?: it.message ?: str(R.string.pc_couldnt_cancel_restore)) },
            )
        }
    }
}
