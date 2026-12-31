package com.shahaabapps.watchdog.feature.security

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.hypot

/** One dark square of the code: where it belongs, and when it sets off. */
private class QrDot(val col: Int, val row: Int, val color: Color, val waitMs: Float)

/** A code ready to draw: [side] squares across, its dark ones, and the finished picture, one pixel for each square. */
private class QrPicture(val side: Int, val dots: List<QrDot>, val whole: ImageBitmap)

/**
 * Renders [content] as a QR code, worked out off the main thread. The first time, its squares fly in
 * from around their places and settle, from the middle outwards; [onBuilt] is told once they have, and
 * with [built] it is there at once. At rest it is the plain code, dark on white, so every scanner reads
 * it: nothing lies over it. The white border it needs around it is the caller's.
 */
@Composable
fun QrImage(content: String, modifier: Modifier = Modifier, built: Boolean = true, onBuilt: () -> Unit = {}) {
    val picture by produceState<QrPicture?>(initialValue = null, content) {
        value = withContext(Dispatchers.Default) { runCatching { qrPicture(content) }.getOrNull() }
    }
    val still = rememberReducedMotion()
    val clock = remember { Animatable(0f) }
    val ready = picture ?: return
    if (built || still) {
        Image(
            bitmap = ready.whole,
            contentDescription = str(R.string.p_qr_code),
            // Each pixel is one square: it is enlarged with sharp edges.
            filterQuality = FilterQuality.None,
            modifier = modifier,
        )
        return
    }
    LaunchedEffect(ready) {
        clock.animateTo(QR_ALL_MS, tween(QR_ALL_MS.toInt(), easing = LinearEasing))
        onBuilt()
    }
    val says = str(R.string.p_qr_code)
    Canvas(modifier.semantics { contentDescription = says }) {
        ready.dots.forEach { flyingDot(it, ready.side, clock.value) }
    }
}

/** One square of the code at [ms] since the start: from beside its place, small and turned, to its place. */
private fun DrawScope.flyingDot(dot: QrDot, side: Int, ms: Float) {
    val along = ((ms - dot.waitMs) / QR_DOT_MS).coerceIn(0f, 1f)
    if (along <= 0f) return
    val k = QR_EASING.transform(along)
    val one = size.width / side
    val left = 1f - k
    val middle = side / 2f
    val dx = (dot.col + HALF - middle) * QR_FAR + ((dot.row % QR_MIX_ROWS) - 2) * QR_ASIDE
    val dy = (dot.row + HALF - middle) * QR_FAR - QR_ABOVE - dot.row % QR_MIX_COLS
    val at = Offset((dot.col + HALF + dx * left) * one, (dot.row + HALF + dy * left) * one)
    val grown = (QR_SMALL + (1f - QR_SMALL) * k).coerceAtLeast(0f)
    val turn = if ((dot.col + dot.row) % 2 == 0) QR_TURN else -QR_TURN
    withTransform({
        rotate(turn * left, at)
        scale(grown, grown, at)
    }) {
        drawRect(dot.color.copy(alpha = k.coerceIn(0f, 1f)), Offset(at.x - one / 2f, at.y - one / 2f), Size(one, one))
    }
}

/** Works out the code for [content]: its squares, and the finished picture. */
private fun qrPicture(content: String): QrPicture {
    val hints = mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M, EncodeHintType.MARGIN to 0)
    // Asked for no size, the writer gives one point for each square of the code.
    val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 0, 0, hints)
    val side = matrix.width
    val dots = qrDots(matrix)
    val pixels = IntArray(side * side) { Color.White.toArgb() }
    dots.forEach { pixels[it.row * side + it.col] = it.color.toArgb() }
    val whole = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
    whole.setPixels(pixels, 0, side, 0, 0, side, side)
    return QrPicture(side, dots, whole.asImageBitmap())
}

private fun qrDots(matrix: BitMatrix): List<QrDot> {
    val side = matrix.width
    val middle = (side - 1) / 2f
    val dots = ArrayList<QrDot>()
    for (row in 0 until side) {
        for (col in 0 until side) {
            if (!matrix[col, row]) continue
            // However many squares the code has, the last sets off when the last of the prototype's 21 does.
            val out = hypot(col - middle, row - middle) * QR_DRAWN_SIDE / side
            dots += QrDot(col, row, if (inFinder(col, row, side)) QR_FINDER else QR_INK, QR_WAIT_MS + out * QR_STEP_MS)
        }
    }
    return dots
}

/** Whether a square is part of one of the three big corner squares. */
private fun inFinder(col: Int, row: Int, side: Int): Boolean {
    val left = col < FINDER_SIDE
    val top = row < FINDER_SIDE
    return (left && top) || (left && row >= side - FINDER_SIDE) || (top && col >= side - FINDER_SIDE)
}

private val QR_INK = Color(0xFF14213D)
private val QR_FINDER = Color(0xFF1B5BE0)
private const val FINDER_SIDE = 7
private const val HALF = 0.5f

/** Each square takes 0.7 s; they set off from 0.25 s on, 48 ms later for each square further from the middle. */
private const val QR_DOT_MS = 700f
private const val QR_WAIT_MS = 250f
private const val QR_STEP_MS = 48f
private const val QR_DRAWN_SIDE = 21f

/** By then the furthest square, in a corner of the 21, has landed. */
private const val QR_ALL_MS = 1650f
private val QR_EASING = CubicBezierEasing(0.2f, 1.2f, 0.4f, 1f)

/** Where a square comes from: further out than its place, a little aside and above, small and turned. */
private const val QR_FAR = 0.9f
private const val QR_ASIDE = 1.6f
private const val QR_ABOVE = 6f
private const val QR_MIX_ROWS = 5
private const val QR_MIX_COLS = 4
private const val QR_SMALL = 0.1f
private const val QR_TURN = 150f
