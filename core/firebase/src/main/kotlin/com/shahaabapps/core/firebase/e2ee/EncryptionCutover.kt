package com.shahaabapps.core.firebase.e2ee

import android.content.Context
import java.util.concurrent.ConcurrentHashMap

/**
 * Per-child "encryption cutover" high-water mark. Set once the one-time
 * migration has re-encrypted all pre-E2EE plaintext for a child (see
 * [E2eeMigrator]); from then on readers MUST refuse to fall back to a
 * plaintext field for that child, since a plaintext value could only be a
 * writer/backend downgrade or forgery. Persisted so the guard survives
 * restarts. Not set before migration completes, so legitimate plaintext
 * history is never hidden or lost.
 */
internal class EncryptionCutover(private val appContext: Context) {
    private val cutover = ConcurrentHashMap<String, Boolean>()
    private fun prefs() = appContext.getSharedPreferences("e2ee_cutover", Context.MODE_PRIVATE)

    fun isActive(childId: String): Boolean =
        cutover[childId] ?: prefs().getBoolean(childId, false).also { cutover[childId] = it }

    fun mark(childId: String) {
        cutover[childId] = true
        runCatching { prefs().edit().putBoolean(childId, true).apply() }
    }
}
