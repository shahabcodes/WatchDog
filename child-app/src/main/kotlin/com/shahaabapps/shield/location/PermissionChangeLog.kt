package com.shahaabapps.shield.location

import com.shahaabapps.core.common.Diag
import com.shahaabapps.core.model.DevicePermissions

/** Diagnostics: which protection/permission flags changed, and a half-hourly heartbeat. */
internal class PermissionChangeLog {
    private var lastPermFlags: Map<String, Boolean>? = null
    private var lastAliveLog = 0L

    fun log(p: DevicePermissions, battery: Int, charging: Boolean) {
        val flags = flagsOf(p)
        val before = lastPermFlags
        if (before == null) {
            Diag.info("perms", flags.entries.joinToString(" ") { "${it.key}=${it.value}" })
        } else {
            val changed = flags.filter { (k, v) -> before[k] != v }
            if (changed.isNotEmpty()) {
                val line = "changed: " + changed.entries.joinToString(" ") { "${it.key}=${it.value}" }
                if (isWeaker(changed)) Diag.warn("perms", line) else Diag.info("perms", line)
            }
        }
        lastPermFlags = flags
        val now = System.currentTimeMillis()
        if (now - lastAliveLog > ALIVE_LOG_MS) {
            lastAliveLog = now
            Diag.info("alive", "battery=$battery charging=$charging")
        }
    }

    companion object {
        private const val ALIVE_LOG_MS = 30 * 60_000L

        /** Flags whose `true` is a problem, so turning on (not off) is what weakens protection. */
        private val NOT_PROTECTIONS = setOf("powerSave", "backgroundRestricted")

        /** The logged flags, by name: `true` is the protective state except for [NOT_PROTECTIONS]. */
        fun flagsOf(p: DevicePermissions): Map<String, Boolean> = mapOf(
            "location" to p.location, "locationAlways" to p.locationAlways, "accessibility" to p.accessibility,
            "usageAccess" to p.usageAccess, "admin" to p.adminActive, "clockOk" to p.clockOk,
            "gpsGenuine" to p.gpsGenuine, "parentKeysOk" to p.parentKeysOk, "adbOff" to p.adbOff,
            "notifications" to p.notifications, "battery" to p.batteryUnrestricted,
            "locationServicesOn" to !p.locationServicesOff, "powerSave" to p.powerSaveMode,
            "backgroundRestricted" to p.backgroundRestricted,
        )

        /**
         * A warning only when a protection got weaker; battery saver and the like
         * going on and off are everyday events and buried real ones.
         */
        fun isWeaker(changed: Map<String, Boolean>): Boolean =
            changed.any { (k, v) -> v == false && k !in NOT_PROTECTIONS } ||
                changed["backgroundRestricted"] == true
    }
}
