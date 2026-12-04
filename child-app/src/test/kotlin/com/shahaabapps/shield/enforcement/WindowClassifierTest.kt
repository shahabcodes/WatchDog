package com.shahaabapps.shield.enforcement

import com.shahaabapps.shield.enforcement.WindowClassifier.Shape
import com.shahaabapps.shield.enforcement.WindowGuard.Mode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WindowClassifierTest {

    private val w = 1000
    private val h = 2000

    private fun classify(vararg shapes: Shape, divider: Boolean = false) =
        WindowClassifier.classify(shapes.toList(), divider, w, h)

    @Test
    fun `a window near the display size is full screen`() {
        assertEquals(listOf(Mode.FULLSCREEN, Mode.POPUP), classify(Shape(900, 1600, false), Shape(400, 400, false)))
    }

    @Test
    fun `just under a full fraction spans only one side`() {
        // Each still spans the other side, so together they read as split screen.
        assertEquals(listOf(Mode.SPLIT, Mode.SPLIT), classify(Shape(899, 1600, false), Shape(900, 1599, false)))
        assertEquals(listOf(Mode.POPUP, Mode.POPUP), classify(Shape(899, 1599, false), Shape(300, 300, false)))
    }

    @Test
    fun `pip wins over size`() {
        assertEquals(listOf(Mode.PIP, Mode.FULLSCREEN), classify(Shape(1000, 2000, true), Shape(1000, 2000, false)))
    }

    @Test
    fun `two spanning windows are split screen`() {
        // Top and bottom halves: each spans the width.
        assertEquals(listOf(Mode.SPLIT, Mode.SPLIT), classify(Shape(1000, 990, false), Shape(1000, 990, false)))
    }

    @Test
    fun `one spanning window without a divider is a pop-up`() {
        assertEquals(listOf(Mode.POPUP, Mode.POPUP), classify(Shape(1000, 990, false), Shape(300, 300, false)))
    }

    @Test
    fun `the divider makes a single spanning window split`() {
        assertEquals(
            listOf(Mode.SPLIT, Mode.POPUP),
            classify(Shape(1000, 990, false), Shape(300, 300, false), divider = true),
        )
    }

    @Test
    fun `pip and full screen windows do not count towards split`() {
        assertEquals(
            listOf(Mode.PIP, Mode.FULLSCREEN, Mode.POPUP),
            classify(Shape(1000, 990, true), Shape(1000, 2000, false), Shape(1000, 990, false)),
        )
    }

    @Test
    fun `close labels and ids`() {
        assertTrue(CloseControls.looksLikeClose(" Close Window ", ""))
        assertTrue(CloseControls.looksLikeClose("Dismiss", ""))
        assertTrue(CloseControls.looksLikeClose(null, "com.android.systemui:id/caption_close_button"))
        assertFalse(CloseControls.looksLikeClose("Close tab", "com.example:id/tab"))
        assertFalse(CloseControls.looksLikeClose(null, ""))
    }

    @Test
    fun `only system controls count, the app's own only outside its window`() {
        assertTrue(CloseControls.isSystemOwned("android:id/close_window", inAppWindow = true) { "com.example" })
        assertFalse(CloseControls.isSystemOwned("com.example:id/close", inAppWindow = true) { "com.android.systemui" })
        assertTrue(CloseControls.isSystemOwned("com.example:id/close", inAppWindow = false) { "com.android.systemui" })
        assertTrue(CloseControls.isSystemOwned("", inAppWindow = false) { "com.samsung.android.app.taskedge" })
        assertFalse(CloseControls.isSystemOwned("", inAppWindow = false) { "com.example" })
        assertFalse(CloseControls.isSystemOwned("", inAppWindow = false) { null })
    }
}
