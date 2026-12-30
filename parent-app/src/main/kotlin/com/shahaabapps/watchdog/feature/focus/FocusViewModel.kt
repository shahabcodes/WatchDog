package com.shahaabapps.watchdog.feature.focus

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.firebase.child.ChildRepository
import com.shahaabapps.core.firebase.focus.FocusRepository
import com.shahaabapps.core.firebase.rules.AppRulesRepository
import com.shahaabapps.core.firebase.tracking.ChildTimeZoneRepository
import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.core.model.InstalledApp
import com.shahaabapps.core.ui.components.OkToasts
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import javax.inject.Inject

@HiltViewModel
class FocusViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val focusRepository: FocusRepository,
    appRulesRepository: AppRulesRepository,
    private val timeZoneRepository: ChildTimeZoneRepository,
    childRepository: ChildRepository,
) : ViewModel() {

    private val childId: String = checkNotNull(savedStateHandle["childId"])

    /** What the server answered: null until it has, then the times, or no times when they can't be opened here. */
    private val read: StateFlow<FocusRead?> = focusRepository.observeSaved(childId)
        .map { FocusRead(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** The saved focus times, or null until they have really been read (never shown as "off" before). */
    val settings: StateFlow<FocusSettings?> = read.map { it?.settings }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /**
     * True when the saved times are sealed and this phone can't open them yet. The
     * editor is not shown then, and nothing is saved: a save would replace the
     * child's real bedtime with the defaults.
     */
    val sealed: StateFlow<Boolean> = read.map { it != null && it.settings == null }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    /** Installed apps on the child device, for the per-window allowlist picker. */
    val installedApps: StateFlow<List<InstalledApp>> =
        appRulesRepository.observeInstalledApps(childId)
            .map { apps -> apps.sortedBy { it.label.lowercase() } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /**
     * The zone schedules follow (the parent's choice, else what Shield reports it
     * uses) and the zone the phone is set to. Either may be "" until known.
     */
    val zones: StateFlow<ChildZones> = combine(
        timeZoneRepository.observe(childId),
        childRepository.observeChild(childId),
    ) { parentZone, child ->
        val guard = child?.device?.guard
        ChildZones(
            home = parentZone ?: guard?.homeZone.orEmpty(),
            phone = guard?.phoneZone.orEmpty(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ChildZones())

    /**
     * Saves the home time zone. The note offers Undo when a parent had chosen a zone before: that one is
     * written back. With none chosen before there is nothing that could be written back, so it says "Saved".
     */
    fun setZone(zoneId: String) {
        viewModelScope.launch {
            val before = withTimeoutOrNull(ZONE_READ_MS) { timeZoneRepository.observe(childId).firstOrNull() }
            val saved = timeZoneRepository.setZone(childId, zoneId) is AppResult.Success
            val undo = before?.takeIf { it != zoneId }?.let { was -> { putZoneBack(was) } }
            tellSaved(saved, SaveNote(str(R.string.pw_saved), undo))?.let { undoNote = it }
        }
    }

    private fun putZoneBack(zoneId: String) {
        viewModelScope.launch {
            tellSaved(timeZoneRepository.setZone(childId, zoneId) is AppResult.Success, SaveNote(str(R.string.pw_put_back)))
        }
    }

    /** Saves [settings]. [note] is said once they are saved; that they were not is said either way. */
    fun save(settings: FocusSettings, note: SaveNote? = null) {
        if (read.value?.settings == null) return
        viewModelScope.launch {
            tellSaved(focusRepository.save(childId, settings) is AppResult.Success, note)?.let { undoNote = it }
        }
    }

    /** The note last put up with Undo. Its Undo saves through this model, so it goes when the model does. */
    private var undoNote: Long? = null

    override fun onCleared() {
        undoNote?.let(OkToasts::clear)
    }

    /**
     * Undo: writes the bedtime and school of [previous] back over what is saved now, and says "Put back"
     * once they are. Anything else saved since (apps closed for now) is left as it is.
     */
    fun putBack(previous: FocusSettings) {
        val now = read.value?.settings ?: return
        save(now.copy(bedtime = previous.bedtime, school = previous.school), SaveNote(str(R.string.pw_put_back)))
    }
}

/** How long the zone chosen before may take to be read; without an answer the save goes on and offers no Undo. */
private const val ZONE_READ_MS = 1_500L

/** One answer about the saved times; [settings] is null when they could not be opened on this phone. */
private data class FocusRead(val settings: FocusSettings?)

/** The child's home time zone (schedules) and the phone's current zone, as IANA ids. */
data class ChildZones(val home: String = "", val phone: String = "") {
    /** True when the phone is on a different UTC offset than home right now. */
    val away: Boolean
        get() = home.isNotBlank() && phone.isNotBlank() &&
            zoneOffset(home) != null && zoneOffset(home) != zoneOffset(phone)
}

internal fun zoneOffset(id: String): ZoneOffset? =
    runCatching { ZoneId.of(id).rules.getOffset(Instant.now()) }.getOrNull()

/** "Asia/Dubai" → "Dubai". */
fun zoneCity(id: String): String =
    (ZONE_CITY_RENAMES[id] ?: id.substringAfterLast('/')).replace('_', ' ')

/** Cities renamed since their zone id was made (phones still report the old id). */
private val ZONE_CITY_RENAMES = mapOf(
    "Asia/Calcutta" to "Kolkata", "Asia/Katmandu" to "Kathmandu", "Asia/Saigon" to "Ho Chi Minh",
    "Asia/Rangoon" to "Yangon", "Asia/Dacca" to "Dhaka", "Europe/Kiev" to "Kyiv", "Africa/Asmera" to "Asmara",
    "America/Godthab" to "Nuuk", "Asia/Ulan_Bator" to "Ulaanbaatar", "Asia/Thimbu" to "Thimphu",
)
