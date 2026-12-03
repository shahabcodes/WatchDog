package com.shahaabapps.watchdog.feature.overview

import androidx.lifecycle.ViewModel
import com.shahaabapps.core.firebase.child.KidDirectory
import com.shahaabapps.core.firebase.request.RequestRepository
import com.shahaabapps.core.model.RequestStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import javax.inject.Inject

/**
 * How many asks wait for each child, across all of the child's phones, so the
 * child switcher can show another child's waiting ask (it showed nowhere).
 */
@HiltViewModel
class PendingAsksViewModel @Inject constructor(
    private val requests: RequestRepository,
    private val kids: KidDirectory,
) : ViewModel() {

    /** [childIds] (one phone per child, as the switcher lists them) to waiting-ask counts. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun counts(childIds: List<String>): Flow<Map<String, Int>> {
        if (childIds.isEmpty()) return flowOf(emptyMap())
        val perChild = childIds.map { id ->
            flow { emit(kids.phonesOf(id)) }.flatMapLatest { phones ->
                combine(phones.map { phone ->
                    requests.observe(phone, 30)
                        .map { list -> list.count { it.status == RequestStatus.PENDING } }
                        .onStart { emit(0) }
                }) { it.sum() }
            }.map { id to it }
        }
        return combine(perChild) { it.toMap() }
    }
}
