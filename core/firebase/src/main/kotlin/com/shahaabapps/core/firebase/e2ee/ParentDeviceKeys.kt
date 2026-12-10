package com.shahaabapps.core.firebase.e2ee

import android.content.Context
import android.os.Build
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.common.crypto.DeviceKeyStore
import com.shahaabapps.core.common.crypto.E2ee
import com.shahaabapps.core.firebase.RecentWrites
import com.shahaabapps.core.firebase.diagnostics.DiagnosticsLogger
import java.util.UUID

/** Parent side: this Watch Dog install's device id and its published public keys. */
internal class ParentDeviceKeys(
    private val appContext: Context,
    private val deviceKeyStore: DeviceKeyStore,
    private val keys: E2eeKeyRepository,
    private val diagnostics: DiagnosticsLogger,
) {
    private fun myPublicKeyB64(): String = b64(deviceKeyStore.publicKey())
    private val recent = RecentWrites(appContext, RECENT_PREFS)

    /** This install's stable device id (one Watch Dog install = one device key). */
    fun deviceId(): String {
        val prefs = appContext.getSharedPreferences(DEVICE_PREFS, Context.MODE_PRIVATE)
        prefs.getString(DEVICE_ID, null)?.let { return it }
        val id = UUID.randomUUID().toString().replace("-", "").take(DEVICE_ID_CHARS)
        prefs.edit().putString(DEVICE_ID, id).apply()
        return id
    }

    /** Publish this parent's public key so children can wrap their data key for it. */
    suspend fun publish(parentUid: String) {
        val pub = myPublicKeyB64()
        val fp = E2ee.fingerprint(unb64(pub))
        val recentKey = "$parentUid/${deviceId()}"
        // Unchanged since the last launch: skip the two writes (they kept "Syncing…"
        // up at every start). Another phone of this parent may have taken the shared
        // key that older Shield versions read; that check is a read, not a write.
        if (recent.isFresh(recentKey, fp) && keys.getParentPublicKey(parentUid) == pub) return
        // The per-account key is still read by older Shield versions.
        val shared = keys.publishParentPublicKey(parentUid, pub)
        val device = keys.publishParentDevice(parentUid, deviceId(), pub, Build.MODEL ?: "")
        if (shared is AppResult.Success && device is AppResult.Success) {
            recent.remember(recentKey, fp)
            diagnostics.info("e2ee", "parent key published parent=$parentUid device=${deviceId()} fp=$fp")
        } else {
            diagnostics.error(
                "e2ee",
                "parent key publish failed parent=$parentUid shared=${shared is AppResult.Success} device=${device is AppResult.Success}",
                (shared as? AppResult.Failure)?.error ?: (device as? AppResult.Failure)?.error,
            )
        }
    }

    /**
     * Parent signing out: remove this device's key so children stop sharing with it.
     * If the shared key (still read by older app versions) is this phone's, hand it
     * to the parent's most recent other phone, or delete it when none is left.
     * Offline, the children's phones catch it instead: they refuse a shared key
     * that belongs to a phone that has signed out.
     */
    suspend fun unpublish(parentUid: String) {
        recent.forget("$parentUid/${deviceId()}")
        keys.deleteParentDevice(parentUid, deviceId())
        val mine = myPublicKeyB64()
        val shared = keys.readParentKeyFresh(parentUid).getOrNull()
        val others = keys.listParentDevicesFresh(parentUid)?.map { it.publicKeyB64 to it.updatedAt }
        val h = SharedKeyPolicy.handover(mine, shared, others)
        when (h) {
            SharedKeyPolicy.Handover.Leave -> Unit
            is SharedKeyPolicy.Handover.Replace -> keys.publishParentPublicKey(parentUid, h.publicKeyB64)
            SharedKeyPolicy.Handover.Delete -> keys.deleteParentPublicKey(parentUid)
        }
        diagnostics.info("e2ee", "signed out: device key removed parent=$parentUid sharedKey=${h::class.simpleName}")
    }

    private companion object {
        const val DEVICE_ID_CHARS = 20
        const val DEVICE_PREFS = "e2ee_device"
        const val RECENT_PREFS = "e2ee_key_writes"
        const val DEVICE_ID = "id"
    }
}
