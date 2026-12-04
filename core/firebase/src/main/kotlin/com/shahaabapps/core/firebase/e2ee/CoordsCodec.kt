package com.shahaabapps.core.firebase.e2ee

import java.nio.ByteBuffer

/** A coordinate pair packed as two big-endian doubles (16 bytes), the plaintext of a sealed location. */
internal object CoordsCodec {
    private const val COORDS_BYTES = 16

    fun pack(lat: Double, lng: Double): ByteArray = ByteBuffer.allocate(COORDS_BYTES).putDouble(lat).putDouble(lng).array()

    /** The pair in [raw], or null when it is too short to hold one. */
    fun unpack(raw: ByteArray): Pair<Double, Double>? = runCatching {
        val bb = ByteBuffer.wrap(raw)
        bb.double to bb.double
    }.getOrNull()
}
