package com.shahaabapps.shield.feature.ask

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.firebase.request.RequestRepository
import com.shahaabapps.core.model.RequestKind
import com.shahaabapps.core.model.RequestStatus
import com.shahaabapps.core.model.TimeRequest
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** The child's "ask my parent" requests (create, observe, withdraw). */
@HiltViewModel
class AskViewModel @Inject constructor(
    authRepository: AuthRepository,
    private val requestRepository: RequestRepository,
) : ViewModel() {

    private val childId: String? = authRepository.currentUserIdOrNull()

    val requests: StateFlow<List<TimeRequest>> =
        (childId?.let { requestRepository.observe(it, 30) } ?: flowOf(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** The newest still-pending ask, if any (drives the "waiting" state). */
    val pending: StateFlow<TimeRequest?> = MutableStateFlow<TimeRequest?>(null).also { flow ->
        viewModelScope.launch {
            requests.collect { list -> flow.value = list.firstOrNull { it.status == RequestStatus.PENDING } }
        }
    }

    /**
     * The newest ask, when the parent answered it "Not now" in the last few hours,
     * so Home can say so kindly instead of leaving the child waiting.
     */
    val recentNo: StateFlow<TimeRequest?> = MutableStateFlow<TimeRequest?>(null).also { flow ->
        viewModelScope.launch {
            requests.collect { list ->
                flow.value = list.firstOrNull()?.takeIf {
                    it.status == RequestStatus.DENIED &&
                        System.currentTimeMillis() - it.respondedAtMillis < NOT_NOW_SHOWN_MS
                }
            }
        }
    }

    private val _granted = MutableStateFlow<TimeRequest?>(null)

    /**
     * An ask a parent has just said yes to (or time they gave unasked), for Home to show once.
     * Reading only: what is allowed is decided elsewhere, from the same list.
     */
    val granted: StateFlow<TimeRequest?> = _granted

    init {
        val started = System.currentTimeMillis()
        viewModelScope.launch {
            var seen: List<TimeRequest>? = null
            // The first value is the empty list from before anything loaded.
            requests.drop(1).collect { list ->
                // A first list this late is a real change (the list was truly empty), not the first load.
                val before = seen ?: emptyList<TimeRequest>().takeIf { System.currentTimeMillis() - started > FIRST_LOAD_MS }
                newlyGranted(before, list)?.let { _granted.value = it }
                seen = list
            }
        }
    }

    fun grantShown() { _granted.value = null }

    private val _said = MutableSharedFlow<AskSaid>(extraBufferCapacity = 1)

    /** What became of an ask just sent or cancelled, for a short note on the page. */
    val said: SharedFlow<AskSaid> = _said

    private fun say(sent: AppResult<Unit>, good: AskSaid) {
        _said.tryEmit(if (sent is AppResult.Success) good else AskSaid.FAILED)
    }

    /** Ask to stay up [minutes] longer tonight: the same ask the closed-app screen sends at Bedtime. */
    fun askStayUp(minutes: Int) {
        val id = childId ?: return
        viewModelScope.launch {
            say(requestRepository.create(id, TimeRequest(kind = RequestKind.EXTEND_BEDTIME, minutes = minutes)), AskSaid.SENT)
        }
    }

    /** Ask for [minutes] more, for one app ([appPackage]) or for all apps (blank). */
    fun askMoreTime(minutes: Int, appPackage: String = "", appLabel: String = "") {
        val id = childId ?: return
        viewModelScope.launch {
            val ask = TimeRequest(kind = RequestKind.MORE_TIME, appPackage = appPackage, appLabel = appLabel, minutes = minutes)
            say(requestRepository.create(id, ask), AskSaid.SENT)
        }
    }

    fun cancel(requestId: String) {
        val id = childId ?: return
        viewModelScope.launch { say(requestRepository.cancel(id, requestId), AskSaid.CANCELLED) }
    }
}

/** How sending or cancelling an ask went. */
enum class AskSaid { SENT, CANCELLED, FAILED }

/** Longer than the first read of the asks ever takes: after it, a first list is news. */
private const val FIRST_LOAD_MS = 10_000L
