package com.shahaabapps.watchdog.feature.childphoto

import org.junit.Assert.assertEquals
import org.junit.Test

class ChildPhotoCropTest {
    private fun view(w: Int, h: Int, zoom: Float = 1f, x: Float = 0f, y: Float = 0f) = CropView(w, h, 1000f, zoom, x, y)

    @Test
    fun `untouched, a wide picture keeps its middle`() {
        assertEquals(CropSquare(100, 0, 200), view(400, 200).square())
    }

    @Test
    fun `untouched, a tall picture keeps its middle`() {
        assertEquals(CropSquare(0, 150, 300), view(300, 600).square())
    }

    @Test
    fun `zooming in keeps a smaller square around the middle`() {
        assertEquals(CropSquare(150, 50, 100), view(400, 200, zoom = 2f).square())
    }

    @Test
    fun `dragging the picture right shows more of its left`() {
        // 1000 frame px over 200 picture px: 5 frame px per picture px, so 250 px is 50 picture px.
        assertEquals(CropSquare(50, 0, 200), view(400, 200, x = 250f).square())
    }

    @Test
    fun `the picture can't be dragged off the frame`() {
        assertEquals(CropSquare(0, 0, 200), view(400, 200, x = 99_999f, y = 99_999f).square())
        assertEquals(CropSquare(200, 0, 200), view(400, 200, x = -99_999f).square())
    }

    @Test
    fun `zoom stays between whole picture and the limit`() {
        assertEquals(1f, view(400, 200, zoom = 0.2f).clamped().zoom)
        assertEquals(MAX_ZOOM, view(400, 200, zoom = 40f).clamped().zoom)
    }
}
