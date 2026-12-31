package com.shahaabapps.watchdog.util

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.MotionEvent
import android.view.ViewGroup
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.withResumed
import com.shahaabapps.core.ui.components.rememberReducedMotion
import kotlinx.coroutines.delay
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import kotlin.math.ln

/** Where the streets look: the middle, and the zoom of [OpenFreeMapSnapshot]'s picture. */
data class StreetCamera(val lat: Double, val lng: Double, val zoom: Double)

/**
 * The streets at the top of a page, which can be moved and zoomed by hand. They come a moment after
 * the page has opened, so opening the page stays light; until they have drawn themselves a still
 * picture of the same streets stands in their place (see [MovableStreets]).
 */
@Stable
class StreetMap internal constructor(private val onTap: () -> Unit) {
    internal var live: LiveMap? by mutableStateOf(null)
        private set
    private val tick = mutableIntStateOf(0)

    // This page has said where to look; until then the map still shows the page before.
    private var aimed = false

    /** The map is there and hears touches itself, whether or not it has drawn anything yet. */
    val made: Boolean get() = live?.map != null

    /** The map has drawn its streets, so it can take the picture's place. */
    var drawn by mutableStateOf(false)
        private set

    /** A finger moved it away from where the page had put it. */
    var moved by mutableStateOf(false)
        private set

    /** Where a place stands on the page, in pixels; null while the still picture shows. Follows the map as it moves. */
    fun spotOf(lat: Double, lng: Double): Offset? {
        tick.intValue
        val streets = live?.map?.takeIf { drawn } ?: return null
        val at = streets.projection.toScreenLocation(LatLng(lat, lng))
        return if (at.x.isFinite() && at.y.isFinite()) Offset(at.x, at.y) else null
    }

    /** Moves the streets [by] so many pixels: for a finger that started on something standing on the map. */
    fun pan(by: Offset) {
        val streets = live?.map?.takeIf { drawn } ?: return
        moved = true
        streets.scrollBy(by.x, by.y)
        tick.intValue++
    }

    /** Lets the page choose again where the map looks. */
    fun comeBack() {
        moved = false
    }

    internal fun look(camera: StreetCamera, density: Float, glide: Boolean) {
        val streets = live?.map ?: return
        val to = CameraUpdateFactory.newLatLngZoom(LatLng(camera.lat, camera.lng), liveZoom(camera.zoom, density))
        if (glide) streets.animateCamera(to, GLIDE_MS) else streets.moveCamera(to)
        tick.intValue++
        aimed = true
        // Also when it already looked there: the page waits to hear that it has drawn itself.
        streets.triggerRepaint()
    }

    internal fun take(context: Context) {
        if (live == null) live = LiveMap.of(context)?.also { it.serve(this) }
    }

    internal fun leave() {
        live?.leave(this)
        gone()
    }

    /** Another page has the map now, or its window is gone. */
    internal fun gone() {
        live = null
        aimed = false
        drawn = false
    }

    internal fun onDrawn() {
        if (aimed) drawn = true
    }

    internal fun onMoved(byHand: Boolean) {
        if (byHand && drawn) moved = true
        tick.intValue++
    }

    internal fun onTapped() = onTap()
}

/**
 * The one live map behind every [StreetMap] of a window. It is made once and handed from page to page:
 * the map library keeps some memory of each map that was ever made, and making one takes a moment.
 */
@Stable
internal class LiveMap private constructor(context: Context) {
    // Drawn like any other view, not behind the window: it can fade in, and it moves with the page.
    val view = MapView(context, MapLibreMapOptions.createFromAttributes(context).textureMode(true))
    var map: MapLibreMap? by mutableStateOf(null)
        private set
    private var page: StreetMap? = null
    private var styleUrl: String? = null

    init {
        view.onCreate(null)
        claimTouches()
        // Each frame, not "the map": a map handed on with all its streets at hand says only the first of the two.
        view.addOnDidFinishRenderingFrameListener { fully, _, _ -> if (fully) page?.onDrawn() }
        view.getMapAsync { streets ->
            streets.setMaxZoomPreference(CLOSEST_ZOOM)
            streets.uiSettings.apply {
                isRotateGesturesEnabled = false
                isTiltGesturesEnabled = false
                isCompassEnabled = false
                isLogoEnabled = false
                isAttributionEnabled = false
            }
            streets.cameraPosition = CameraPosition.Builder(streets.cameraPosition).tilt(0.0).build()
            streets.addOnCameraMoveStartedListener { why ->
                page?.onMoved(byHand = why == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE)
            }
            streets.addOnCameraMoveListener { page?.onMoved(byHand = false) }
            streets.addOnCameraIdleListener { page?.onMoved(byHand = false) }
            streets.addOnMapClickListener { page?.onTapped(); true }
            map = streets
        }
    }

    // The page would otherwise scroll, or ask for fresh places, under a finger that is moving the map.
    @SuppressLint("ClickableViewAccessibility") // the listener only claims the touch; the map still handles it
    private fun claimTouches() {
        view.setOnTouchListener { v, event ->
            if (event.actionMasked == MotionEvent.ACTION_DOWN) v.parent?.requestDisallowInterceptTouchEvent(true)
            false
        }
    }

    fun wear(url: String) {
        val streets = map ?: return
        if (url != styleUrl) streets.setStyle(Style.Builder().fromUri(url))
        styleUrl = url
    }

    /** [next] has the map from now on; the page that had it shows its picture again. */
    fun serve(next: StreetMap) {
        page?.gone()
        rest()
        page = next
    }

    fun leave(from: StreetMap) {
        if (page !== from) return
        page = null
        rest()
    }

    /** What happens to the page [from] happens to the map, as long as that page has it. */
    fun follow(from: StreetMap, event: Lifecycle.Event) {
        if (page !== from) return
        when (event) {
            Lifecycle.Event.ON_START -> view.onStart()
            Lifecycle.Event.ON_RESUME -> view.onResume()
            Lifecycle.Event.ON_PAUSE -> view.onPause()
            Lifecycle.Event.ON_STOP -> view.onStop()
            else -> Unit
        }
    }

    private fun rest() {
        view.onPause()
        view.onStop()
    }

    private fun close() {
        page?.gone()
        page = null
        rest()
        view.onDestroy()
    }

    companion object {
        // By window, so a window that is made anew gets its own; closed and let go of with its window.
        private val made = HashMap<Activity, LiveMap>()

        fun of(context: Context): LiveMap? {
            val window = context.window() ?: return null
            made[window]?.let { return it }
            val life = (window as? LifecycleOwner)?.lifecycle?.takeIf { it.currentState != Lifecycle.State.DESTROYED } ?: return null
            MapLibre.getInstance(context)
            val live = LiveMap(context)
            made[window] = live
            life.addObserver(
                LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_DESTROY) made.remove(window)?.close()
                },
            )
            return live
        }

        private tailrec fun Context.window(): Activity? = when (this) {
            is Activity -> this
            is ContextWrapper -> baseContext.window()
            else -> null
        }
    }
}

/** A [StreetMap] that lives as long as the page that asks for it; its map comes shortly after the page has opened. */
@Composable
fun rememberStreetMap(onTap: () -> Unit): StreetMap {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val tap by rememberUpdatedState(onTap)
    val streets = remember { StreetMap { tap() } }
    LaunchedEffect(streets, streets.live == null) {
        delay(AFTER_OPENING_MS)
        // A page that is on its way out, or behind another, takes no map.
        owner.lifecycle.withResumed { streets.take(context) }
    }
    DisposableEffect(streets) { onDispose { streets.leave() } }
    val live = streets.live
    if (live != null) {
        DisposableEffect(owner, live) {
            val observer = LifecycleEventObserver { _, event -> live.follow(streets, event) }
            owner.lifecycle.addObserver(observer)
            onDispose { owner.lifecycle.removeObserver(observer) }
        }
    }
    return streets
}

/**
 * Draws [streets] looking at [camera]. It glides along when the camera changes, but stays where a
 * finger has moved it until [StreetMap.comeBack]. The still picture and the map show the same
 * ground, so nothing jumps when one takes the other's place.
 */
@Composable
fun MovableStreets(streets: StreetMap, camera: StreetCamera, style: MapStyle, modifier: Modifier = Modifier) {
    val density = LocalDensity.current.density
    val still = rememberReducedMotion()
    val dark = MaterialTheme.colorScheme.background.luminance() < DARK_BELOW
    val live = streets.live
    val map = live?.map
    val url = style.resolvedStyleUrl(dark)
    LaunchedEffect(live, map, url) { live?.wear(url) }
    LaunchedEffect(live, map, camera, streets.moved) {
        if (map != null && !streets.moved) streets.look(camera, density, glide = streets.drawn && !still)
    }
    val shown by animateFloatAsState(if (streets.drawn) 1f else 0f, tween(if (still) 0 else FADE_MS), label = "streets")
    BoxWithConstraints(modifier.clipToBounds()) {
        // Once the map covers it the picture is not needed; it would show through nothing.
        if (shown < 1f) {
            OpenFreeMapSnapshot(camera.lat, camera.lng, camera.zoom, Modifier.fillMaxSize(), style = style, showDot = false)
        }
        if (live != null) {
            // As tall as the picture is drawn before its foot is cut off, so both have the same middle.
            Box(Modifier.fillMaxSize().wrapContentHeight(Alignment.Top, unbounded = true)) {
                AndroidView(
                    factory = {
                        (live.view.parent as? ViewGroup)?.removeView(live.view)
                        live.view
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .requiredHeight(this@BoxWithConstraints.maxHeight + SNAPSHOT_CROP)
                        .graphicsLayer { alpha = shown },
                )
            }
        }
    }
}

/**
 * The live map's zoom for a picture drawn at [pictureZoom]: the picture counts real pixels on tiles of
 * 256, the map counts pixels of [density] on tiles of 512.
 */
internal fun liveZoom(pictureZoom: Double, density: Float): Double = pictureZoom - 1 - ln(density.toDouble()) / ln(2.0)

/** The picture is drawn this much taller than it is shown (see [OpenFreeMapSnapshot]). */
internal val SNAPSHOT_CROP = 22.dp

/** A page has slid in and drawn itself by then. */
private const val AFTER_OPENING_MS = 450L
private const val FADE_MS = 260
private const val GLIDE_MS = 600
