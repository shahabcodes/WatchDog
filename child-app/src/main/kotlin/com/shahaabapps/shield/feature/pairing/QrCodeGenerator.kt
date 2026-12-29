package com.shahaabapps.shield.feature.pairing

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/** Renders a string as a QR [ImageBitmap] using ZXing. */
object QrCodeGenerator {

    /** White modules kept clear around the code, so a camera finds its edge on any background. */
    private const val QUIET_ZONE = 2

    /**
     * The code with its quiet zone, every module the same whole number of pixels
     * and the picture at least [sizePx] across: sharp when it is drawn small.
     */
    fun generate(
        content: String,
        sizePx: Int = 1024,
        darkColor: Int = 0xFF14213D.toInt(),
        lightColor: Int = 0xFFFFFFFF.toInt(),
    ): ImageBitmap {
        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to QUIET_ZONE,
        )
        // Asked for no size, ZXing answers with one pixel per module (quiet zone included).
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 0, 0, hints)
        val width = matrix.width
        val height = matrix.height
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            val offset = y * width
            for (x in 0 until width) {
                pixels[offset + x] = if (matrix[x, y]) darkColor else lightColor
            }
        }
        val small = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        small.setPixels(pixels, 0, width, 0, 0, width, height)
        val scale = ((sizePx + width - 1) / width).coerceAtLeast(1)
        // No filtering: each module becomes a clean square of scale x scale pixels.
        return Bitmap.createScaledBitmap(small, width * scale, height * scale, false).asImageBitmap()
    }
}
