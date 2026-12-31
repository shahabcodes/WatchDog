package com.shahaabapps.watchdog.ui

import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * The lock on Okiddo itself, turned on in Settings: on opening, and after [AWAY_MS] away, it asks for the
 * fingerprint, the face or the phone's own screen lock. Kept on this phone, for the parent who turned it on.
 */
object AppLock {
    private const val PREFS = "app_lock"
    private const val KEY_PARENT = "parent"

    /** Long enough to pick a photo, copy a code or answer a call without being asked again. */
    private const val AWAY_MS = 30_000L

    /** The account the lock is on for; null while it is off. */
    private var parent by mutableStateOf<String?>(null)

    /** Somebody has shown who they are since Okiddo opened. A new process starts locked. */
    private var open by mutableStateOf(false)
    private var leftAt = 0L

    /** The phone's own page is asking: leaving Okiddo for it is not leaving. */
    var asking = false

    val on: Boolean get() = parent != null

    /** Call once from the Application. */
    fun load(context: Context) {
        parent = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_PARENT, null)
    }

    fun isOnFor(uid: String?): Boolean = uid != null && parent == uid

    fun isLocked(uid: String): Boolean = isOnFor(uid) && !open

    /** Turned on or off by a parent who has just passed the phone's own check. */
    fun choose(context: Context, uid: String, on: Boolean) {
        parent = uid.takeIf { on }
        open = true
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_PARENT, parent).apply()
    }

    /** The phone knows them, or they are at the sign-in page, which asks for the password. */
    fun passed() {
        open = true
    }

    fun left() {
        leftAt = SystemClock.elapsedRealtime()
    }

    fun returned() {
        if (!asking && locksAgain(leftAt, SystemClock.elapsedRealtime())) open = false
    }

    /** Whether coming back at [now] asks again (pure, for tests). [leftAt] 0: it was never left. */
    internal fun locksAgain(leftAt: Long, now: Long): Boolean = leftAt > 0 && now - leftAt >= AWAY_MS
}
