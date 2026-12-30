package com.shahaabapps.watchdog.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/** What the code boxes take from what is typed. What is checked, and when, is not theirs to decide. */
class OtpInputTest {
    @Test
    fun aCodeIsItsDigitsUpToItsLength() {
        assertEquals("123", nextCode("12", "123", length = 6, wrong = false))
        assertEquals("123456", nextCode("12345", "1234567", length = 6, wrong = false))
        assertEquals("12", nextCode("1", "1a2 ", length = 6, wrong = false))
        // Full and not wrong: one more number changes nothing, and delete takes one away.
        assertEquals("123456", nextCode("123456", "1234567", length = 6, wrong = false))
        assertEquals("12345", nextCode("123456", "12345", length = 6, wrong = false))
    }

    @Test
    fun afterAWrongCodeTheNextNumberStartsANewOne() {
        assertEquals("7", nextCode("123456", "1234567", length = 6, wrong = true))
        // A whole new code pasted after the old one.
        assertEquals("654321", nextCode("123456", "123456654321", length = 6, wrong = true))
        // The row has emptied itself, so deleting leaves it empty.
        assertEquals("", nextCode("123456", "12345", length = 6, wrong = true))
    }

    @Test
    fun aWrongCodeThatIsNotFullIsTypedAsUsual() {
        assertEquals("1234", nextCode("123", "1234", length = 6, wrong = true))
    }

    @Test
    fun thePairingBoxesShowLettersAndNumbersAsCapitals() {
        assertEquals("ABCDEFGH", pairingCodeShown("abcd-efgh", 8))
        assertEquals("AB12", pairingCodeShown(" ab 12", 8))
        assertEquals("ABCDEFGH", pairingCodeShown("ABCD EFGH", 8))
        assertEquals("ABCDEFGH", pairingCodeShown("abcdefghij", 8))
    }

    @Test
    fun nothingIsTakenPastTheLastPairingBox() {
        assertEquals("abcd-efgh", pairingCodeTyped("abcd-efgh", 8))
        assertEquals("abcd-efgh", pairingCodeTyped("abcd-efghij", 8))
        assertEquals("abcdefgh", pairingCodeTyped("abcdefghi", 8))
        assertEquals("ab ", pairingCodeTyped("ab ", 8))
    }
}
