package com.shahaabapps.core.firebase.e2ee

import android.content.Context
import android.util.Base64
import com.shahaabapps.core.common.crypto.DeviceKeyStore
import com.shahaabapps.core.common.crypto.E2ee
import java.io.File

/**
 * Child side: this child's key-ring, newest first. ring[0] encrypts; any entry
 * can decrypt. Persisted sealed under the hardware master key; the plaintext
 * keys never leave the device.
 */
internal class ChildKeyRing(
    private val appContext: Context,
    private val deviceKeyStore: DeviceKeyStore,
) {
    private val lock = Any()

    /** The loaded ring, or null until [get] first runs. */
    @Volatile var cached: List<ByteArray>? = null
        private set

    private fun dekFile() = File(File(appContext.filesDir, "e2ee"), "dek.key")

    /** The key-ring (newest first), generated and persisted (sealed) on first use. */
    fun get(): List<ByteArray> {
        cached?.let { return it }
        synchronized(lock) {
            cached?.let { return it }
            val file = dekFile()
            val ring = if (file.exists()) {
                runCatching { RingCodec.decode(deviceKeyStore.openLocal(file.readBytes())) }.getOrNull()
            } else null
            val finalRing = ring?.takeIf { it.isNotEmpty() } ?: listOf(E2ee.newDataKey()).also { persist(it) }
            cached = finalRing
            return finalRing
        }
    }

    /** Add a fresh key to the front of the ring (used when a parent is removed). */
    fun rotate() {
        synchronized(lock) {
            val rotated = listOf(E2ee.newDataKey()) + get()
            persist(rotated)
            cached = rotated
        }
    }

    /** Appends the keys of a handed-over [ring] not already held (this install's newest stays first). */
    fun merge(ring: List<ByteArray>) {
        synchronized(lock) {
            val cur = get()
            val add = ring.filter { k -> cur.none { it.contentEquals(k) } }
            if (add.isNotEmpty()) {
                val merged = (cur + add).take(RingCodec.MAX_RING)
                persist(merged)
                cached = merged
            }
        }
    }

    private fun persist(ring: List<ByteArray>) {
        val file = dekFile()
        file.parentFile?.mkdirs()
        file.writeBytes(deviceKeyStore.sealLocal(RingCodec.encode(ring)))
    }
}

/** The key-ring's wire format: one count byte, then 32-byte keys. */
internal object RingCodec {
    /** Ring size cap (the ring's encoding counts keys in one byte). */
    const val MAX_RING = 64

    /** Bytes in one data key. */
    private const val KEY_LEN = 32
    private const val BYTE_MASK = 0xFF

    fun encode(ring: List<ByteArray>): ByteArray {
        val out = ByteArray(1 + ring.size * KEY_LEN)
        out[0] = ring.size.toByte()
        ring.forEachIndexed { i, k -> System.arraycopy(k, 0, out, 1 + i * KEY_LEN, KEY_LEN) }
        return out
    }

    fun decode(bytes: ByteArray): List<ByteArray> {
        // Legacy single-key file (pre-rotation) is a bare 32-byte key.
        if (bytes.size == KEY_LEN) return listOf(bytes)
        val count = bytes[0].toInt() and BYTE_MASK
        return (0 until count).map { bytes.copyOfRange(1 + it * KEY_LEN, 1 + (it + 1) * KEY_LEN) }
    }
}

internal fun b64(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)
internal fun unb64(s: String): ByteArray = Base64.decode(s, Base64.NO_WRAP)
