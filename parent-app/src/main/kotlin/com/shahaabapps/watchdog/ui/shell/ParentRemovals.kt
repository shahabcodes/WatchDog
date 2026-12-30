package com.shahaabapps.watchdog.ui.shell

import androidx.lifecycle.ViewModel
import com.shahaabapps.core.firebase.child.ChildRepository
import com.shahaabapps.core.firebase.child.ParentRemoval
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import javax.inject.Inject

/**
 * The parents whose removal waits for a yes on a child's phone, for the note on Family. It only
 * reads: the wait is the child's to end, with a yes or a no, or it runs out by itself.
 */
@HiltViewModel
class ParentRemovalsViewModel @Inject constructor(
    private val childRepository: ChildRepository,
) : ViewModel() {

    /** Who is waiting to be removed across [phoneIds] (every device of the family), each once. */
    fun waiting(phoneIds: List<String>): Flow<List<String>> {
        if (phoneIds.isEmpty()) return flowOf(emptyList())
        val perPhone = phoneIds.map { id ->
            childRepository.observeParentRemovals(id).catch { emit(emptyList()) }.onStart { emit(emptyList()) }
        }
        return combine(perPhone) { waitingParents(it.toList()) }
    }
}

/** The parents in [removals], by email, each once and in the order first seen; one with no email is left out. */
internal fun waitingParents(removals: List<List<ParentRemoval>>): List<String> =
    removals.flatten().distinctBy { it.parentId }.map { it.email }.filter { it.isNotBlank() }.distinct()

/** How long a removal waits for the child's phone at most, as the server keeps it. */
internal const val REMOVAL_WAIT_HOURS = 24
