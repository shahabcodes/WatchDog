package com.shahaabapps.watchdog.feature.find

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.firebase.child.ChildRepository
import com.shahaabapps.core.firebase.rules.AppRulesRepository
import com.shahaabapps.core.model.InstalledApp
import com.shahaabapps.watchdog.feature.kids.KidView
import com.shahaabapps.watchdog.feature.kids.groupKids
import com.shahaabapps.watchdog.feature.kids.phoneLabel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** One device of a child, and the apps it reported. [device] is its own name ("Pixel 7a"), "" for a child with one device. */
internal data class PhoneApps(
    val phoneId: String,
    val kidKey: String,
    val kidName: String,
    val apps: List<InstalledApp>,
    val device: String = "",
)

/** An app found by name, on the device its rule page opens for. [device] is "" for a child with one device. */
internal data class FoundApp(
    val label: String,
    val packageName: String,
    val icon: String?,
    val phoneId: String,
    val kidName: String,
    val device: String = "",
)

/** How many app rows show at most. */
internal const val MAX_FOUND_APPS = 8

/** One letter would list half the phone. */
private const val MIN_TYPED = 2

private const val STARTS_NAME = 0
private const val STARTS_WORD = 1
private const val INSIDE = 2

/**
 * The apps whose name holds [query] (any case; Arabic as typed), once for each
 * device that has it: a time limit counts on each device by itself, so a child
 * with the app on two devices gets a row for each, opening that device's rule
 * page. Names that start with it come first.
 */
internal fun huntApps(query: String, phones: List<PhoneApps>, limit: Int = MAX_FOUND_APPS): List<FoundApp> {
    val typed = query.trim()
    if (typed.length < MIN_TYPED) return emptyList()
    val seen = HashSet<Pair<String, String>>()
    return phones
        .flatMap { phone ->
            phone.apps
                .filter { it.label.contains(typed, ignoreCase = true) && seen.add(phone.phoneId to it.packageName) }
                .map { FoundApp(it.label.trim(), it.packageName, it.icon, phone.phoneId, phone.kidName, phone.device) }
        }
        // Stable: the same app keeps the children, and each child's devices, in the family's order.
        .sortedWith(compareBy<FoundApp> { nameRank(it.label, typed) }.thenBy { it.label.lowercase() })
        .take(limit)
}

private fun nameRank(label: String, typed: String): Int = when {
    label.startsWith(typed, ignoreCase = true) -> STARTS_NAME
    label.split(' ').any { it.startsWith(typed, ignoreCase = true) } -> STARTS_WORD
    else -> INSIDE
}

private data class PhoneOwner(val phoneId: String, val kidKey: String, val kidName: String, val device: String)

/** Each device with its child; named ("Pixel 7a") only when the child has more than one. */
private fun owners(kid: KidView): List<PhoneOwner> =
    kid.phones.map { PhoneOwner(it.childId, kid.key, kid.name, if (kid.merged) phoneLabel(it, kid.phones) else "") }

/**
 * The apps on every child's phone, for finding one by name. Read only while
 * "Find anything" is open, from the list each phone already reported (this
 * phone's saved copy answers first).
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class FindViewModel @Inject constructor(
    authRepository: AuthRepository,
    childRepository: ChildRepository,
    appRulesRepository: AppRulesRepository,
) : ViewModel() {

    /** Null until every phone's list has arrived: "not loaded" must not read as "no such app". */
    internal val phones: StateFlow<List<PhoneApps>?> = authRepository.currentUserId
        .flatMapLatest { uid -> if (uid == null) flowOf(emptyList()) else childRepository.observeLinkedChildren(uid) }
        .map { children -> groupKids(children).flatMap(::owners) }
        // A child's document changes with every heartbeat; the apps are asked for again only when the family changes.
        .distinctUntilChanged()
        .flatMapLatest { owners ->
            if (owners.isEmpty()) return@flatMapLatest flowOf(emptyList<PhoneApps>())
            combine(
                owners.map { owner ->
                    appRulesRepository.observeInstalledApps(owner.phoneId)
                        // A phone that cannot be read has no rows; the others still show.
                        .catch { emit(emptyList()) }
                        .map { PhoneApps(owner.phoneId, owner.kidKey, owner.kidName, it, owner.device) }
                },
            ) { it.toList() }
        }
        .map<List<PhoneApps>, List<PhoneApps>?> { it }
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), null)

    private companion object {
        const val STOP_AFTER_MS = 5_000L
    }
}
