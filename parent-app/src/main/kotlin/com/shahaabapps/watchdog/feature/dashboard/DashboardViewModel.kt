package com.shahaabapps.watchdog.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.common.flow.tickerFlow
import com.shahaabapps.core.firebase.SyncStatus
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.firebase.child.ChildRepository
import com.shahaabapps.core.firebase.child.LinkOutcome
import com.shahaabapps.core.firebase.child.ParentInfo
import com.shahaabapps.core.firebase.e2ee.E2eeManager
import com.shahaabapps.core.firebase.profile.ProfileRepository
import com.shahaabapps.core.model.ChildAccount
import com.shahaabapps.core.model.PairingCodec
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.kids.BirthDateSave
import com.shahaabapps.watchdog.feature.kids.KidSync
import com.shahaabapps.watchdog.feature.kids.MergePreview
import com.shahaabapps.watchdog.feature.kids.saveBirthDate
import com.shahaabapps.watchdog.messaging.serverWords
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val childRepository: ChildRepository,
    private val e2eeManager: E2eeManager,
    syncStatus: SyncStatus,
    private val kidSync: KidSync,
    profileRepository: ProfileRepository,
) : ViewModel() {

    /** Your own profile photo, for the "You" card on Family; null when you have set none. */
    val myPhotoUrl: StateFlow<String?> = authRepository.currentUserId
        .flatMapLatest { uid ->
            if (uid == null) flowOf(null)
            else profileRepository.observeProfile(uid).map { it?.photoUrl }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Saved changes that wait for the phone to get internet back. */
    val syncPending: StateFlow<Boolean> = syncStatus.pending
    val online: StateFlow<Boolean> = syncStatus.online

    /**
     * The sign-in stopped working (ended elsewhere, password changed): nothing
     * reaches the server. Checked
     * each minute while the app is open.
     */
    val sessionExpired: StateFlow<Boolean> = tickerFlow(60_000)
        .map { authRepository.sessionValid() == false }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    init {
        // Publish this parent's E2EE public key so linked children can wrap their
        // data key for it, for every account signed in on this phone (signing out
        // removes it, so a second account signed in later must publish too).
        // Idempotent; safe on every launch.
        viewModelScope.launch {
            // Sign-out in between counts: the same parent signing back in on this
            // phone must publish again (signing out deleted this phone's key, and
            // without it the child can't share data with it).
            authRepository.currentUserId.distinctUntilChanged().filterNotNull().collect { uid ->
                runCatching { e2eeManager.publishParentKey(uid) }
            }
        }
    }

    /**
     * The linked children, or null until the first snapshot for the current user.
     * [children] and [loading] both come from this one subscription: as two
     * separate ones, "loading" could end a moment before the list arrived, so the
     * shell briefly showed "Add a child" (which asks for the camera) to a parent
     * who has children.
     */
    val childrenOrNull: StateFlow<List<ChildAccount>?> = authRepository.currentUserId
        .flatMapLatest { uid ->
            if (uid == null) flowOf(null)
            else childRepository.observeLinkedChildren(uid)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null,
        )

    val children: StateFlow<List<ChildAccount>> = childrenOrNull
        .map { it.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** True until the first children snapshot arrives (a spinner, not "Add a child"). */
    val loading: StateFlow<Boolean> = childrenOrNull
        .map { it == null }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    private val _linkState = MutableStateFlow<LinkState>(LinkState.Idle)
    val linkState: StateFlow<LinkState> = _linkState.asStateFlow()

    fun onQrScanned(contents: String?) {
        val pairing = PairingCodec.decode(contents)
        if (pairing == null) {
            _linkState.value = LinkState.Error(str(R.string.pc_that_qr_isnt_valid))
            return
        }
        linkWith(pairing.code, pairing.childPublicKey)
    }

    fun onManualCode(code: String) = linkWith(code.trim())

    fun onImageDecodeFailed() {
        _linkState.value = LinkState.Error(str(R.string.pc_no_qr_in_image))
    }

    private fun linkWith(code: String, childPublicKey: String? = null) {
        _linkState.value = LinkState.Linking
        viewModelScope.launch {
            _linkState.value = when (val result = childRepository.linkChild(code)) {
                is AppResult.Success -> {
                    val childId = result.data.childId
                    // Pin the child's key captured out-of-band from the QR, so this
                    // link is verified independently of the backend.
                    childPublicKey?.let { runCatching { e2eeManager.pinChildKey(childId, it) } }
                    when (result.data) {
                        is LinkOutcome.Linked -> LinkState.Success(null, childId)
                        is LinkOutcome.AwaitingApproval -> {
                            awaitApproval(childId)
                            LinkState.AwaitingApproval(childId)
                        }
                    }
                }
                is AppResult.Failure -> {
                    val message = serverWords(result.error) ?: result.error.message ?: str(R.string.p_couldnt_link_this_device)
                    // Unverified email: send the link so the parent can verify and retry.
                    if (message.startsWith("Verify your email")) runCatching { authRepository.sendEmailVerification() }
                    LinkState.Error(message)
                }
            }
        }
    }

    /** Flip to Success once the child's phone approves (the child joins our list). */
    private fun awaitApproval(childId: String) {
        viewModelScope.launch {
            val joined = children.map { list -> list.any { it.childId == childId } }
            val uid = authRepository.currentUserIdOrNull()
            // true = approved, false = the child tapped Deny, null = no answer in time.
            val answer: Boolean? = withTimeoutOrNull(APPROVAL_WAIT_MS) {
                val answered = if (uid == null) emptyFlow() else
                    childRepository.observeOwnParentRequest(childId, uid)
                        .dropWhile { !it } // until it's been seen waiting
                        .filter { !it }
                        .map {
                            // Gone either way: approval also adds us to the child, a
                            // moment later. No join within a few seconds means Deny.
                            withTimeoutOrNull(DENY_SETTLE_MS) { joined.first { j -> j } } ?: false
                        }
                merge(joined.filter { it }, answered).first()
            }
            val state = _linkState.value
            if (state is LinkState.AwaitingApproval && state.childId == childId) {
                _linkState.value = approvalOutcome(answer, childId)
            }
        }
    }

    private val _verifyState = MutableStateFlow<VerifyState>(VerifyState.Idle)
    val verifyState: StateFlow<VerifyState> = _verifyState.asStateFlow()

    /** Returns whether [childId]'s key has been pinned (verified out-of-band). */
    fun keyVerified(childId: String): Flow<Boolean> =
        e2eeManager.observeChildKeyVerified(childId).map { it != null }

    /**
     * Re-scan flow for an already-linked child: pins the key from the QR without
     * re-linking (the child is no longer in pairing mode). [expectedChildId], when
     * given, guards against scanning the wrong device's code.
     */
    fun verifyKeyFromQr(contents: String?, expectedChildId: String? = null) {
        val pairing = PairingCodec.decode(contents)
        val key = pairing?.childPublicKey
        val problem = verifyQrProblem(pairing, expectedChildId)
        if (problem != null || pairing == null || key == null) {
            _verifyState.value = VerifyState.Error(problem.orEmpty())
            return
        }
        viewModelScope.launch {
            runCatching { e2eeManager.pinChildKey(pairing.childId, key) }
                .onSuccess { _verifyState.value = VerifyState.Success }
                .onFailure { _verifyState.value = VerifyState.Error(str(R.string.pc_couldnt_verify_try_again)) }
        }
    }

    fun clearVerifyState() { _verifyState.value = VerifyState.Idle }

    private val _reconcileBusy = MutableStateFlow(false)
    val reconcileBusy: StateFlow<Boolean> = _reconcileBusy.asStateFlow()

    /**
     * Manually reconcile the E2EE secure link for [childId]: drop the cached key
     * and ask the child to re-wrap its data key for this device now. Fixes a
     * "can't see location/history" stall after this device's key rotated.
     */
    fun reconcileSecureLink(childId: String) {
        val parentId = authRepository.currentUserIdOrNull() ?: return
        if (_reconcileBusy.value) return
        viewModelScope.launch {
            _reconcileBusy.value = true
            runCatching { e2eeManager.reconcileAsParent(childId, parentId) }
            delay(RECONCILE_SPINNER_MS)
            _reconcileBusy.value = false
        }
    }

    /** True once after a 2FA backup-code sign-in (which turned 2FA off). */
    fun consumeBackupCodeSignInNotice(): Boolean = authRepository.consumeBackupCodeSignInNotice()

    fun clearLinkState() {
        _linkState.value = LinkState.Idle
    }

    /** True while signing out (network clean-up), for the "Signing out…" overlay. */
    val signingOut: StateFlow<Boolean> = authRepository.signingOut

    /** Signs the parent out; the app returns to the auth flow. */
    fun signOut() {
        viewModelScope.launch { authRepository.signOut() }
    }

    // ---- One child, several phones ------------------------------------------

    private val _mergePreview = MutableStateFlow<MergePreview?>(null)
    /** What the merge being set up would replace on the other phones (null while counting). */
    val mergePreview: StateFlow<MergePreview?> = _mergePreview.asStateFlow()
    private var previewJob: Job? = null

    fun loadMergePreview(keepFrom: String, others: List<String>) {
        previewJob?.cancel()
        _mergePreview.value = null
        previewJob = viewModelScope.launch {
            _mergePreview.value = runCatching { kidSync.preview(keepFrom, others) }
                .getOrDefault(MergePreview())
        }
    }

    private val _mergeState = MutableStateFlow<MergeState>(MergeState.Idle)
    val mergeState: StateFlow<MergeState> = _mergeState.asStateFlow()

    /** Joins phones into one child, keeping [keepFrom]'s rules. */
    fun mergePhones(keepFrom: String, others: List<String>, name: String) {
        if (_mergeState.value is MergeState.Working) return
        _mergeState.value = MergeState.Working
        viewModelScope.launch {
            _mergeState.value = when (val r = kidSync.merge(keepFrom, others, name)) {
                is AppResult.Success -> MergeState.Done(name)
                is AppResult.Failure -> MergeState.Error(serverWords(r.error) ?: r.error.message ?: str(R.string.pc_couldnt_merge_phones))
            }
        }
    }

    /** Takes a phone out of its child; it keeps its rules. */
    fun unmergePhone(childId: String) {
        viewModelScope.launch {
            when (val r = childRepository.unmergeChild(childId)) {
                is AppResult.Failure -> _mergeState.value = MergeState.Error(serverWords(r.error)
                    ?: r.error.message ?: str(R.string.pc_couldnt_separate_phone))
                is AppResult.Success -> Unit
            }
        }
    }

    fun clearMergeState() { _mergeState.value = MergeState.Idle }

    /** Brings a child's phones back in line (at most every 10 minutes). */
    fun repairKid(kidId: String, phones: List<String>) {
        if (phones.size < 2) return
        viewModelScope.launch { kidSync.repair(kidId, phones) }
    }

    /** Unlinks (removes) a child from this parent. */
    fun removeChild(childId: String) {
        viewModelScope.launch { childRepository.unlinkChild(childId) }
    }

    /** The "Parents" dialog for one child: who supervises it, and removals waiting on its phone. */
    data class ParentsDialog(
        val childId: String,
        val childName: String,
        val parents: List<ParentInfo>? = null,
        val pendingRemovals: Set<String> = emptySet(),
        val message: String? = null,
        val busy: Boolean = false,
    )

    private val parents = ParentsPanel(viewModelScope, childRepository)
    val parentsDialog: StateFlow<ParentsDialog?> = parents.state

    val myUid: String? get() = authRepository.currentUserIdOrNull()

    /** Every parent of this family's children, for the Family page. */
    internal val familyParents = FamilyParents(viewModelScope, childRepository, { myUid }, { authRepository.currentUserEmail() })

    /** Renames a child (all of its phones); [done] gets null on success, else why not. */
    fun renameChild(childId: String, name: String, done: (String?) -> Unit) {
        viewModelScope.launch {
            when (val r = childRepository.renameChild(childId, name.trim())) {
                is AppResult.Success -> done(null)
                // The raw error ("1 out of 2 underlying tasks failed") meant nothing to parents.
                is AppResult.Failure -> done(str(R.string.p_couldnt_save_the_name_check_your))
            }
        }
    }

    /**
     * Sets or corrects a child's date of birth on each of their devices in [phoneIds], or clears it
     * with a null [bornMillis]; [done] gets null on success, else why not. It is only shown (the age
     * beside the name).
     */
    fun setBirthDate(phoneIds: List<String>, bornMillis: Long?, done: (String?) -> Unit) {
        viewModelScope.launch {
            when (saveBirthDate(childRepository, phoneIds, bornMillis, System.currentTimeMillis())) {
                BirthDateSave.SAVED -> done(null)
                BirthDateSave.NOT_A_DATE -> done(str(R.string.pf2_that_date_cant_be_a_date_of_birth))
                BirthDateSave.FAILED -> done(str(R.string.pf2_couldnt_save_the_date_check_your))
            }
        }
    }

    fun openParents(childId: String, childName: String) = parents.open(childId, childName)

    fun closeParents() = parents.close()

    fun requestRemoval(parentId: String) = parents.requestRemoval(parentId)

    private val restore = ChildRestore(viewModelScope, authRepository, e2eeManager, children)
    val reconnectState: StateFlow<ReconnectState> = restore.state

    /**
     * Restore a reinstalled Shield as the same child: [oldChildId] is the child in
     * the list, [contents] the QR scanned on the reinstalled phone.
     */
    fun reconnectChild(oldChildId: String, contents: String?) = restore.reconnect(oldChildId, contents)

    fun clearReconnectState() = restore.clear()

    /** Children with a restore waiting for the other parents (cancellable). */
    val pendingRestores: StateFlow<Set<String>> = restore.pendingRestores

    fun cancelRestore(childId: String) = restore.cancel(childId)

    private companion object {
        const val APPROVAL_WAIT_MS = 15 * 60_000L
        /** After our request goes, how long an approval may take to show us the child. */
        const val DENY_SETTLE_MS = 8_000L

        /** How long "Connect again" stays busy, so the tap visibly does something. */
        const val RECONCILE_SPINNER_MS = 1_500L
    }
}
