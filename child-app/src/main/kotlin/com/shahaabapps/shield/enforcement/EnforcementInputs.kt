package com.shahaabapps.shield.enforcement

import com.shahaabapps.core.model.AppRule
import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.core.model.InstallGuard
import com.shahaabapps.core.model.MultiWindowBlock

/**
 * What enforcement decides on: the parent's rules (with this phone's own
 * restrictions on top), settings and approvals, as [EnforcementService]'s
 * listeners last saw them. Shared by the service's collaborators.
 */
internal class EnforcementInputs {
    @Volatile var rulesByPackage: Map<String, AppRule> = emptyMap()

    @Volatile var pendingPackages: Set<String> = emptySet()

    // Only enforce while the device is supervised (linked to a parent).
    @Volatile var supervised: Boolean = false

    @Volatile var focus: FocusSettings = FocusSettings()

    /** Apps that must keep working during a focus window (home, phone, system UI). */
    @Volatile var focusExempt: Set<String> = emptySet()

    @Volatile var installGuard: InstallGuard = InstallGuard()

    /** Parent's "Block pop-up and split-screen view" (cached locally for offline use). */
    @Volatile var multiWindowBlock: MultiWindowBlock = MultiWindowBlock.OFF

    /** Temporary parent-approved exceptions, recomputed from the requests feed. */
    @Volatile var grants: GrantWindows = GrantWindows.NONE

    @Volatile var lastForegroundPackage: String? = null
}
