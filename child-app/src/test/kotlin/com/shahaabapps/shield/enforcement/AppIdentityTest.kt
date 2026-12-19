package com.shahaabapps.shield.enforcement

import org.junit.Assert.assertEquals
import org.junit.Test

class AppIdentityTest {
    @Test
    fun hexIsLowercaseAndKeepsLeadingZeros() {
        assertEquals("000aff", AppIdentity.hex(byteArrayOf(0, 0x0a, 0xff.toByte())))
        assertEquals("", AppIdentity.hex(ByteArray(0)))
    }
}
