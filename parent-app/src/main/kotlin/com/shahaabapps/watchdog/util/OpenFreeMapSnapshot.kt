package com.shahaabapps.watchdog.util

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.maplibre.android.MapLibre
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.snapshotter.MapSnapshotter

/**
 * Small LRU of rendered snapshots, so a preview scrolled off and back on screen
 * (its composable disposed and recreated) reuses the bitmap instantly instead of
 * re-running a GL render — which is what made the dashboard scroll janky.
 */
private const val SNAPSHOT_CACHE_MAX = 8
private val snapshotCache = object :
    LinkedHashMap<String, Bitmap>(SNAPSHOT_CACHE_MAX, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>) =
        size > SNAPSHOT_CACHE_MAX
}

@Synchronized
private fun snapshotCacheGet(key: String): Bitmap? = snapshotCache[key]

@Synchronized
private fun snapshotCachePut(key: String, bmp: Bitmap) {
    snapshotCache[key] = bmp
}

/**
 * A lightweight, non-interactive map preview rendered as a one-shot bitmap via
 * [MapSnapshotter] — no persistent GL surface. Use this for small previews (e.g.
 * the dashboard) so there's only ever one live [MapView] (the Map tab), which
 * keeps tab switches smooth. A "current location" dot is drawn at the centre.
 */
@Composable
fun OpenFreeMapSnapshot(
    lat: Double,
    lng: Double,
    zoom: Double,
    modifier: Modifier = Modifier,
    dotColor: Color = Color(0xFF4285F4),
    style: MapStyle = MapStyle.DEFAULT,
    /** False when the caller draws its own markers over the picture. */
    showDot: Boolean = true,
) {
    val context = LocalContext.current
    // The picture follows the app's theme, as the live map does.
    val appDark = MaterialTheme.colorScheme.background.luminance() < DARK_BELOW
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    val snapshotter = remember { mutableStateOf<MapSnapshotter?>(null) }
    DisposableEffect(Unit) {
        onDispose { runCatching { snapshotter.value?.cancel() } }
    }
    BoxWithConstraints(modifier = modifier) {
        val density = LocalDensity.current
        val wPx = with(density) { maxWidth.toPx() }.toInt().coerceAtLeast(1)
        val hPx = with(density) { maxHeight.toPx() }.toInt().coerceAtLeast(1)
        // The snapshotter bakes a small attribution ("OpenFreeMap") into the
        // bottom of the bitmap. Render a little taller and crop that band off;
        // attribution lives in the app's About screen instead.
        val cropPx = with(density) { 22.dp.toPx() }.toInt()

        // Defer the GL snapshot so it doesn't contend with the tab-switch transition
        // (the Map tab's live map is tearing down at the same moment). The card shows
        // a light placeholder until the image is ready.
        LaunchedEffect(lat, lng, zoom, wPx, hPx, style, appDark) {
            val styleUrl = style.resolvedStyleUrl(appDark)
            val cacheKey = "%.5f,%.5f,%.2f,%d,%d,%s".format(lat, lng, zoom, wPx, hPx, style.cacheToken(appDark))
            // Instant reuse on scroll re-entry — no GL render, no placeholder flash.
            snapshotCacheGet(cacheKey)?.let { bitmap = it; return@LaunchedEffect }
            delay(400)
            runCatching { snapshotter.value?.cancel() }
            MapLibre.getInstance(context)
            val renderedH = hPx + cropPx
            // Force the zoom deterministically: the snapshotter can let the
            // style's default camera override withCameraPosition, so compute the
            // exact lat/lng bounds this zoom covers for the image size and fit
            // that region instead.
            val (dLat, dLng) = snapshotHalfSpanDegrees(lat, zoom, wPx, renderedH)
            val bounds = LatLngBounds.from(
                (lat + dLat).coerceAtMost(85.0),
                lng + dLng,
                (lat - dLat).coerceAtLeast(-85.0),
                lng - dLng,
            )
            val options = MapSnapshotter.Options(wPx, renderedH)
                .withStyle(styleUrl)
                .withRegion(bounds)
                .withLogo(false)
            val s = MapSnapshotter(context, options)
            snapshotter.value = s
            s.start(
                { snap ->
                    val full = snap.bitmap
                    val cropped = runCatching {
                        Bitmap.createBitmap(full, 0, 0, full.width, hPx.coerceAtMost(full.height))
                    }.getOrDefault(full)
                    bitmap = cropped
                    snapshotCachePut(cacheKey, cropped)
                },
                { /* ignore snapshot errors */ },
            )
        }

        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(modifier = Modifier.fillMaxSize().background(Color(0xFFE8EEF3)))
        }
        if (showDot) Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val core = with(density) { 6.dp.toPx() }
            drawCircle(color = Color.White, radius = core * 1.6f, center = c)
            drawCircle(color = dotColor, radius = core, center = c)
            drawCircle(color = Color.White.copy(alpha = 0.85f), radius = core * 0.32f, center = c)
        }
    }
}
