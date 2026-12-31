package com.shahaabapps.watchdog.feature.usage

import com.shahaabapps.core.model.ChildAccount
import com.shahaabapps.core.model.KidLink
import com.shahaabapps.core.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Test

class RuleTextTest {

    private val open = RuleDraft.of(rule = null, newApp = false, newAppBlocked = false)
    private val evening = listOf(HourSpan(from = 16 * 60, to = 20 * 60, days = setOf(1, 2, 3, 4, 5, 6, 7)))

    private fun note(before: RuleDraft, after: RuleDraft) = ruleChangeNote("YouTube", before, after, "Emma's phone")

    @Test
    fun `opening and closing say so, whatever else is set`() {
        val limited = open.copy(limit = 15)
        assertEquals("YouTube is closed", note(limited, limited.opened(false)))
        assertEquals("YouTube is open", note(limited.opened(false), limited))
    }

    @Test
    fun `a time a day is read out`() {
        assertEquals("YouTube: 15 min a day", note(open, open.copy(limit = 15)))
        assertEquals("YouTube: 1 h 30 min a day", note(open.copy(limit = 15), open.copy(limit = 90)))
        assertEquals("YouTube: no limit", note(open.copy(limit = 15), open))
    }

    @Test
    fun `hours are saved, or gone`() {
        assertEquals("YouTube: hours saved", note(open, open.withHours(evening)))
        assertEquals("YouTube: open all day", note(open.withHours(evening), open.withHours(emptyList())))
    }

    @Test
    fun `anything smaller is just saved`() {
        assertEquals("Saved on Emma's phone", note(open, open.copy(checkPictures = true)))
        assertEquals("Saved on Emma's phone", note(open, open.copy(access = Access.WATCHED)))
        assertEquals("Saved on Emma's phone", note(open, open.copy(noFloating = true, closeWhenHidden = true)))
    }

    @Test
    fun `a merged child is named by the kid name and reaches every phone`() {
        val phone = ChildAccount(
            childId = "p1",
            profile = UserProfile(name = "Pixel"),
            kid = KidLink(id = "k1", name = "Emma", phones = listOf("p1", "p2")),
        )
        val label = phone.toChildLabel()
        assertEquals("Emma", label.name)
        assertEquals("k1", label.kidKey)
        assertEquals("Emma's phones", phoneOf(label))
        assertEquals("Leo's phone", phoneOf(ChildAccount(childId = "p3", profile = UserProfile(name = "Leo")).toChildLabel()))
    }
}
