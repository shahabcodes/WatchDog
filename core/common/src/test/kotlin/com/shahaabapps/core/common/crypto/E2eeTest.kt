package com.shahaabapps.core.common.crypto

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import javax.crypto.AEADBadTagException

class E2eeTest {

    private val child = E2ee.newKeyPair()
    private val parent = E2ee.newKeyPair()
    private val childPub = E2ee.publicKeyBytes(child.public)
    private val parentPub = E2ee.publicKeyBytes(parent.public)

    @Test fun payloadRoundTrip() {
        val key = E2ee.newDataKey()
        val plain = "where the child is".toByteArray()
        val sealed = E2ee.sealPayload(key, plain)
        assertFalse(sealed.contentEquals(plain))
        assertArrayEquals(plain, E2ee.openPayload(key, sealed))
    }

    @Test fun sealingTwiceGivesDifferentBlobs() {
        val key = E2ee.newDataKey()
        val plain = byteArrayOf(1, 2, 3)
        val a = E2ee.sealPayload(key, plain)
        val b = E2ee.sealPayload(key, plain)
        assertFalse(a.contentEquals(b))
        // iv(12) || ciphertext || tag(16)
        assertEquals(12 + plain.size + 16, a.size)
    }

    @Test fun aadMustMatch() {
        val key = E2ee.newDataKey()
        val sealed = E2ee.sealPayload(key, "x".toByteArray(), "child-1".toByteArray())
        assertArrayEquals("x".toByteArray(), E2ee.openPayload(key, sealed, "child-1".toByteArray()))
        assertThrows(AEADBadTagException::class.java) { E2ee.openPayload(key, sealed, "child-2".toByteArray()) }
        assertThrows(AEADBadTagException::class.java) { E2ee.openPayload(key, sealed) }
    }

    @Test fun wrongKeyOrTamperingFails() {
        val key = E2ee.newDataKey()
        val sealed = E2ee.sealPayload(key, "x".toByteArray())
        assertThrows(AEADBadTagException::class.java) { E2ee.openPayload(E2ee.newDataKey(), sealed) }
        val tampered = sealed.copyOf().also { it[it.size - 1] = (it[it.size - 1].toInt() xor 1).toByte() }
        assertThrows(AEADBadTagException::class.java) { E2ee.openPayload(key, tampered) }
    }

    @Test fun badInputsAreRejected() {
        assertThrows(IllegalArgumentException::class.java) { E2ee.sealPayload(ByteArray(16), byteArrayOf(1)) }
        assertThrows(IllegalArgumentException::class.java) { E2ee.openPayload(E2ee.newDataKey(), ByteArray(12)) }
    }

    @Test fun dataKeysAreRandom256Bit() {
        val a = E2ee.newDataKey()
        assertEquals(32, a.size)
        assertFalse(a.contentEquals(E2ee.newDataKey()))
    }

    @Test fun bothSidesAgreeOnTheSharedSecretAndKek() {
        val s1 = E2ee.sharedSecret(child.private, parent.public)
        val s2 = E2ee.sharedSecret(parent.private, child.public)
        assertArrayEquals(s1, s2)
        assertArrayEquals(E2ee.deriveKek(s1, childPub, parentPub), E2ee.deriveKek(s2, parentPub, childPub))
    }

    @Test fun wrappedDataKeyUnwrapsOnlyForThePair() {
        val dek = E2ee.newDataKey()
        val wrapped = E2ee.wrapDataKey(dek, E2ee.sharedSecret(child.private, parent.public), childPub, parentPub)
        val unwrapped = E2ee.unwrapDataKey(wrapped, E2ee.sharedSecret(parent.private, child.public), parentPub, childPub)
        assertArrayEquals(dek, unwrapped)

        val stranger = E2ee.newKeyPair()
        val strangerPub = E2ee.publicKeyBytes(stranger.public)
        assertThrows(AEADBadTagException::class.java) {
            E2ee.unwrapDataKey(wrapped, E2ee.sharedSecret(stranger.private, child.public), strangerPub, childPub)
        }
    }

    @Test fun keysSurviveEncoding() {
        val pub = E2ee.publicKeyFromBytes(childPub)
        val priv = E2ee.privateKeyFromBytes(E2ee.privateKeyBytes(child.private))
        assertArrayEquals(childPub, E2ee.publicKeyBytes(pub))
        assertArrayEquals(E2ee.sharedSecret(child.private, parent.public), E2ee.sharedSecret(priv, parent.public))
    }

    @Test fun fingerprintIsStableShortHex() {
        val fp = E2ee.fingerprint(childPub)
        assertEquals(fp, E2ee.fingerprint(childPub.copyOf()))
        assertEquals(fp, E2ee.fingerprint(E2ee.publicKeyBytes(E2ee.publicKeyFromBytes(childPub))))
        assertTrue(fp, fp.matches(Regex("[0-9a-f]{16}")))
        assertNotEquals(fp, E2ee.fingerprint(parentPub))
        // First 8 bytes of SHA-256("abc").
        assertEquals("ba7816bf8f01cfea", E2ee.fingerprint("abc".toByteArray()))
    }

    // ---- HKDF (RFC 5869 test vectors) ----

    private fun hex(s: String) = s.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    @Test fun hkdfRfc5869Case1() {
        val okm = Hkdf.derive(
            ikm = hex("0b".repeat(22)),
            salt = hex("000102030405060708090a0b0c"),
            info = hex("f0f1f2f3f4f5f6f7f8f9"),
            length = 42,
        )
        assertArrayEquals(
            hex("3cb25f25faacd57a90434f64d0362f2a2d2d0a90cf1a5a4c5db02d56ecc4c5bf34007208d5b887185865"),
            okm,
        )
    }

    @Test fun hkdfRfc5869Case3EmptySaltAndInfo() {
        val okm = Hkdf.derive(ikm = hex("0b".repeat(22)), salt = ByteArray(0), info = ByteArray(0), length = 42)
        assertArrayEquals(
            hex("8da4e775a563c18f715f802a063c5a31b8a11f5c5ee1879ec3454e5f3c738d2d9d201395faa4b61a96c8"),
            okm,
        )
    }

    @Test fun hkdfRejectsBadLengths() {
        assertThrows(IllegalArgumentException::class.java) { Hkdf.derive(ByteArray(1), ByteArray(0), ByteArray(0), 0) }
        assertThrows(IllegalArgumentException::class.java) { Hkdf.derive(ByteArray(1), ByteArray(0), ByteArray(0), 255 * 32 + 1) }
    }
}
