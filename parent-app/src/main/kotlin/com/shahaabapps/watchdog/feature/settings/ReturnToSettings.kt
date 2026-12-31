package com.shahaabapps.watchdog.feature.settings

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent

/** Changing the language opens the app again: this brings the parent back to Settings, where they were. */
internal object ReturnToSettings {
    private const val EXTRA = "return_to_settings"

    /** Marks [restart], the start that follows the change. */
    fun ask(restart: Intent) {
        restart.putExtra(EXTRA, true)
    }

    /** Whether the app was opened that way. True once: the mark is taken off. */
    fun take(context: Context): Boolean {
        val intent = activityOf(context)?.intent ?: return false
        val asked = intent.getBooleanExtra(EXTRA, false)
        intent.removeExtra(EXTRA)
        return asked
    }

    private tailrec fun activityOf(context: Context): Activity? = when (context) {
        is Activity -> context
        is ContextWrapper -> activityOf(context.baseContext)
        else -> null
    }
}
