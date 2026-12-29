package com.shahaabapps.watchdog.feature.focus

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.firebase.child.ChildRepository
import com.shahaabapps.core.firebase.focus.FocusRepository
import com.shahaabapps.core.firebase.rules.AppRulesRepository
import com.shahaabapps.core.firebase.tracking.ChildTimeZoneRepository
import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.core.model.InstalledApp
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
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

    fun setZone(zoneId: String) {
        viewModelScope.launch { timeZoneRepository.setZone(childId, zoneId) }
    }

    fun save(settings: FocusSettings) {
        if (read.value?.settings == null) return
        viewModelScope.launch {
            focusRepository.save(childId, settings)
        }
    }
}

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
