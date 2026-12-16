package com.shahaabapps.shield.enforcement

import android.content.Context
import android.content.pm.ApplicationInfo
import android.provider.Settings
import android.util.Log

/**
 * Test hook for "Check pictures", honoured by debuggable builds only: the e2e
 * suite lowers the threshold so an ordinary screen counts as a hit
 * (`adb shell settings put global shield_debug_picture_threshold 0.01`).
 */
internal object PictureDebug {
    private const val KEY = "shield_debug_picture_threshold"

    private fun debuggable(context: Context) = context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0

    /** Each frame's result in logcat (tag ShieldPictures), for the e2e suite and tuning. */
    fun note(context: Context, message: String) {
        if (debuggable(context)) Log.d("ShieldPictures", message)
    }

    /** The limits for an app whose rule has this [level]. */
    fun limits(context: Context, level: Int = 0): PictureStreak.Limits {
        val threshold = if (debuggable(context)) {
            runCatching { Settings.Global.getString(context.contentResolver, KEY)?.toFloatOrNull() }.getOrNull()
        } else null
        if (threshold == null) return PictureStreak.limitsFor(level)
        return PictureStreak.Limits(threshold = threshold, sure = threshold)
    }
}
