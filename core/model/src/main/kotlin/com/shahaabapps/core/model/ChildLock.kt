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
    /** [ChildLockKind.APP_CHECK_PICTURES]: how readily a picture counts ([PictureCheck.LEVELS]). */
    val pictureLevel: Int = PictureCheck.EXPLICIT,
    /** [ChildLockKind.APP_CHECK_PICTURES]: minutes the app stays closed after a picture. */
    val holdMinutes: Int = PictureCheck.DEFAULT_HOLD,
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
    /** An app may not run in a floating player (picture-in-picture). */
    APP_NO_FLOATING,
    /** Shield checks an app's screen for explicit pictures and closes it on one. */
    APP_CHECK_PICTURES,
    /** Shield closes an app while it hides its screen, as a browser does for a private tab. */
    APP_NO_HIDDEN,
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

/** One row of an "added on the phone" list: [lock] is what applies, [ids] every restriction behind it. */
data class LockRow(val lock: ChildLock, val ids: List<String>)

/** Shield's rules with the phone's own restrictions added: always the stricter. */
object ChildLocks {
    private const val SECONDS_PER_MINUTE = DayTime.SECONDS_PER_MINUTE
    private const val MINUTES_PER_HOUR = DayTime.MINUTES_PER_HOUR
    private const val HOURS_PER_HALF_DAY = 12
    private val APP_KINDS = setOf(
        ChildLockKind.APP_BLOCK, ChildLockKind.APP_LIMIT, ChildLockKind.APP_HOURS,
        ChildLockKind.APP_ALLOWED_HOURS, ChildLockKind.APP_SUPERVISE,
        ChildLockKind.APP_NO_FLOATING, ChildLockKind.APP_CHECK_PICTURES, ChildLockKind.APP_NO_HIDDEN,
    )

    /**
     * The app kinds that say the same thing as a switch in the parent's app rule,
     * so Watch Dog shows them as that rule. Set hours aren't among them: the
     * phone's run beside the parent's ([setHours]).
     */
    private val RULE_KINDS = APP_KINDS - setOf(ChildLockKind.APP_HOURS, ChildLockKind.APP_ALLOWED_HOURS)

    /** [lock] is shown, changed and removed as part of its app's rule in Watch Dog. */
    fun inRule(lock: ChildLock): Boolean = lock.packageName.isNotBlank() && lock.kind in RULE_KINDS

    /**
     * [lock] is set hours for an app, added on the phone. They can't be a switch
     * of the parent's rule (which has one set of hours, allowed or blocked), so
     * Watch Dog shows them on the app's page beside it, with their own Remove.
     */
    fun setHours(lock: ChildLock): Boolean = lock.packageName.isNotBlank() &&
        (lock.kind == ChildLockKind.APP_HOURS || lock.kind == ChildLockKind.APP_ALLOWED_HOURS)

    /** [lock] shows on its app's page in Watch Dog: as a switch of the rule, or as the phone's set hours. */
    fun onAppPage(lock: ChildLock): Boolean = inRule(lock) || setHours(lock)

    /**
     * The parent's rules as Watch Dog shows them: with the phone's [inRule]
     * restrictions switched on in them, and the phone's [setHours] beside them
     * ([AppRule.lockedHours], [AppRule.lockedAllowedHours]).
     */
    fun shownRules(rules: List<AppRule>, locks: List<ChildLock>): List<AppRule> =
        applyToRules(rules, locks.filter(::onAppPage))

    /** App rules: blocks, the lower limit, extra hours, and the more frequent supervision. */
    fun applyToRules(rules: List<AppRule>, locks: List<ChildLock>): List<AppRule> {
        val appLocks = locks.filter { it.packageName.isNotBlank() && it.kind in APP_KINDS }
        if (appLocks.isEmpty()) return rules
        val byPkg = LinkedHashMap<String, AppRule>()
        rules.forEach { byPkg[it.packageName] = it }
        appLocks.forEach { lock ->
            val r = byPkg[lock.packageName] ?: AppRule(packageName = lock.packageName, appLabel = lock.appLabel)
            byPkg[lock.packageName] = r.withLock(lock)
        }
        return byPkg.values.toList()
    }

    private fun AppRule.withLock(lock: ChildLock): AppRule = copy(
        appLabel = appLabel.ifBlank { lock.appLabel },
        blocked = blocked || lock.kind == ChildLockKind.APP_BLOCK,
        dailyLimitMinutes = mergedLimit(dailyLimitMinutes, lock),
        lockedHours = if (lock.kind == ChildLockKind.APP_HOURS) lockedHours + lock.window else lockedHours,
        lockedAllowedHours = if (lock.kind == ChildLockKind.APP_ALLOWED_HOURS) {
            lockedAllowedHours + lock.window
        } else lockedAllowedHours,
        watchEverySeconds = mergedWatch(watchEverySeconds, lock),
        noFloating = noFloating || lock.kind == ChildLockKind.APP_NO_FLOATING,
        checkPictures = checkPictures || lock.kind == ChildLockKind.APP_CHECK_PICTURES,
        closeWhenHidden = closeWhenHidden || lock.kind == ChildLockKind.APP_NO_HIDDEN,
        // The stricter level and the longer closed time, of the rule's and the lock's.
        pictureLevel = if (lock.kind == ChildLockKind.APP_CHECK_PICTURES) {
            if (checkPictures) maxOf(pictureLevel, lock.pictureLevel) else lock.pictureLevel
        } else pictureLevel,
        pictureHoldMinutes = if (lock.kind == ChildLockKind.APP_CHECK_PICTURES) {
            if (checkPictures) maxOf(pictureHoldMinutes, lock.holdMinutes) else lock.holdMinutes
        } else pictureHoldMinutes,
        // A new restriction voids an older approval, as a parent's change does.
        updatedAtMillis = maxOf(updatedAtMillis, lock.createdAtMillis),
    )

    /** The lower of the rule's daily limit and an app-limit lock's. */
    private fun mergedLimit(current: Int?, lock: ChildLock): Int? =
        if (lock.kind == ChildLockKind.APP_LIMIT && lock.dailyLimitMinutes > 0) {
            minOf(current ?: Int.MAX_VALUE, lock.dailyLimitMinutes)
        } else current

    /** The more frequent of the rule's supervision interval and a supervise lock's. */
    private fun mergedWatch(current: Int, lock: ChildLock): Int = when {
        lock.kind != ChildLockKind.APP_SUPERVISE || lock.watchEverySeconds <= 0 -> current
        current > 0 -> minOf(current, lock.watchEverySeconds)
        else -> lock.watchEverySeconds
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

    /**
     * The restrictions as they're listed: several that say the same thing about the
     * same app (a phone can only add, so a stricter one sits beside the older one)
     * are one row, showing what applies. Hours and focus times add up, so only
     * exact repeats of those are joined.
     */
    fun rows(locks: List<ChildLock>): List<LockRow> =
        locks.groupBy { rowKey(it) }.values.map { same ->
            LockRow(same.reduce(::stricter).copy(id = same.first().id), same.map { it.id })
        }

    /** Adding [lock] would change nothing: the phone already has it, or a stricter one. */
    fun covered(lock: ChildLock, locks: List<ChildLock>): Boolean {
        fun shown(list: List<ChildLock>) = rows(list).map { it.lock.copy(id = "", createdAtMillis = 0L) }.toSet()
        return shown(locks + lock) == shown(locks)
    }

    private fun rowKey(lock: ChildLock): List<Any> = when (lock.kind) {
        ChildLockKind.INSTALL_ALL -> listOf(lock.kind)
        ChildLockKind.PROTECTION -> listOf(lock.kind, lock.protection)
        ChildLockKind.APP_HOURS, ChildLockKind.APP_ALLOWED_HOURS, ChildLockKind.QUIET_TIME ->
            listOf(lock.kind, lock.packageName, lock.window, lock.focusName)
        else -> listOf(lock.kind, lock.packageName)
    }

    /** Two restrictions of one row as one: the lower limit, the more frequent screenshots, the stricter picture check. */
    private fun stricter(a: ChildLock, b: ChildLock): ChildLock = a.copy(
        appLabel = a.appLabel.ifBlank { b.appLabel },
        createdAtMillis = maxOf(a.createdAtMillis, b.createdAtMillis),
        dailyLimitMinutes = lowestSet(a.dailyLimitMinutes, b.dailyLimitMinutes),
        watchEverySeconds = lowestSet(a.watchEverySeconds, b.watchEverySeconds),
        pictureLevel = maxOf(a.pictureLevel, b.pictureLevel),
        holdMinutes = maxOf(a.holdMinutes, b.holdMinutes),
    )

    /** The lower of two values, ignoring one that isn't set (0). */
    private fun lowestSet(a: Int, b: Int): Int = if (a <= 0 || b <= 0) maxOf(a, b) else minOf(a, b)

    /** A title and a line of detail, the same in Shield and Watch Dog. */
    fun describe(lock: ChildLock): Pair<String, String> {
        val app = lock.appLabel.ifBlank { lock.packageName }
        val window = lock.window
        val hours = "${clock(window.startMinuteOfDay)} – ${clock(window.endMinuteOfDay)}, ${daysLabel(window.daysOfWeek)}"
        return when (lock.kind) {
            ChildLockKind.APP_BLOCK -> "Block $app" to "Always blocked"
            ChildLockKind.APP_LIMIT -> "Limit $app" to "${minutesLabel(lock.dailyLimitMinutes)} a day"
            ChildLockKind.APP_HOURS -> "Block $app at set hours" to hours
            ChildLockKind.APP_ALLOWED_HOURS -> "$app only at set hours" to "Open $hours"
            ChildLockKind.APP_SUPERVISE -> "Supervise $app" to "Screenshots ${watchLabel(lock.watchEverySeconds)} while it's used"
            ChildLockKind.APP_NO_FLOATING -> "Turn off $app's floating player" to "It still opens full screen"
            ChildLockKind.APP_CHECK_PICTURES -> "Check pictures in $app" to
                PictureCheck.levelName(lock.pictureLevel) +
                ": closed for ${minutesLabel(PictureCheck.hold(lock.holdMinutes))} after a picture"
            ChildLockKind.APP_NO_HIDDEN -> "Turn off private browsing in $app" to
                "Okiddo Kids closes it when it hides its screen, as a private tab does. Meant for browsers"
            ChildLockKind.QUIET_TIME -> focusTitle(lock.focusName) to "All apps pause except calls: $hours"
            ChildLockKind.INSTALL_BLOCK -> "Block installing $app" to "Not from outside the Play Store, updates included"
            ChildLockKind.INSTALL_ALL -> "Stop new apps from outside the Play Store" to
                "No app can be installed or updated from outside the Play Store"
            ChildLockKind.PROTECTION -> describeProtection(lock.protection)
        }
    }

    private fun focusTitle(name: FocusName): String = when (name) {
        FocusName.BEDTIME -> "Bedtime"
        FocusName.SCHOOL -> "School"
        FocusName.QUIET -> "Quiet time"
    }

    private fun describeProtection(protection: ProtectionLock): Pair<String, String> = when (protection) {
        ProtectionLock.PREVENT_UNINSTALL -> "Prevent uninstall" to "Okiddo Kids can't be removed without the parent's PIN"
        ProtectionLock.LOCK_SETTINGS -> "Lock Okiddo Kids' settings" to "The Settings pages that switch Okiddo Kids off stay closed"
        ProtectionLock.BLOCK_POPUPS -> "Block pop-up and split screen" to "Always, any app"
        ProtectionLock.BLOCK_POPUPS_FOCUS -> "Block pop-up and split screen" to "During Bedtime and School"
        ProtectionLock.BLOCK_NEW_APPS -> "Block new apps" to "New apps stay blocked until a parent allows them"
        ProtectionLock.SUPERVISE_NEW_APPS -> "Supervise new apps" to "Screenshots of new apps until a parent reviews them"
    }

    /** Supervision choices, as Watch Dog offers them. */
    val WATCH_OPTIONS = listOf(300, 60, 30, 15)

    fun watchLabel(seconds: Int): String = when {
        seconds >= 2 * SECONDS_PER_MINUTE -> "every ${seconds / SECONDS_PER_MINUTE} min"
        seconds >= SECONDS_PER_MINUTE -> "once a minute"
        else -> "${SECONDS_PER_MINUTE / seconds.coerceAtLeast(1)} a minute"
    }

    fun minutesLabel(minutes: Int): String = when {
        minutes < MINUTES_PER_HOUR -> "$minutes min"
        minutes % MINUTES_PER_HOUR == 0 -> "${minutes / MINUTES_PER_HOUR} h"
        else -> "${minutes / MINUTES_PER_HOUR} h ${minutes % MINUTES_PER_HOUR} min"
    }

    fun clock(minuteOfDay: Int): String {
        val h = (minuteOfDay / MINUTES_PER_HOUR) % DayTime.HOURS_PER_DAY
        val m = minuteOfDay % MINUTES_PER_HOUR
        val h12 = if (h % HOURS_PER_HALF_DAY == 0) HOURS_PER_HALF_DAY else h % HOURS_PER_HALF_DAY
        return "%d:%02d %s".format(h12, m, if (h < HOURS_PER_HALF_DAY) "AM" else "PM")
    }

    fun daysLabel(days: Set<Int>): String = when {
        days.size == IsoDays.DAYS_PER_WEEK -> "every day"
        days == IsoDays.WEEKDAYS -> "weekdays"
        days == IsoDays.WEEKEND -> "weekends"
        else -> {
            val names = listOf("", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
            days.sorted().joinToString(", ") { names.getOrElse(it) { "" } }
        }
    }

    private fun TimeWindow.toFocusWindow() = FocusWindow(
        enabled = true,
        startMinute = startMinuteOfDay,
        endMinute = endMinuteOfDay % DayTime.MINUTES_PER_DAY,
        days = daysOfWeek,
    )
}
