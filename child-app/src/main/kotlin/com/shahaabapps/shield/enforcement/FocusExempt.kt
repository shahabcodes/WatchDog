package com.shahaabapps.shield.enforcement

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.telecom.TelecomManager
import android.view.inputmethod.InputMethodManager

/** Apps that must keep working during a focus window (home, phone, system UI). */
internal object FocusExempt {

    fun compute(context: Context): Set<String> {
        val packageManager = context.packageManager
        val exempt = mutableSetOf("android", "com.android.systemui", "com.android.phone")
        // Home launchers — the child can always reach the home screen. Every app
        // that can be home, not just the default (it can change, and resolving the
        // default returns the chooser when none is set).
        runCatching {
            val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            packageManager.queryIntentActivities(home, 0).forEach { exempt += it.activityInfo.packageName }
            packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)
                ?.activityInfo?.packageName?.let { exempt += it }
        }
        // Keyboards: typing must work in the apps that stay usable (and in Shield).
        runCatching {
            context.getSystemService(InputMethodManager::class.java)
                ?.inputMethodList?.forEach { exempt += it.packageName }
        }
        // Default dialer — emergency and normal calls must still work.
        runCatching {
            context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage?.let { exempt += it }
        }
        return exempt
    }
}
