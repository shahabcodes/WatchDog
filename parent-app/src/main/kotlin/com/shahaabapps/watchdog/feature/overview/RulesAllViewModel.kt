package com.shahaabapps.watchdog.feature.overview

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.firebase.child.ChildRepository
import com.shahaabapps.core.firebase.focus.FocusRepository
import com.shahaabapps.core.firebase.installguard.InstallGuardRepository
import com.shahaabapps.core.firebase.protection.ProtectionRepository
import com.shahaabapps.core.firebase.rules.AppRulesRepository
import com.shahaabapps.core.firebase.tracking.ChildTimeZoneRepository
import com.shahaabapps.core.model.AlertSettings
import com.shahaabapps.core.model.FocusWindow
import com.shahaabapps.core.model.InstallGuard
import com.shahaabapps.core.model.InstalledApp
import com.shahaabapps.core.model.MultiWindowBlock
import com.shahaabapps.core.model.ProtectionSettings
import com.shahaabapps.core.ui.components.OkToasts
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.focus.ChildZones
import com.shahaabapps.watchdog.feature.focus.FocusKind
import com.shahaabapps.watchdog.feature.focus.isLongWindow
import com.shahaabapps.watchdog.feature.focus.switchedWords
import com.shahaabapps.watchdog.feature.focus.windowOf
import com.shahaabapps.watchdog.feature.focus.withWindowSwitched
import com.shahaabapps.watchdog.feature.kids.ChildChoice
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

/**
 * Rules for every child at once ("Both", "Everyone"). It reads each child's
 * settings through the repositories the one-child pages read, and a change is
 * written to each child in turn through the same save those pages use: one
 * child after the other, each from that child's own saved settings read again
 * just before, so only the changed setting is replaced. What could not be
 * saved is told by name in [outcome]; nothing is ever reported as saved that
 * was not.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class RulesAllViewModel @Inject constructor(
    private val focusRepository: FocusRepository,
    private val protectionRepository: ProtectionRepository,
    private val installGuardRepository: InstallGuardRepository,
    private val timeZoneRepository: ChildTimeZoneRepository,
    private val childRepository: ChildRepository,
    private val appRulesRepository: AppRulesRepository,
) : ViewModel() {

    private val watched = MutableStateFlow<List<ChildChoice>>(emptyList())

    /** The children Rules is shown for; fewer than two is nobody. */
    fun watch(children: List<ChildChoice>) {
        watched.value = children
    }

    /**
     * Every child's saved settings, or null until all of them have really been
     * read: nothing is shown as off, or as the same for all, before that.
     */
    internal val children: StateFlow<List<AllChild>?> = watched
        .flatMapLatest { kids -> if (kids.size < BOTH) flowOf(null) else readAll(kids) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), null)

    /** The apps on the children's phones, each once, for the apps that stay open and the downloaded-files list. */
    val apps: StateFlow<List<InstalledApp>> = watched
        .flatMapLatest { kids ->
            if (kids.size < BOTH) {
                flowOf(emptyList<InstalledApp>())
            } else {
                combine(kids.map { appRulesRepository.observeInstalledApps(it.id).catch { emit(emptyList()) } }) { unionApps(it.toList()) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

    private val told = MutableStateFlow<AllOutcome?>(null)

    /** The last change that did not reach every child, until [clearOutcome]. */
    internal val outcome: StateFlow<AllOutcome?> = told.asStateFlow()

    fun clearOutcome() {
        told.value = null
    }

    /** One change at a time: a second one waits, and then starts from what the first one saved. */
    private val turn = Mutex()

    private fun readAll(kids: List<ChildChoice>): Flow<List<AllChild>?> = flow {
        emit(null)
        // A read that fails ends without an answer: the page keeps saying it is reading, never a guess.
        emitAll(combine(kids.map { oneChild(it).catch { } }) { it.toList() })
    }

    private fun oneChild(kid: ChildChoice): Flow<AllChild> = combine(
        focusRepository.observeSaved(kid.id),
        protectionRepository.observe(kid.id),
        protectionRepository.observeAlerts(kid.id),
        installGuardRepository.observe(kid.id),
        zonesOf(kid.id),
    ) { focus, protection, alerts, guard, zones -> AllChild(kid.id, kid.name, focus, protection, alerts, guard, zones) }

    /** A child's home zone (the parent's choice, else what the phone reports it uses) and the phone's zone. */
    private fun zonesOf(childId: String): Flow<ChildZones> = combine(
        timeZoneRepository.observe(childId),
        childRepository.observeChild(childId),
    ) { parentZone, child ->
        val guard = child?.device?.guard
        ChildZones(home = parentZone ?: guard?.homeZone.orEmpty(), phone = guard?.phoneZone.orEmpty())
    }

    /**
     * Runs [write] for each child in turn and tells, by name, whose change was
     * not saved. A [write] that answers null could not be made at all (the
     * child's settings could not be read just now, or cannot be opened on this
     * phone): nothing was written for that child, and they are named too.
     * When it reached every child, [note] is said at the foot of the page ("Saved", when it is null).
     */
    private fun each(note: (() -> String)? = null, write: suspend (ChildChoice) -> AppResult<Unit>?) {
        val kids = watched.value
        if (kids.size < BOTH) return
        viewModelScope.launch {
            turn.withLock {
                val saved = mutableListOf<String>()
                val failed = mutableListOf<String>()
                for (kid in kids) {
                    if (write(kid) is AppResult.Success) saved += kid.name else failed += kid.name
                }
                if (failed.isNotEmpty()) {
                    told.value = AllOutcome(saved, failed)
                } else {
                    OkToasts.show(note?.invoke() ?: str(R.string.pw_saved))
                }
            }
        }
    }

    /** What is saved for a child right now, or null when it did not answer in time. */
    private suspend fun <T : Any> fresh(read: Flow<T?>): T? = withTimeoutOrNull(READ_MS) { read.catch { }.firstOrNull() }

    /** Bedtime or School switched for every child, each as their own page would switch it. */
    fun switchWindow(kind: FocusKind, on: Boolean) = each({ switchedForAll(kind, on, watched.value.size) }) { kid ->
        fresh(focusRepository.observeSaved(kid.id))?.let { focusRepository.save(kid.id, withWindowSwitched(it, kind, on)) }
    }

    /**
     * The page of one window saved for every child: the hours, the days and the
     * switch as [edited]; of the apps that stay open, only the ones tapped since [shown].
     */
    fun saveWindow(kind: FocusKind, shown: FocusWindow, edited: FocusWindow) = each { kid ->
        fresh(focusRepository.observeSaved(kid.id))?.let { focusRepository.save(kid.id, focusFor(it, kind, shown, edited)) }
    }

    /** One part of Protection changed for every child; the rest of each child's settings is sent as it is saved. */
    private fun protect(
        newPin: String? = null,
        note: (() -> String)? = null,
        change: (ProtectionSettings) -> ProtectionSettings,
    ) = each(note) { kid ->
        fresh(protectionRepository.observe(kid.id))?.let { own ->
            val next = change(own)
            protectionRepository.save(
                childId = kid.id,
                uninstallBlocked = next.uninstallBlocked,
                blockNewApps = next.blockNewApps,
                lockSettings = next.lockSettings,
                multiWindowBlock = next.multiWindowBlock,
                newPin = newPin,
                newAppsBlocked = next.newAppsBlocked,
            )
        }
    }

    /** "Needs a PIN to remove" for every child. [newPin] is a PIN to set for each, or null to keep each child's own. */
    fun setNeedsPin(on: Boolean, newPin: String? = null) =
        protect(newPin, { pinNote(on, newPin != null) }) { it.copy(uninstallBlocked = on) }

    /** "Lock the phone settings" for every child. */
    fun setLock(on: Boolean) = protect { it.copy(lockSettings = on) }

    /** The new-apps choice for every child, as the one-child sheet saves it. */
    fun setNewApps(block: Boolean, closed: Boolean) = protect {
        it.copy(blockNewApps = block, newAppsBlocked = if (block) closed else it.newAppsBlocked)
    }

    /** The pop-ups choice for every child. */
    fun setPopups(block: MultiWindowBlock) = protect { it.copy(multiWindowBlock = block) }

    /** The alert switches turned between [shown] and [edited], for every child; their other alerts stay. */
    fun setAlerts(shown: AlertSettings, edited: AlertSettings) = each { kid ->
        fresh(protectionRepository.observeAlerts(kid.id))?.let { own ->
            val next = alertsFor(own, shown, edited)
            if (next == own) AppResult.Success(Unit) else protectionRepository.saveAlerts(kid.id, next)
        }
    }

    /** The home time zone for every child. */
    fun setZone(zoneId: String) = each { kid -> timeZoneRepository.setZone(kid.id, zoneId) }

    /** One change to the downloaded-files policy, made to each child's own policy. */
    fun setGuard(change: (InstallGuard) -> InstallGuard) = each { kid ->
        fresh(installGuardRepository.observe(kid.id))?.let { own ->
            val next = change(own)
            if (next == own) AppResult.Success(Unit) else installGuardRepository.setGuard(kid.id, next)
        }
    }

    private companion object {
        /** How long the reads stay open after the page is left. */
        const val STOP_MS = 5_000L

        /** How long one child's settings may take to be read before a save: no answer means no save, never a guess. */
        const val READ_MS = 8_000L
    }
}

/**
 * Bedtime or School as it would be after the switch, for the children it would
 * close most of the day: asked about once, with their names, before anything is saved.
 */
internal fun longAfterSwitch(children: List<AllChild>, kind: FocusKind, on: Boolean): List<Pair<String, FocusWindow>> =
    children.mapNotNull { kid ->
        val after = kid.focus?.let { windowOf(withWindowSwitched(it, kind, on), kind) }
        after?.takeIf { isLongWindow(it) }?.let { kid.name to it }
    }

/** "Bedtime is off for both" / "School is on for everyone": what is said once the switch reached every child. */
internal fun switchedForAll(kind: FocusKind, on: Boolean, children: Int): String = switchedWords(
    name = str(if (kind == FocusKind.Bedtime) R.string.p_bedtime else R.string.p_school),
    on = on,
    who = str(if (children == BOTH) R.string.py_both_lower else R.string.pb_everyone),
)

/** What is said after "Needs a PIN to remove" is saved: as the one-child page says it. */
private fun pinNote(on: Boolean, newPin: Boolean): String = when {
    newPin -> str(R.string.pw_pin_saved_write_it_down)
    !on -> str(R.string.pw_anyone_can_remove_okiddo_kids_now)
    else -> str(R.string.pw_saved)
}
