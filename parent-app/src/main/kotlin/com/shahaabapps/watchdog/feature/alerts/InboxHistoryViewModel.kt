package com.shahaabapps.watchdog.feature.alerts

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.firebase.child.KidDirectory
import com.shahaabapps.core.firebase.geofence.GeofenceRepository
import com.shahaabapps.core.firebase.message.MessageRepository
import com.shahaabapps.core.firebase.request.RequestRepository
import com.shahaabapps.core.firebase.rules.AppRulesRepository
import com.shahaabapps.core.model.HomeMessage
import com.shahaabapps.core.model.InstalledApp
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.kids.deviceNameOf
import com.shahaabapps.watchdog.messaging.BellLog
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** A child as the Inbox's history reads them: who they are, and every device of theirs. */
data class HistoryKid(
    /** Seeds the child's face and colour. */
    val key: String,
    val name: String,
    val phones: List<String>,
)

/** One row of the family's history, with the child it is about. */
class FamilyRow(val row: FeedRow, val name: String, val childKey: String)

/**
 * "Earlier" in the Inbox: one history for the whole family, newest first. Each child's
 * place alerts, answered asks, messages home and closed-app attempts are read from every
 * device of theirs, and each row keeps the child it is about.
 */
@HiltViewModel
class InboxHistoryViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val geofenceRepository: GeofenceRepository,
    private val requestRepository: RequestRepository,
    private val messageRepository: MessageRepository,
    private val appRulesRepository: AppRulesRepository,
    private val kids: KidDirectory,
    private val clears: InboxClears,
) : ViewModel() {

    private val family = MutableStateFlow<List<HistoryKid>>(emptyList())

    /** The children whose history is listed. */
    fun show(children: List<HistoryKid>) {
        family.value = children.filter { it.phones.isNotEmpty() }
    }

    /** What was read for one child, or for all of them. */
    private class Read(val rows: List<FamilyRow>, val icons: Map<String, String>)

    /** Which of a child's devices a row came from ("" for a child with one). */
    private fun label(phone: String, all: List<String>): String =
        if (all.size < 2) "" else deviceNameOf(kids.labelOf(phone)).ifBlank { str(R.string.p_phone_x, all.indexOf(phone) + 1) }

    private fun placesOf(kid: HistoryKid): Flow<List<AlertItem>> = combine(
        combine(kid.phones.map { phone ->
            geofenceRepository.observeRecentEvents(phone, RECENT_EVENTS)
                .map { list -> list.map { phone to it } }
                .catch { emit(emptyList()) }
        }) { lists -> lists.toList().flatten() },
        // Places are shared by the child's devices, so the first one's list names them.
        geofenceRepository.observeGeofences(kid.phones.first()).catch { emit(emptyList()) },
    ) { events, geofences -> alertItems(events, geofences) { phone -> label(phone, kid.phones) } }

    private fun requestsOf(kid: HistoryKid): Flow<List<TimeRequest>> = combine(kid.phones.map { phone ->
        requestRepository.observe(phone)
            .map { list -> list.map { it.copy(childId = phone, phone = label(phone, kid.phones)) } }
            .catch { emit(emptyList()) }
    }) { lists -> lists.toList().flatten() }

    private fun messagesOf(kid: HistoryKid): Flow<List<HomeMessage>> = combine(kid.phones.map { phone ->
        messageRepository.observe(phone).onStart { emit(emptyList()) }.catch { emit(emptyList()) }
    }) { lists -> lists.toList().flatten() }

    /** When the child's list was last cleared, and the closed apps tried since. */
    private fun attemptsOf(kid: HistoryKid): Flow<Pair<Long, List<BellLog.Attempt>>> = BellLog.changes.map {
        val since = kid.phones.maxOf { BellLog.clearedAt(appContext, it) }
        since to BellLog.attempts(appContext, kid.phones, since)
    }

    /** The child's apps on every device (package to app), for icons and names. */
    private fun appsOf(kid: HistoryKid): Flow<Map<String, InstalledApp>> = combine(kid.phones.map { phone ->
        appRulesRepository.observeInstalledApps(phone).onStart { emit(emptyList()) }.catch { emit(emptyList()) }
    }) { lists -> lists.toList().flatten().associateBy { it.packageName } }

    private fun readOf(kid: HistoryKid): Flow<Read> = combine(
        placesOf(kid),
        requestsOf(kid),
        attemptsOf(kid),
        messagesOf(kid),
        appsOf(kid),
    ) { places, requests, (since, tried), messages, apps ->
        // An attempt whose name couldn't be read at push time is named from the app list.
        val named = tried.map { a -> if (a.label.isBlank()) a.copy(label = apps[a.appPackage]?.label.orEmpty()) else a }
        val rows = mergeHistory(places, requests, named, clearedAt = since, nowMillis = System.currentTimeMillis(), messages = messages)
        Read(rows.map { FamilyRow(it, kid.name, kid.key) }, apps.mapNotNull { (pkg, app) -> app.icon?.let { pkg to it } }.toMap())
    }

    /** Every child's history in one list, newest first; null until it has been read. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val read: Flow<Read?> = family
        .flatMapLatest { all ->
            if (all.isEmpty()) {
                flowOf(null)
            } else {
                combine(all.map(::readOf)) { parts ->
                    Read(
                        rows = parts.flatMap { it.rows }.sortedByDescending { it.row.atMillis },
                        icons = parts.fold(emptyMap<String, String>()) { icons, part -> icons + part.icons },
                    )
                }
            }
        }
        .shareIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), replay = 1)

    /**
     * The family's history: place alerts, asks already answered (what was decided and when),
     * messages home and closed-app attempts, newest first, since the last "Clear the list".
     * A list cleared a moment ago is empty at once, while its Undo is still up.
     */
    val history: StateFlow<List<FamilyRow>> = combine(read, clears.held) { all, clearedAt ->
        val rows = all?.rows.orEmpty()
        if (clearedAt == null) rows else rows.filter { it.row.atMillis > clearedAt }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), emptyList())

    /** Whether the history has really been read: before that an empty list isn't "Nothing here". */
    val loaded: StateFlow<Boolean> = read.map { it != null }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), false)

    /** Icons of the apps the history is about (package to Base64 PNG). */
    val appIcons: StateFlow<Map<String, String>> = read.map { it?.icons.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), emptyMap())

    /**
     * Clears the whole family's history, on every device of every child: the list is empty at
     * once, and nothing is removed until [InboxClears.HOLD_MS] have passed, so [undoClear] brings
     * it all back. Answered asks stay on record for the child, so they're only hidden from here.
     */
    fun clearAll() = clears.hold(family.value.flatMap { it.phones })

    /** Takes back a "Clear the list" that has not been done yet. False when it already was. */
    fun undoClear(): Boolean = clears.undo()

    private companion object {
        const val RECENT_EVENTS = 50L
        const val STOP_AFTER_MS = 5_000L
    }
}
