package com.shahaabapps.core.ui.components

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.theme.AppTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Small in-memory LRU of decoded icons, keyed by the Base64 source. A list (e.g.
 * the app picker) recycles rows as it scrolls; without this, each re-entry would
 * re-decode the same Base64 and reallocate a bitmap, causing jank and a monogram
 * flash. Cached icons display instantly with no re-decode.
 */
private const val ICON_CACHE_MAX = 256
private val iconCache = object : LinkedHashMap<String, ImageBitmap>(ICON_CACHE_MAX, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>) = size > ICON_CACHE_MAX
}

@Synchronized
private fun cachedIcon(key: String): ImageBitmap? = iconCache[key]

@Synchronized
private fun cacheIcon(key: String, value: ImageBitmap) { iconCache[key] = value }

/** An icon as far as it is known: [settled] once there is nothing more to wait for. */
private class IconState(val image: ImageBitmap?, val settled: Boolean)

/** What can be shown at once: the cached icon, or the letter when there is no icon to decode. */
private fun iconNow(base64: String?): IconState {
    val cached = base64?.let { cachedIcon(it) }
    return IconState(cached, settled = cached != null || base64 == null)
}

/**
 * Renders an app's icon from a Base64 image (as reported by the child), falling
 * back to a coloured monogram of the app's first letter.
 */
@Composable
fun AppIcon(
    base64: String?,
    label: String,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
) {
    // Reuse an already-decoded icon instantly; otherwise decode once off the main
    // thread and cache it. While it is being decoded the square stays empty: the
    // letter is only for an app with no icon, or one whose icon can't be read.
    // produceState keeps its previous value when the key changes, so a reused slot
    // (a row now showing a different app) must reset first, or it keeps showing
    // the previous app's icon.
    val state by produceState(initialValue = iconNow(base64), base64) {
        value = iconNow(base64)
        if (value.settled || base64 == null) return@produceState
        val decoded = withContext(Dispatchers.Default) {
            runCatching {
                val bytes = Base64.decode(base64, Base64.NO_WRAP)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }.getOrNull()
        }?.also { cacheIcon(base64, it) }
        value = IconState(decoded, settled = true)
    }
    val bmp = state.image
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = null,
            modifier = modifier.size(size).clip(RoundedCornerShape(10.dp)),
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(10.dp))
                .background(AppTheme.colors.accent.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center,
        ) {
            if (state.settled) {
                Text(
                    text = label.trim().firstOrNull()?.uppercase() ?: "?",
                    color = AppTheme.colors.accent,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }
}
