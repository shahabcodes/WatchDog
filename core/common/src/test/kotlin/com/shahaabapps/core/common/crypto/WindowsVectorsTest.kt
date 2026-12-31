package com.shahaabapps.core.common.crypto

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.util.Base64

/**
 * Okiddo Kids for Windows does this encryption again in Rust (windows/crates/okiddo-core).
 * Both sides open the same samples, so neither can drift from the other unnoticed. The keys in
 * the file are samples made for this test and protect nothing.
 */
class WindowsVectorsTest {
    private val file = File("../../windows/crates/okiddo-core/tests/phone_vectors.txt")

    @Test
    fun `the samples the Windows app opens are the phones' own`() {
        if (System.getenv("WRITE_VECTORS") == "1") file.writeText(newVectors())
        val v = file.readLines().filter { "=" in it }.associate { it.substringBefore("=") to it.substringAfter("=") }
        fun bytes(name: String) = Base64.getDecoder().decode(v.getValue(name))
        val shared = E2ee.sharedSecret(
            E2ee.privateKeyFromBytes(bytes("parentPrivate")),
            E2ee.publicKeyFromBytes(bytes("childPublic")),
        )
        val opened = E2ee.unwrapDataKey(bytes("wrapped"), shared, bytes("parentPublic"), bytes("childPublic"))
        assertArrayEquals(bytes("ring"), opened)
        assertEquals(v["childFingerprint"], E2ee.fingerprint(bytes("childPublic")))
        val key = opened.copyOfRange(1, 1 + KEY_BYTES)
        assertArrayEquals(TEXT.toByteArray(), E2ee.openPayload(key, bytes("sealed"), AAD.toByteArray()))
    }

    private fun newVectors(): String {
        val child = E2ee.newKeyPair()
        val parent = E2ee.newKeyPair()
        val childPublic = E2ee.publicKeyBytes(child.public)
        val parentPublic = E2ee.publicKeyBytes(parent.public)
        val shared = E2ee.sharedSecret(child.private, parent.public)
        val key = E2ee.newDataKey()
        val ring = byteArrayOf(2) + key + E2ee.newDataKey()
        val b64 = Base64.getEncoder()
        return "# Sample keys made for a test. They protect nothing.\n" + listOf(
            "childPrivate" to E2ee.privateKeyBytes(child.private),
            "childPublic" to childPublic,
            "parentPrivate" to E2ee.privateKeyBytes(parent.private),
            "parentPublic" to parentPublic,
            "ring" to ring,
            "wrapped" to E2ee.wrapDataKey(ring, shared, childPublic, parentPublic),
            "sealed" to E2ee.sealPayload(key, TEXT.toByteArray(), AAD.toByteArray()),
        ).joinToString("\n", postfix = "\n") { (name, value) -> "$name=${b64.encodeToString(value)}" } +
            "childFingerprint=${E2ee.fingerprint(childPublic)}\n"
    }

    private companion object {
        const val KEY_BYTES = 32
        const val AAD = "child-1|usage/2026-12-31"
        const val TEXT = "{\"win.game\":42,\"win.\u0644\u0639\u0628\u0629\":7}"
    }
}
