package com.shahaabapps.shield.feature.rules

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.firebase.child.ChildRepository
import com.shahaabapps.core.firebase.focus.FocusRepository
import com.shahaabapps.core.firebase.geofence.GeofenceRepository
import com.shahaabapps.core.firebase.installguard.InstallGuardRepository
import com.shahaabapps.core.firebase.protection.ProtectionRepository
import com.shahaabapps.core.firebase.rules.AppRulesRepository
import com.shahaabapps.core.firebase.tracking.ChildTimeZoneRepository
import com.shahaabapps.core.firebase.tracking.TrackingRepository
import com.shahaabapps.core.model.AlertSettings
import com.shahaabapps.core.model.ChildAccount
import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.core.model.Geofence
import com.shahaabapps.core.model.InstallGuard
import com.shahaabapps.core.model.InstalledApp
import com.shahaabapps.core.model.ProtectionSettings
import com.shahaabapps.core.model.TrackingMode
import com.shahaabapps.shield.feature.loaded
import com.shahaabapps.shield.feature.retrying
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * Everything the parent set for this phone, for Shield's read-only "Rules" screen.
 * A null section hasn't loaded yet: the screen says so instead of showing it as off.
 * [appLabels] names packages (focus allowlists, install-guard lists) by their label.
 */
data class RulesState(
    val focus: FocusSettings? = null,
    val timeZone: String? = null,
    val protection: ProtectionSettings? = null,
    val alerts: AlertSettings? = null,
    val installGuard: InstallGuard? = null,
    val places: List<Geofence>? = null,
    val tracking: TrackingMode? = null,
    val appLabels: Map<String, String> = emptyMap(),
    val appIcons: Map<String, String?> = emptyMap(),
    /** How many phones of this child share these rules (1 = only this one). */
    val phones: Int = 1,
) {
    companion object {
        /** Nobody is signed in, so there is nothing to wait for: every section at its default. */
        val SignedOut = RulesState(
            focus = FocusSettings(),
            protection = ProtectionSettings(),
            alerts = AlertSettings(),
            installGuard = InstallGuard(),
            places = emptyList(),
            tracking = TrackingMode.DEFAULT,
        )
    }
}

/** Where the Rules screen's sections come from. Any of them may take a while, or fail. */
internal data class RulesSources(
    val focus: Flow<FocusSettings>,
    val timeZone: Flow<String?>,
    val protection: Flow<ProtectionSettings>,
    val alerts: Flow<AlertSettings>,
    val installGuard: Flow<InstallGuard>,
    val places: Flow<List<Geofence>>,
    val tracking: Flow<TrackingMode>,
    val apps: Flow<List<InstalledApp>>,
    val child: Flow<ChildAccount?>,
)

private data class Part1(val focus: FocusSettings?, val zone: String?, val protection: ProtectionSettings?, val alerts: AlertSettings?)

/**
 * The Rules screen's state. Each section is null until its own source answers, and
 * a source that fails is tried again (see [loaded]): it used to settle on "off"
 * for as long as the screen's view model lived.
 */
internal fun rulesState(sources: RulesSources): Flow<RulesState> {
    val first = combine(
        sources.focus.loaded(),
        sources.timeZone.retrying().onStart { emit(null) },
        sources.protection.loaded(),
        sources.alerts.loaded(),
    ) { focus, zone, protection, alerts -> Part1(focus, zone, protection, alerts) }
    val second = combine(
        first,
        sources.installGuard.loaded(),
        sources.places.loaded(),
        sources.tracking.loaded(),
        // Only names and icons: until they load, a package shows by its id.
        sources.apps.retrying().onStart { emit(emptyList()) },
    ) { p, guard, places, tracking, apps ->
        RulesState(
            focus = p.focus,
            timeZone = p.zone,
            protection = p.protection,
            alerts = p.alerts,
            installGuard = guard,
            places = places?.sortedBy { it.name.lowercase() },
            tracking = tracking,
            appLabels = apps.associate { it.packageName to it.label.ifBlank { it.packageName } },
            appIcons = apps.associate { it.packageName to it.icon },
        )
    }
    return combine(second, sources.child.retrying().onStart { emit(null) }) { state, me ->
        state.copy(phones = me?.kid?.phones?.size ?: 1)
    }
}

@HiltViewModel
class RulesViewModel @Inject constructor(
    authRepository: AuthRepository,
    focusRepository: FocusRepository,
    timeZoneRepository: ChildTimeZoneRepository,
    protectionRepository: ProtectionRepository,
    installGuardRepository: InstallGuardRepository,
    geofenceRepository: GeofenceRepository,
    trackingRepository: TrackingRepository,
    appRulesRepository: AppRulesRepository,
    childRepository: ChildRepository,
) : ViewModel() {

    private val childId: String? = authRepository.currentUserIdOrNull()

    val state: StateFlow<RulesState> = (
        if (childId == null) {
            flowOf(RulesState.SignedOut)
        } else {
            rulesState(
                RulesSources(
                    focus = focusRepository.observe(childId),
                    timeZone = timeZoneRepository.observe(childId),
                    protection = protectionRepository.observe(childId),
                    alerts = protectionRepository.observeAlerts(childId),
                    installGuard = installGuardRepository.observe(childId),
                    places = geofenceRepository.observeGeofences(childId),
                    tracking = trackingRepository.observe(childId),
                    apps = appRulesRepository.observeInstalledApps(childId),
                    child = childRepository.observeChild(childId),
                ),
            )
        }
        ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), RulesState())

    private companion object {
        const val STOP_AFTER_MS = 5_000L
    }
}
