package com.shahaabapps.watchdog.feature.usage

import com.shahaabapps.core.model.AppRule
import com.shahaabapps.core.model.ChildAccount
import com.shahaabapps.core.model.KidLink
import com.shahaabapps.core.model.TimeWindow
import com.shahaabapps.core.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Test

class RuleTextTest {

    private fun rule(
        limit: Int? = null,
        blocked: Boolean = false,
        watch: Int = 0,
        hours: Boolean = false,
        blocks: Boolean = false,
    ) = AppRule(
        packageName = "com.yt",
        appLabel = "YouTube",
        dailyLimitMinutes = limit,
        blocked = blocked,
        watchEverySeconds = watch,
        schedule = if (hours) listOf(TimeWindow(8 * 60, 11 * 60, setOf(1, 2, 3, 4, 5, 6, 7))) else emptyList(),
        scheduleBlocks = blocks,
    )

    @Test
    fun `checking pictures is named`() {
        assertEquals(
            "Chrome pictures checked for Emma",
            ruleSavedMessage("Chrome", AppRule(packageName = "com.android.chrome", checkPictures = true), "Emma"),
        )
    }

    @Test
    fun `a floating player switch is named`() {
        assertEquals(
            "Netflix floating player off for Emma",
            ruleSavedMessage("Netflix", AppRule(packageName = "com.netflix.mediaclient", noFloating = true), "Emma"),
        )
    }

    @Test
    fun `a limit says how long and for whom`() {
        assertEquals("YouTube limited to 15m a day for Emma", ruleSavedMessage("YouTube", rule(limit = 15), "Emma"))
        assertEquals("YouTube limited to 1h 30m a day for Emma", ruleSavedMessage("YouTube", rule(limit = 90), "Emma"))
    }

    @Test
    fun `blocked wins over everything else`() {
        assertEquals("YouTube closed for Leo", ruleSavedMessage("YouTube", rule(limit = 15, blocked = true), "Leo"))
    }

    @Test
    fun `several parts are joined in plain words`() {
        assertEquals(
            "YouTube with screenshots, limited to 2h a day and off at set times for Emma",
            ruleSavedMessage("YouTube", rule(limit = 120, watch = 60, hours = true, blocks = true), "Emma"),
        )
    }

    @Test
    fun `no rule parts reads as allowed, and a missing name falls back`() {
        assertEquals("YouTube allowed for your child", ruleSavedMessage("YouTube", rule(), null))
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
