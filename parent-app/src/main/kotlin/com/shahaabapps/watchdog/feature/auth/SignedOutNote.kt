package com.shahaabapps.watchdog.feature.auth

import android.content.Context

/**
 * Whether this phone was signed in to an account and has since been signed out of it. The sign-in
 * page then says that the phone gets no alerts until somebody signs in. Never on a new install.
 */
internal object SignedOutNote {
    private const val PREFS = "shell"
    private const val KEY_IN = "signedIn"
    private const val KEY_OUT = "signedOut"

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** The sign-in page shows the note. */
    fun shows(context: Context): Boolean = prefs(context).getBoolean(KEY_OUT, false)

    /**
     * Call with every word on whether somebody is [signedIn]. Signing out of an account that was
     * signed in here sets the note, also when it happened while the app was closed; signing in clears it.
     */
    fun onAccount(context: Context, signedIn: Boolean) {
        val prefs = prefs(context)
        val wasIn = prefs.getBoolean(KEY_IN, false)
        if (signedIn && (!wasIn || prefs.getBoolean(KEY_OUT, false))) {
            prefs.edit().putBoolean(KEY_IN, true).putBoolean(KEY_OUT, false).apply()
        } else if (!signedIn && wasIn) {
            prefs.edit().putBoolean(KEY_IN, false).putBoolean(KEY_OUT, true).apply()
        }
    }
}
