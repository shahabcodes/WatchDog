package com.shahaabapps.watchdog.feature.dashboard

import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.firebase.child.ChildRepository
import com.shahaabapps.core.firebase.child.ParentInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** A parent on the Family page: who, and which children (by one phone each) they look after with you. */
internal data class FamilyParent(
    val uid: String,
    val email: String,
    val me: Boolean,
    /** A phone of each child this parent looks after, in the family's order. */
    val phones: List<String>,
)

/** Every child's parents as one list, you first. Children whose parents could not be read are left out. */
internal fun mergeParents(perPhone: List<Pair<String, List<ParentInfo>>>, myUid: String?): List<FamilyParent> {
    val phones = linkedMapOf<String, MutableList<String>>()
    val emails = hashMapOf<String, String>()
    for ((phone, parents) in perPhone) {
        for (p in parents) {
            phones.getOrPut(p.uid) { mutableListOf() } += phone
            if (p.email.isNotBlank()) emails[p.uid] = p.email
        }
    }
    return phones.map { (uid, list) -> FamilyParent(uid, emails[uid].orEmpty(), uid == myUid, list) }
        .sortedByDescending { it.me }
}

/** The Family page's "Parents": loaded when the page opens, for [DashboardViewModel] (runs in its [scope]). */
internal class FamilyParents(
    private val scope: CoroutineScope,
    private val childRepository: ChildRepository,
    private val myUid: () -> String?,
    private val myEmail: () -> String?,
) {
    private val _state = MutableStateFlow<List<FamilyParent>?>(null)

    /** Null until the page asks. You alone until the others are read (and when they cannot be), never a wrong list. */
    val state: StateFlow<List<FamilyParent>?> = _state.asStateFlow()
    private var job: Job? = null
    private var loadedFor: List<String> = emptyList()

    /** [phones]: one phone of each child. */
    fun load(phones: List<String>) {
        if (phones == loadedFor) return
        loadedFor = phones
        // You are shown at once; the other parents join when the server answers.
        if (_state.value == null) {
            _state.value = listOf(FamilyParent(myUid().orEmpty(), myEmail().orEmpty(), me = true, phones = emptyList()))
        }
        job?.cancel()
        job = scope.launch {
            val lists = phones.map { phone ->
                async { (childRepository.linkedParentInfo(phone) as? AppResult.Success)?.let { phone to it.data } }
            }.awaitAll().filterNotNull()
            val merged = mergeParents(lists, myUid())
            if (merged.isNotEmpty()) _state.value = merged
        }
    }
}
