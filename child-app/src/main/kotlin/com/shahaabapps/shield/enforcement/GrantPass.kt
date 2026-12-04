package com.shahaabapps.shield.enforcement

import android.content.Context
import com.shahaabapps.core.model.DevicePermissions

/**
 * A short pass through "Lock Shield's settings" for the one page that grants a
 * permission the parent asked for. With the lock on, the page Shield itself opened
 * (e.g. All files access, which install blocking needs) was bounced because it
 * names Shield, so the request could never be granted.
 *
 * The pass lasts [PASS_MS], only while that permission is still missing, and only
 * for a page that looks like that permission's grant page: never App info (Force
 * stop / Uninstall) or a page that turns something off. Once granted, the lock
 * applies again (the same page could then take the permission back).
 */
object GrantPass {
    private const val PREFS = "grant_pass"
    private const val PASS_MS = 90_000L

    /** Shield opened [permission]'s settings page for the child. */
    fun open(context: Context, permission: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("perm", permission)
            .putLong("until", System.currentTimeMillis() + PASS_MS)
            .apply()
    }

    /** Whether the Settings page with [text] may stay open under the lock. */
    fun allows(context: Context, text: String): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val perm = prefs.getString("perm", null) ?: return false
        if (System.currentTimeMillis() > prefs.getLong("until", 0L)) return false
        return when (pageCheck(perm, text) { runCatching { ChildPermissions.snapshot(context) }.getOrNull() }) {
            PageCheck.ALLOW -> true
            PageCheck.DENY -> false
            PageCheck.GRANTED -> {
                prefs.edit().clear().apply()
                false
            }
        }
    }

    /** What the pass says about one Settings page. */
    internal enum class PageCheck {
        /** Not that permission's grant page (or an unknown one): the lock applies. */
        DENY,

        /** The grant page, and the permission is still missing: it may stay open. */
        ALLOW,

        /** The permission is granted now: the pass ends and the lock applies again. */
        GRANTED,
    }

    /**
     * Whether a Settings page showing [text] may stay open for the pass for
     * [perm]. [permissions] (read only when the page matches) gives the phone's
     * current grants, or null when they can't be read.
     */
    internal fun pageCheck(perm: String, text: String, permissions: () -> DevicePermissions?): PageCheck {
        val t = text.lowercase()
        // App info and switch-off pages stay locked whatever the pass.
        if (listOf("force stop", "uninstall", "deactivate", "clear data", "clear storage").any { it in t }) return PageCheck.DENY
        val cues = when (perm) {
            "storage" -> listOf("all files", "manage all files", "management of all files")
            "notifications" -> listOf("notification")
            "battery" -> listOf("background", "battery")
            "fullScreenAlarm" -> listOf("full screen", "full-screen")
            "usageAccess" -> listOf("usage")
            "location" -> listOf("allow all the time")
            else -> return PageCheck.DENY
        }
        if (cues.none { it in t }) return PageCheck.DENY
        val p = permissions() ?: return PageCheck.DENY
        val missing = when (perm) {
            "storage" -> !p.storageAccess
            "notifications" -> !p.notifications
            "battery" -> !p.batteryUnrestricted
            "fullScreenAlarm" -> !p.fullScreenAlarm
            "usageAccess" -> !p.usageAccess
            "location" -> !p.locationAlways
            else -> false
        }
        return if (missing) PageCheck.ALLOW else PageCheck.GRANTED
    }
}
