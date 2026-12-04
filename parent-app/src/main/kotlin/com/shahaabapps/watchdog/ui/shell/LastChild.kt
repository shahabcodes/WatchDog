package com.shahaabapps.watchdog.ui.shell

import android.content.Context

/** The child last selected, so Watch Dog reopens on them. */
internal object LastChild {
    private const val PREFS = "shell"
    fun get(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("lastChild", null)
    fun set(context: Context, id: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("lastChild", id).apply()
    }
}
