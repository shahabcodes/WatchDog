package com.shahaabapps.watchdog.feature.usage

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The colours already worked out, by icon: a list or a page opened again has them at once. */
private const val KEPT = 256
private val known = LruCache<String, Int>(KEPT)

/** An icon is looked at this small: enough for its colours, and quick. */
private const val LOOK_SIZE = 24

private fun colourOfIcon(base64: String): Color {
    known.get(base64)?.let { return Color(it) }
    val colour = runCatching {
        val bytes = Base64.decode(base64, Base64.NO_WRAP)
        val icon = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        val small = Bitmap.createScaledBitmap(icon, LOOK_SIZE, LOOK_SIZE, true)
        val pixels = IntArray(LOOK_SIZE * LOOK_SIZE)
        small.getPixels(pixels, 0, LOOK_SIZE, 0, 0, LOOK_SIZE, LOOK_SIZE)
        iconColour(pixels)
    }.getOrDefault(NO_ICON)
    known.put(base64, colour.toArgb())
    return colour
}

/** The colour of the app whose icon is [base64], ready at once: for a page made of that one app. */
@Composable
internal fun rememberAppColour(base64: String?): Color =
    remember(base64) { if (base64 == null) NO_ICON else colourOfIcon(base64) }

/** The same for one of many: worked out off the main thread, and null until it is. */
@Composable
internal fun appColourState(base64: String?): State<Color?> {
    val now = if (base64 == null) NO_ICON else known.get(base64)?.let { Color(it) }
    return produceState(now, base64) {
        value = now ?: withContext(Dispatchers.Default) { colourOfIcon(base64.orEmpty()) }
    }
}

private const val SHUT_ALPHA = 0.55f

/** The icon of an app that is closed or has used up its time: no colour left, and faint on its ground. */
internal fun Modifier.shutIcon(shut: Boolean): Modifier = if (!shut) {
    this
} else {
    drawWithContent {
        val grey = Paint().apply {
            alpha = SHUT_ALPHA
            colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
        }
        drawIntoCanvas { canvas ->
            canvas.saveLayer(Rect(0f, 0f, size.width, size.height), grey)
            drawContent()
            canvas.restore()
        }
    }
}
