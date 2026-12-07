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
    // thread and cache it. The monogram shows until the bitmap is ready.
    // produceState keeps its previous value when the key changes, so a reused slot
    // (a row now showing a different app) must reset first, or it keeps showing
    // the previous app's icon.
    val image by produceState<ImageBitmap?>(initialValue = base64?.let { cachedIcon(it) }, base64) {
        value = base64?.let { cachedIcon(it) }
        if (value != null || base64 == null) return@produceState
        value = withContext(Dispatchers.Default) {
            runCatching {
                val bytes = Base64.decode(base64, Base64.NO_WRAP)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }.getOrNull()
        }?.also { cacheIcon(base64, it) }
    }
    val bmp = image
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
            Text(
                text = label.trim().firstOrNull()?.uppercase() ?: "?",
                color = AppTheme.colors.accent,
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}
