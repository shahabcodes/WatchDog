package com.shahaabapps.core.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The status reds and greens are drawn as text on a tint of themselves (StatusChip
 * at 14%, Watch Dog's "Protection incomplete" card at 12%). Body text needs 4.5:1.
 */
class StatusContrastTest {

    private fun ratio(a: Color, b: Color): Float {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + OFFSET) / (lo + OFFSET)
    }

    /** [text] on a tint of itself at [alpha] over [surface]. */
    private fun onOwnTint(text: Color, alpha: Float, surface: Color) = ratio(text, text.copy(alpha = alpha).compositeOver(surface))

    private fun assertReadable(name: String, ratio: Float) = assertTrue("$name is $ratio:1", ratio >= BODY_TEXT)

    @Test
    fun `light status colours read on their own tint, on a card and on the page`() {
        val page = Color(0xFFEEF1F8)
        for (surface in listOf(Palette.SurfaceLight, page)) {
            assertReadable("success chip", onOwnTint(Palette.SuccessLight, CHIP_TINT, surface))
            assertReadable("allowed chip", onOwnTint(Palette.AllowedLight, CHIP_TINT, surface))
            assertReadable("blocked chip", onOwnTint(Palette.BlockedLight, CHIP_TINT, surface))
        }
        assertReadable("Protection incomplete", onOwnTint(Palette.BlockedLight, CARD_TINT, page))
        assertReadable("allowed on its background", ratio(Palette.AllowedLight, Palette.AllowedBgLight))
        assertReadable("blocked on its background", ratio(Palette.BlockedLight, Palette.BlockedBgLight))
    }

    @Test
    fun `dark status colours read on their own tint, on a card and on the page`() {
        for (surface in listOf(Palette.SurfaceDark, Palette.BackgroundDark)) {
            assertReadable("success chip", onOwnTint(Palette.SuccessDark, CHIP_TINT, surface))
            assertReadable("blocked chip", onOwnTint(Palette.BlockedDark, CHIP_TINT, surface))
            assertReadable("Protection incomplete", onOwnTint(Palette.BlockedDark, CARD_TINT, surface))
        }
        assertReadable("allowed on its background", ratio(Palette.AllowedDark, Palette.AllowedBgDark))
        assertReadable("blocked on its background", ratio(Palette.BlockedDark, Palette.BlockedBgDark))
    }

    private companion object {
        const val BODY_TEXT = 4.5f
        const val OFFSET = 0.05f
        const val CHIP_TINT = 0.14f
        const val CARD_TINT = 0.12f
    }
}
