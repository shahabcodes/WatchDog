package com.shahaabapps.core.firebase.e2ee

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CoordsCodecTest {

    @Test fun packsToSixteenBytesAndBack() {
        val packed = CoordsCodec.pack(51.5074, -0.1278)
        assertEquals(16, packed.size)
        assertEquals(51.5074 to -0.1278, CoordsCodec.unpack(packed))
    }

    @Test fun tooShortIsNull() = assertNull(CoordsCodec.unpack(ByteArray(8)))
}
