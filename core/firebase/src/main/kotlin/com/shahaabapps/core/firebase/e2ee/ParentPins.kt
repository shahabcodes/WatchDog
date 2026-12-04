package com.shahaabapps.core.firebase.e2ee

import android.content.Context
import com.shahaabapps.core.common.crypto.E2ee
import com.shahaabapps.core.firebase.diagnostics.DiagnosticsLogger
import com.shahaabapps.core.firebase.e2ee.E2eeManager.Companion.PARENT_PINS_PREFS
import com.shahaabapps.core.firebase.e2ee.E2eeManager.Companion.PENDING_PREFIX
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Child side: pinned parent keys.
 *
 * Shield remembers each parent's public-key fingerprint (pinned when the child
 * approves the parent, or on first sight for parents linked before pinning).
 * If a parent's key later changes — a new phone, or someone with a stolen
 * parent login swapping it — Shield stops sharing its data key with that
 * parent until the child's phone approves the change.
 *
 * Keys are "uid" (the shared key) or "uid/deviceId" (one phone's key).
 */
internal class ParentPins(
    appContext: Context,
    private val keys: E2eeKeyRepository,
    private val diagnostics: DiagnosticsLogger,
) {
    private val prefs = appContext.getSharedPreferences(PARENT_PINS_PREFS, Context.MODE_PRIVATE)
    private val _changes = MutableStateFlow(loadPendingChanges())

    /** Parents whose key changed and awaits approval on this phone: uid -> new fingerprint. */
    val changes: StateFlow<Map<String, String>> = _changes

    /** The pending changes right now. */
    val pending: Map<String, String> get() = _changes.value

    private fun loadPendingChanges(): Map<String, String> =
        prefs.all.mapNotNull { (k, v) ->
            if (k.startsWith(PENDING_PREFIX) && v is String) k.removePrefix(PENDING_PREFIX) to v else null
        }.toMap()

    /** The email shown when this parent was approved ("" if pinned on first sight). */
    fun email(parentUid: String): String =
        prefs.getString(EMAIL_PREFIX + parentUid.substringBefore('/'), "") ?: ""

    /** The phone model of a pending device key ("" for the legacy single key). */
    fun pendingDeviceModel(changeKey: String): String = prefs.getString(MODEL_PREFIX + changeKey, "") ?: ""

    /** Pin [parentUid]'s current key now (called when the child approves the parent). */
    suspend fun pinParent(parentUid: String, email: String) {
        val edit = prefs.edit().putString(EMAIL_PREFIX + parentUid, email)
        keys.getParentPublicKey(parentUid)?.let {
            edit.putString(PIN_PREFIX + parentUid, E2ee.fingerprint(unb64(it))).remove(PENDING_PREFIX + parentUid)
        }
        // Every device the parent has signed in on so far is approved with them.
        keys.listParentDevicesFresh(parentUid)?.forEach { d ->
            val key = "$parentUid/${d.deviceId}"
            edit.putString(PIN_PREFIX + key, E2ee.fingerprint(unb64(d.publicKeyB64))).remove(PENDING_PREFIX + key)
        }
        edit.remove(REVOKED_PREFIX + parentUid).apply()
        _changes.value = _changes.value.filterKeys { it.substringBefore('/') != parentUid }
    }

    /**
     * The child's phone approved [changeKey]'s new key: pin it. Returns the parent's
     * uid, or null when nothing was pending for that key.
     */
    fun approve(changeKey: String): String? {
        val fp = _changes.value[changeKey] ?: return null
        prefs.edit().putString(PIN_PREFIX + changeKey, fp).remove(PENDING_PREFIX + changeKey)
            .remove(MODEL_PREFIX + changeKey).apply()
        _changes.value = _changes.value - changeKey
        val uid = changeKey.substringBefore('/')
        revokedFps(uid).let { if (fp in it) setRevoked(uid, it - fp) }
        return uid
    }

    /** The pinned fingerprint for [key], if any. */
    fun pin(key: String): String? = prefs.getString(PIN_PREFIX + key, null)

    fun putPin(key: String, fp: String) {
        prefs.edit().putString(PIN_PREFIX + key, fp).apply()
    }

    fun removePin(key: String) {
        prefs.edit().remove(PIN_PREFIX + key).apply()
    }

    /** Whether any key of [parentUid] (shared or a phone's) is pinned. */
    fun hasAnyPin(parentUid: String): Boolean =
        prefs.all.keys.any { it == PIN_PREFIX + parentUid || it.startsWith("$PIN_PREFIX$parentUid/") }

    /** Keys of [parentUid]'s phones that signed out; they need approving again. */
    fun revokedFps(parentUid: String): Set<String> =
        prefs.getStringSet(REVOKED_PREFIX + parentUid, null)?.toSet().orEmpty()

    fun setRevoked(parentUid: String, fps: Set<String>) {
        val edit = prefs.edit()
        if (fps.isEmpty()) edit.remove(REVOKED_PREFIX + parentUid) else edit.putStringSet(REVOKED_PREFIX + parentUid, fps)
        edit.apply()
    }

    /** Keys of [parentUid]'s phones this phone has approved. */
    fun approvedDeviceFps(parentUid: String): Set<String> =
        prefs.all.mapNotNullTo(HashSet()) { (k, v) -> if (k.startsWith("$PIN_PREFIX$parentUid/")) v as? String else null }

    fun markPending(changeKey: String, fp: String, model: String = "") {
        if (_changes.value[changeKey] == fp) return
        prefs.edit().putString(PENDING_PREFIX + changeKey, fp).putString(MODEL_PREFIX + changeKey, model).apply()
        _changes.value = _changes.value + (changeKey to fp)
        diagnostics.warn("e2ee", "parent key needs approval key=$changeKey")
    }

    fun clearPending(changeKey: String) {
        if (changeKey !in _changes.value && !prefs.contains(PENDING_PREFIX + changeKey)) return
        prefs.edit().remove(PENDING_PREFIX + changeKey).remove(MODEL_PREFIX + changeKey).apply()
        _changes.value = _changes.value - changeKey
    }

    /** A parent was unlinked: forget everything recorded about it. */
    fun forgetParent(gone: String) {
        val edit = prefs.edit()
        prefs.all.keys
            .filter { k ->
                listOf(PIN_PREFIX, PENDING_PREFIX, EMAIL_PREFIX, MODEL_PREFIX, REVOKED_PREFIX)
                    .any { pfx -> k == pfx + gone || k.startsWith("$pfx$gone/") }
            }
            .forEach { edit.remove(it) }
        edit.apply()
        _changes.value = _changes.value.filterKeys { it.substringBefore('/') != gone }
    }

    private companion object {
        const val MODEL_PREFIX = "model:"
        const val PIN_PREFIX = "pin:"
        const val EMAIL_PREFIX = "email:"
        /** String set of the key fingerprints of a parent's phones that signed out. */
        const val REVOKED_PREFIX = "revoked:"
    }
}
