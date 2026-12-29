package com.shahaabapps.watchdog.feature.dashboard

import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.firebase.child.ChildRepository
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.dashboard.DashboardViewModel.ParentsDialog
import com.shahaabapps.watchdog.messaging.serverWords
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** The "Parents" dialog's state and actions, for [DashboardViewModel] (runs in its [scope]). */
internal class ParentsPanel(
    private val scope: CoroutineScope,
    private val childRepository: ChildRepository,
) {
    private val _state = MutableStateFlow<ParentsDialog?>(null)
    val state: StateFlow<ParentsDialog?> = _state.asStateFlow()
    private var job: Job? = null

    fun open(childId: String, childName: String) {
        _state.value = ParentsDialog(childId, childName)
        job?.cancel()
        job = scope.launch {
            when (val r = childRepository.linkedParentInfo(childId)) {
                is AppResult.Success -> _state.value = _state.value?.copy(parents = r.data)
                is AppResult.Failure -> _state.value = _state.value?.copy(
                    parents = emptyList(), message = serverWords(r.error) ?: r.error.message ?: str(R.string.p_couldnt_load_the_parents),
                )
            }
            childRepository.observeParentRemovals(childId).collect { list ->
                _state.value = _state.value?.copy(pendingRemovals = list.map { it.parentId }.toSet())
            }
        }
    }

    fun close() {
        job?.cancel()
        _state.value = null
    }

    fun requestRemoval(parentId: String) {
        val d = _state.value ?: return
        _state.value = d.copy(busy = true, message = null)
        scope.launch {
            val r = childRepository.requestParentRemoval(d.childId, parentId)
            _state.value = _state.value?.copy(
                busy = false,
                message = when (r) {
                    is AppResult.Success -> str(R.string.p_asked_x_s_phone_to_approve_nothing, d.childName)
                    is AppResult.Failure -> serverWords(r.error) ?: r.error.message ?: str(R.string.p_couldnt_send_the_request)
                },
            )
        }
    }
}
