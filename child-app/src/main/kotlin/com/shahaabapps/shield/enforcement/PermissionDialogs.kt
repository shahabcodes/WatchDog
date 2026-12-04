package com.shahaabapps.shield.enforcement

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.view.accessibility.AccessibilityWindowInfo

/** Android's permission dialog is its own app, drawn over the app that asked. */
internal fun isPermissionDialog(pkg: String): Boolean = pkg.contains("permissioncontroller", ignoreCase = true)

/** The app window under a permission dialog, if one shows (never Shield or a transient overlay). */
internal fun AccessibilityService.appBehindPermissionDialog(): String? = runCatching {
    windows.asSequence()
        .filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
        .mapNotNull { w -> w.root?.let { r -> r.packageName?.toString().also { r.recycle() } } }
        .firstOrNull { it != packageName && !isPermissionDialog(it) && it !in BlockDecider.TRANSIENT_PACKAGES }
}.getOrNull()

/** The default home screen app's package, or null if it can't be resolved. */
internal fun Context.homeScreenPackage(): String? = runCatching {
    val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
    packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
}.getOrNull()
