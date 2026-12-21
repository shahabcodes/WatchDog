package com.shahaabapps.shield.enforcement

import com.shahaabapps.core.model.InstallGuard

/** Whether the install guard keeps an installed app closed. */
internal object InstallGuardLaunch {

    /**
     * @param guard the parent's policy, which already blocks this app's package.
     * @param sideloaded the app didn't come from the Play Store.
     * @param installedAt when it was first installed (0 = unknown).
     * @param allowOnlySince when "only listed apps may be sideloaded" came on (0 = never seen).
     */
    fun keepsClosed(guard: InstallGuard, sideloaded: Boolean, installedAt: Long, allowOnlySince: Long): Boolean {
        if (!guard.enabled || !sideloaded) return false
        // Named apps: closed whenever they were sideloaded.
        if (!guard.allowlist) return true
        // "Only listed apps": every other sideloaded app would include the ones the
        // phone already had, so only those installed since it came on. An unknown
        // install time counts as since.
        return allowOnlySince > 0L && (installedAt == 0L || installedAt >= allowOnlySince)
    }
}
