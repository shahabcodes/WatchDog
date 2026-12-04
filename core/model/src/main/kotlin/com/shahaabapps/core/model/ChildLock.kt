package com.shahaabapps.core.model

/**
 * A restriction added on the child's own phone, in Shield. It can only make
 * things stricter: Shield enforces the parent's rules and these together,
 * whichever is stricter. The phone can only add them; only a parent can remove
 * one, from Watch Dog (`children/{childId}/childLocks`, enforced by the rules).
 */
data class ChildLock(
    val id: String = "",
    val kind: ChildLockKind = ChildLockKind.APP_BLOCK,
    val createdAtMillis: Long = 0L,
    /** The app, for the app and install kinds. */
    val packageName: String = "",
    val appLabel: String = "",
    /** [ChildLockKind.APP_LIMIT]: minutes a day. */
    val dailyLimitMinutes: Int = 0,
    /**
     * [ChildLockKind.APP_HOURS]: the app is blocked in it; [ChildLockKind.APP_ALLOWED_HOURS]:
     * only open in it; [ChildLockKind.QUIET_TIME]: all apps pause in it.
     */
    val window: TimeWindow = TimeWindow(),
    /** [ChildLockKind.PROTECTION]: which switch it turns on. */
    val protection: ProtectionLock = ProtectionLock.LOCK_SETTINGS,
    /** [ChildLockKind.QUIET_TIME]: shown as Bedtime, School or a quiet time. */
    val focusName: FocusName = FocusName.QUIET,
    /** [ChildLockKind.APP_SUPERVISE]: a screenshot in every this many seconds of use. */
    val watchEverySeconds: Int = 0,
)

enum class FocusName {
    QUIET,
    BEDTIME,
    SCHOOL,
    ;

    companion object {
        fun of(name: String?): FocusName = entries.firstOrNull { it.name == name } ?: QUIET
    }
}

enum class ChildLockKind {
    /** Block an app. */
    APP_BLOCK,
    /** A daily time limit on an app. */
    APP_LIMIT,
    /** Block an app during set hours. */
    APP_HOURS,
    /** An app only opens during set hours. */
    APP_ALLOWED_HOURS,
    /** The parents see screenshots of an app while it's used. */
    APP_SUPERVISE,
    /** Block every app (bar calls and essentials) during set hours. */
    QUIET_TIME,
    /** Stop an app being installed or updated from outside the Play Store. */
    INSTALL_BLOCK,
    /** Stop every app being installed or updated from outside the Play Store. */
    INSTALL_ALL,
    /** Turn on one of the protection switches. */
    PROTECTION,
    ;

    companion object {
        fun of(name: String?): ChildLockKind? = entries.firstOrNull { it.name == name }
    }
}

enum class ProtectionLock {
    PREVENT_UNINSTALL,
    LOCK_SETTINGS,
    BLOCK_POPUPS,
    /** Pop-up and split screen blocked during Bedtime and School. */
    BLOCK_POPUPS_FOCUS,
    BLOCK_NEW_APPS,
    /** New apps supervised (screenshots) until a parent reviews them. */
    SUPERVISE_NEW_APPS,
    ;

    companion object {
        fun of(name: String?): ProtectionLock? = entries.firstOrNull { it.name == name }
    }
}

/** Shield's rules with the phone's own restrictions added: always the stricter. */
object ChildLocks {

    private val APP_KINDS = setOf(
        ChildLockKind.APP_BLOCK, ChildLockKind.APP_LIMIT, ChildLockKind.APP_HOURS,
        ChildLockKind.APP_ALLOWED_HOURS, ChildLockKind.APP_SUPERVISE,
    )

    /** App rules: blocks, the lower limit, extra hours, and the more frequent supervision. */
    fun applyToRules(rules: List<AppRule>, locks: List<ChildLock>): List<AppRule> {
        val appLocks = locks.filter { it.packageName.isNotBlank() && it.kind in APP_KINDS }
        if (appLocks.isEmpty()) return rules
        val byPkg = LinkedHashMap<String, AppRule>()
        rules.forEach { byPkg[it.packageName] = it }
        appLocks.forEach { lock ->
            val r = byPkg[lock.packageName] ?: AppRule(packageName = lock.packageName, appLabel = lock.appLabel)
            byPkg[lock.packageName] = r.copy(
                appLabel = r.appLabel.ifBlank { lock.appLabel },
                blocked = r.blocked || lock.kind == ChildLockKind.APP_BLOCK,
                dailyLimitMinutes = if (lock.kind == ChildLockKind.APP_LIMIT && lock.dailyLimitMinutes > 0) {
                    minOf(r.dailyLimitMinutes ?: Int.MAX_VALUE, lock.dailyLimitMinutes)
                } else r.dailyLimitMinutes,
                lockedHours = if (lock.kind == ChildLockKind.APP_HOURS) r.lockedHours + lock.window else r.lockedHours,
                lockedAllowedHours = if (lock.kind == ChildLockKind.APP_ALLOWED_HOURS) {
                    r.lockedAllowedHours + lock.window
                } else r.lockedAllowedHours,
                watchEverySeconds = if (lock.kind == ChildLockKind.APP_SUPERVISE && lock.watchEverySeconds > 0) {
                    if (r.watchEverySeconds > 0) minOf(r.watchEverySeconds, lock.watchEverySeconds) else lock.watchEverySeconds
                } else r.watchEverySeconds,
                // A new restriction voids an older approval, as a parent's change does.
                updatedAtMillis = maxOf(r.updatedAtMillis, lock.createdAtMillis),
            )
        }
        return byPkg.values.toList()
    }

    /** Focus: the phone's own Bedtime, School and quiet times run alongside the parent's. */
    fun applyToFocus(focus: FocusSettings, locks: List<ChildLock>): FocusSettings {
        val times = locks.filter { it.kind == ChildLockKind.QUIET_TIME }
        if (times.isEmpty()) return focus
        val (school, other) = times.partition { it.focusName == FocusName.SCHOOL }
        return focus.copy(
            quietTimes = focus.quietTimes + other.map { it.window.toFocusWindow() },
            schoolTimes = focus.schoolTimes + school.map { it.window.toFocusWindow() },
        )
    }

    /**
     * Install guard: the phone's blocked apps are blocked whatever the parent's
     * mode; "block all" allows only what the parent picked in allow-only mode.
     */
    fun applyToGuard(guard: InstallGuard, locks: List<ChildLock>): InstallGuard {
        val pkgs = locks.filter { it.kind == ChildLockKind.INSTALL_BLOCK && it.packageName.isNotBlank() }
            .map { it.packageName }.distinct()
        if (locks.any { it.kind == ChildLockKind.INSTALL_ALL }) {
            val allowed = if (guard.enabled && guard.allowlist) guard.packages else emptyList()
            return InstallGuard(enabled = true, allowlist = true, packages = allowed - pkgs.toSet())
        }
        if (pkgs.isEmpty()) return guard
        return when {
            !guard.enabled -> InstallGuard(enabled = true, allowlist = false, packages = pkgs)
            // Only listed apps may be sideloaded: taking one off the list blocks it.
            guard.allowlist -> guard.copy(packages = guard.packages - pkgs.toSet())
            else -> guard.copy(packages = (guard.packages + pkgs).distinct())
        }
    }

    /** Protection: each switch the phone turned on stays on. */
    fun applyToProtection(p: ProtectionSettings, locks: List<ChildLock>): ProtectionSettings {
        val on = locks.filter { it.kind == ChildLockKind.PROTECTION }.map { it.protection }.toSet()
        if (on.isEmpty()) return p
        return p.copy(
            uninstallBlocked = p.uninstallBlocked || ProtectionLock.PREVENT_UNINSTALL in on,
            lockSettings = p.lockSettings || ProtectionLock.LOCK_SETTINGS in on,
            multiWindowBlock = when {
                ProtectionLock.BLOCK_POPUPS in on -> MultiWindowBlock.ALWAYS
                ProtectionLock.BLOCK_POPUPS_FOCUS in on && p.multiWindowBlock == MultiWindowBlock.OFF -> MultiWindowBlock.FOCUS
                else -> p.multiWindowBlock
            },
            blockNewApps = p.blockNewApps || ProtectionLock.BLOCK_NEW_APPS in on || ProtectionLock.SUPERVISE_NEW_APPS in on,
            newAppsBlocked = (p.blockNewApps && p.newAppsBlocked) || ProtectionLock.BLOCK_NEW_APPS in on,
        )
    }

    /** A title and a line of detail, the same in Shield and Watch Dog. */
    fun describe(lock: ChildLock): Pair<String, String> {
        val app = lock.appLabel.ifBlank { lock.packageName }
        val hours = "${clock(lock.window.startMinuteOfDay)} – ${clock(lock.window.endMinuteOfDay)}, ${daysLabel(lock.window.daysOfWeek)}"
        return when (lock.kind) {
            ChildLockKind.APP_BLOCK -> "Block $app" to "Always blocked"
            ChildLockKind.APP_LIMIT -> "Limit $app" to "${minutesLabel(lock.dailyLimitMinutes)} a day"
            ChildLockKind.APP_HOURS -> "Block $app at set hours" to hours
            ChildLockKind.APP_ALLOWED_HOURS -> "$app only at set hours" to "Open $hours"
            ChildLockKind.APP_SUPERVISE -> "Supervise $app" to "Screenshots ${watchLabel(lock.watchEverySeconds)} while it's used"
            ChildLockKind.QUIET_TIME -> when (lock.focusName) {
                FocusName.BEDTIME -> "Bedtime"
                FocusName.SCHOOL -> "School"
                FocusName.QUIET -> "Quiet time"
            } to "All apps pause except calls: $hours"
            ChildLockKind.INSTALL_BLOCK -> "Block installing $app" to "Not from outside the Play Store, updates included"
            ChildLockKind.INSTALL_ALL -> "Stop new apps from outside the Play Store" to
                "No app can be installed or updated from outside the Play Store"
            ChildLockKind.PROTECTION -> when (lock.protection) {
                ProtectionLock.PREVENT_UNINSTALL -> "Prevent uninstall" to "Shield can't be removed without the parent's PIN"
                ProtectionLock.LOCK_SETTINGS -> "Lock Shield's settings" to "The Settings pages that switch Shield off stay closed"
                ProtectionLock.BLOCK_POPUPS -> "Block pop-up and split screen" to "Always, any app"
                ProtectionLock.BLOCK_POPUPS_FOCUS -> "Block pop-up and split screen" to "During Bedtime and School"
                ProtectionLock.BLOCK_NEW_APPS -> "Block new apps" to "New apps stay blocked until a parent allows them"
                ProtectionLock.SUPERVISE_NEW_APPS -> "Supervise new apps" to "Screenshots of new apps until a parent reviews them"
            }
        }
    }

    /** Supervision choices, as Watch Dog offers them. */
    val WATCH_OPTIONS = listOf(300, 60, 30, 15)

    fun watchLabel(seconds: Int): String = when {
        seconds >= 120 -> "every ${seconds / 60} min"
        seconds >= 60 -> "once a minute"
        else -> "${60 / seconds.coerceAtLeast(1)} a minute"
    }

    fun minutesLabel(minutes: Int): String = when {
        minutes < 60 -> "$minutes min"
        minutes % 60 == 0 -> "${minutes / 60} h"
        else -> "${minutes / 60} h ${minutes % 60} min"
    }

    fun clock(minuteOfDay: Int): String {
        val h = (minuteOfDay / 60) % 24
        val m = minuteOfDay % 60
        val h12 = if (h % 12 == 0) 12 else h % 12
        return "%d:%02d %s".format(h12, m, if (h < 12) "AM" else "PM")
    }

    fun daysLabel(days: Set<Int>): String = when {
        days.size == 7 -> "every day"
        days == setOf(1, 2, 3, 4, 5) -> "weekdays"
        days == setOf(6, 7) -> "weekends"
        else -> {
            val names = listOf("", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
            days.sorted().joinToString(", ") { names.getOrElse(it) { "" } }
        }
    }

    private fun TimeWindow.toFocusWindow() = FocusWindow(
        enabled = true,
        startMinute = startMinuteOfDay,
        endMinute = endMinuteOfDay % 1440,
        days = daysOfWeek,
    )
}
