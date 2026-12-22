package com.shahaabapps.shield.enforcement

import android.content.Context
import com.shahaabapps.core.firebase.child.ChildRepository
import com.shahaabapps.core.firebase.protection.PendingAppsRepository
import com.shahaabapps.core.firebase.request.RequestRepository
import com.shahaabapps.core.firebase.tracking.ChildTimeZoneRepository
import com.shahaabapps.shield.feature.ask.NotNowNotifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * The listeners that keep [EnforcementInputs] (and the locally cached protection
 * settings) up to date with the parent's rules, approvals and settings.
 */
internal class EnforcementFeeds(
    private val context: Context,
    private val scope: CoroutineScope,
    private val inputs: EnforcementInputs,
    private val phoneLocks: PhoneLocks,
    private val repositories: Repositories,
    /** Rules, grants, focus or settings changed. */
    private val onBlockInputsChanged: () -> Unit,
    private val onInstallGuardChanged: () -> Unit,
    /** Tells the child what a parent changed. */
    private val ruleChanges: RuleChangeNotifier,
) {
    /** Where the parent's side of the inputs is read from (besides [PhoneLocks]). */
    class Repositories(
        val child: ChildRepository,
        val pendingApps: PendingAppsRepository,
        val requests: RequestRepository,
        val timeZone: ChildTimeZoneRepository,
    )

    /** Rules, supervision, the review list, focus, install guard and approvals. */
    fun startRuleFeeds(childId: String) {
        ruleChanges.start(childId)
        scope.launch {
            phoneLocks.appRules(childId).collectLatest { rules ->
                inputs.rulesByPackage = rules.associateBy { it.packageName }
                onBlockInputsChanged()
            }
        }
        scope.launch {
            repositories.child.observeChild(childId).collectLatest { child ->
                inputs.supervised = child?.isLinked == true
                onBlockInputsChanged()
            }
        }
        // New apps awaiting a parent's review stay blocked until a parent allows
        // them (only a parent can clear this list; the child can't).
        scope.launch {
            repositories.pendingApps.observe(childId).collectLatest { list ->
                inputs.pendingPackages = list.map { it.packageName }.toSet()
            }
        }
        scope.launch {
            phoneLocks.focus(childId).collectLatest {
                inputs.focus = it
                onBlockInputsChanged()
            }
        }
        scope.launch {
            phoneLocks.installGuard(childId).collectLatest {
                inputs.installGuard = it
                onInstallGuardChanged()
            }
        }
        // When the parent approves an ask, grant a time-boxed exception so the
        // app actually opens (otherwise it stays "off limits" despite approval).
        scope.launch {
            repositories.requests.observe(childId, RECENT_REQUESTS).collectLatest {
                inputs.grants = GrantWindows.from(it)
                onBlockInputsChanged()
                NotNowNotifier.onRequests(context, it)
            }
        }
    }

    /** The child's home time zone and the parent's protection settings. */
    fun startSettingsFeeds(childId: String) {
        // Schedules follow the child's home time zone (set by the parent), not the
        // phone's zone setting.
        scope.launch {
            repositories.timeZone.observe(childId).collectLatest { ChildZone.setParentZone(it) }
        }
        scope.launch {
            // Server-confirmed only: an error or a missing/cached doc must not turn
            // protection off (that used to drop device admin on a glitch).
            phoneLocks.protectionConfirmed(childId).collectLatest { settings ->
                ProtectionLocalStore.setBlocked(context, settings.uninstallBlocked)
                ProtectionLocalStore.setBlockNewApps(context, settings.blockNewApps)
                ProtectionLocalStore.setNewAppsBlocked(context, settings.newAppsBlocked)
                ProtectionLocalStore.setLockSettings(context, settings.lockSettings)
                ProtectionLocalStore.setMultiWindowBlock(context, settings.multiWindowBlock)
                inputs.multiWindowBlock = settings.multiWindowBlock
                onBlockInputsChanged()
                // Parent turned protection off → release device admin so the app
                // can be uninstalled again.
                if (!settings.uninstallBlocked && DeviceAdmin.isActive(context)) {
                    DeviceAdmin.remove(context)
                }
            }
        }
    }

    private companion object {
        /** How many of the latest requests the approvals (grants) are computed from. */
        const val RECENT_REQUESTS = 20L
    }
}
