package com.shahaabapps.shield.enforcement

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import androidx.core.content.pm.PackageInfoCompat
import com.shahaabapps.shield.R
import java.security.MessageDigest

/**
 * Which Shield is installed: its version and the key it is signed with. Shield
 * reports these so the parent is told when the app is updated or replaced.
 */
object AppIdentity {

    fun versionCode(context: Context): Int =
        info(context, 0)?.let { PackageInfoCompat.getLongVersionCode(it).toInt() } ?: 0

    fun versionName(context: Context): String = info(context, 0)?.versionName.orEmpty()

    /** SHA-256 of the signing certificate Android accepted for this install, "" if unreadable. */
    fun signer(context: Context): String = runCatching {
        val signing = info(context, PackageManager.GET_SIGNING_CERTIFICATES)?.signingInfo
        // After a key rotation the newest key is last in the history.
        val certs = if (signing?.hasMultipleSigners() == true) signing.apkContentsSigners else signing?.signingCertificateHistory
        certs?.lastOrNull()?.let { hex(MessageDigest.getInstance("SHA-256").digest(it.toByteArray())) }.orEmpty()
    }.getOrDefault("")

    /** Set by the release build: this version changed the code that applies or removes restrictions. */
    fun restrictionChange(context: Context): Boolean =
        runCatching { context.resources.getBoolean(R.bool.restriction_change) }.getOrDefault(true)

    fun hex(bytes: ByteArray): String = bytes.joinToString("") { "%02x".format(it) }

    private fun info(context: Context, flags: Int): PackageInfo? =
        runCatching { context.packageManager.getPackageInfo(context.packageName, flags) }.getOrNull()
}
