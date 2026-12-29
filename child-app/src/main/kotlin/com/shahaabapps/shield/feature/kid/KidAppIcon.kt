package com.shahaabapps.shield.feature.kid

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// An app's icon on the kid pages. While the picture is being read the tile keeps its place, empty:
// the app's first letter is drawn only for an app that has no icon at all (it used to flash first).

/** A read icon and the colour that stands for its app in a bar. */
internal class KidIcon(val image: ImageBitmap?, val tint: Color?)

private const val ICON_CACHE_MAX = 256
private val iconCache = object : LinkedHashMap<String, KidIcon>(ICON_CACHE_MAX, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, KidIcon>) = size > ICON_CACHE_MAX
}

@Synchronized
private fun cachedKidIcon(key: String): KidIcon? = iconCache[key]

@Synchronized
private fun cacheKidIcon(key: String, value: KidIcon) { iconCache[key] = value }

private const val SAMPLES_PER_SIDE = 24
private const val HUE_BUCKETS = 12
private const val FULL_TURN = 360f
private const val MIN_ALPHA = 128
private const val MIN_SATURATION = 0.3f
private const val MIN_VALUE = 0.25f
private const val BYTE_MAX = 255
private const val RED_SHIFT = 16
private const val GREEN_SHIFT = 8
private const val ALPHA_SHIFT = 24
private const val HSV_SIZE = 3

/**
 * The colour an icon is mostly made of, from its [pixels] (ARGB): the strongest hue among its
 * coloured pixels, averaged. Null for an icon with no colour to speak of (grey, white, empty).
 */
internal fun appTintOf(pixels: IntArray): Color? {
    val weight = FloatArray(HUE_BUCKETS)
    val red = FloatArray(HUE_BUCKETS)
    val green = FloatArray(HUE_BUCKETS)
    val blue = FloatArray(HUE_BUCKETS)
    val hsv = FloatArray(HSV_SIZE)
    for (p in pixels) {
        val r = (p shr RED_SHIFT) and BYTE_MAX
        val g = (p shr GREEN_SHIFT) and BYTE_MAX
        val b = p and BYTE_MAX
        android.graphics.Color.RGBToHSV(r, g, b, hsv)
        val coloured = (p ushr ALPHA_SHIFT) >= MIN_ALPHA && hsv[1] >= MIN_SATURATION && hsv[2] >= MIN_VALUE
        if (!coloured) continue
        val bucket = ((hsv[0] / FULL_TURN) * HUE_BUCKETS).toInt().coerceIn(0, HUE_BUCKETS - 1)
        val w = hsv[1]
        weight[bucket] += w
        red[bucket] += r * w
        green[bucket] += g * w
        blue[bucket] += b * w
    }
    val best = weight.indices.maxByOrNull { weight[it] } ?: return null
    val total = weight[best]
    if (total <= 0f) return null
    return Color(red[best] / total / BYTE_MAX, green[best] / total / BYTE_MAX, blue[best] / total / BYTE_MAX)
}

private fun tintOf(bitmap: Bitmap): Color? = runCatching {
    val small = Bitmap.createScaledBitmap(bitmap, SAMPLES_PER_SIDE, SAMPLES_PER_SIDE, true)
    val pixels = IntArray(SAMPLES_PER_SIDE * SAMPLES_PER_SIDE)
    small.getPixels(pixels, 0, SAMPLES_PER_SIDE, 0, 0, SAMPLES_PER_SIDE, SAMPLES_PER_SIDE)
    appTintOf(pixels)
}.getOrNull()

/** Reads [base64] once, off the main thread, and keeps it. A picture that can't be read gives an empty [KidIcon]. */
internal suspend fun readKidIcon(base64: String): KidIcon {
    cachedKidIcon(base64)?.let { return it }
    val icon = withContext(Dispatchers.Default) {
        val bitmap = runCatching {
            val bytes = Base64.decode(base64, Base64.NO_WRAP)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
        KidIcon(bitmap?.asImageBitmap(), bitmap?.let(::tintOf))
    }
    cacheKidIcon(base64, icon)
    return icon
}

/** The icon for [base64], or null while it is still being read. With no [base64] it is an empty icon at once. */
@Composable
internal fun rememberKidIcon(base64: String?): KidIcon? {
    val icon by produceState(initialValue = if (base64 == null) NO_ICON else cachedKidIcon(base64), base64) {
        value = if (base64 == null) NO_ICON else cachedKidIcon(base64) ?: readKidIcon(base64)
    }
    return icon
}

private val NO_ICON = KidIcon(null, null)

/**
 * An app's icon in a rounded square. [dim] greys it out for a closed app. Its place is kept
 * while it loads; the first letter of [label] shows only when the app has no icon.
 */
@Composable
internal fun KidAppIcon(base64: String?, label: String, size: Dp, modifier: Modifier = Modifier, dim: Boolean = false) {
    val icon = rememberKidIcon(base64)
    val shape = RoundedCornerShape(size * ICON_CORNER)
    val image = icon?.image
    when {
        image != null -> Image(
            bitmap = image,
            contentDescription = null,
            colorFilter = if (dim) GREY else null,
            modifier = modifier.size(size).clip(shape).then(if (dim) Modifier.alpha(DIM_ICON) else Modifier),
        )
        // Still reading: the tile's place, with nothing in it.
        icon == null -> Box(modifier.size(size).clip(shape).background(kidColors.soft))
        else -> Box(
            contentAlignment = Alignment.Center,
            modifier = modifier.size(size).clip(shape).background(if (dim) kidColors.line2 else kidColors.chip),
        ) {
            Text(
                label.trim().firstOrNull()?.uppercase() ?: "?",
                color = if (dim) kidColors.card else kidColors.accent,
                fontSize = (size.value * LETTER_OF_ICON).sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

private val GREY = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
private const val ICON_CORNER = 0.29f
private const val DIM_ICON = 0.55f
private const val LETTER_OF_ICON = 0.42f

/** The small eye on the corner of an app a grown-up gets screenshots of. */
internal val EYE_BADGE = 22.dp
