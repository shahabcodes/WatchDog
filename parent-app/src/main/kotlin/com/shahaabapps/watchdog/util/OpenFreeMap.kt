package com.shahaabapps.watchdog.util

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style

/** A background darker than this means the app is showing its dark theme. */
internal const val DARK_BELOW = 0.5f

@Composable
fun OpenFreeMap(
    controller: OpenFreeMapController,
    modifier: Modifier = Modifier,
    gesturesEnabled: Boolean = true,
    style: MapStyle = MapStyle.DEFAULT,
    onMapClick: ((lat: Double, lng: Double) -> Unit)? = null,
    overlay: (DrawScope.() -> Unit)? = null,
    pulseOverlay: (DrawScope.() -> Unit)? = null,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val clickState = rememberUpdatedState(onMapClick)
    val styleState = rememberUpdatedState(style)
    // The map follows the app's theme: dark while the app is dark.
    val appDark = MaterialTheme.colorScheme.background.luminance() < DARK_BELOW
    val darkState = rememberUpdatedState(appDark)

    val mapView = remember {
        MapLibre.getInstance(context)
        MapView(context).apply { onCreate(null) }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        mapView.getMapAsync { map ->
            controller.map = map
            map.setMaxZoomPreference(CLOSEST_ZOOM)
            val chosen = styleState.value
            map.setStyle(Style.Builder().fromUri(chosen.resolvedStyleUrl(darkState.value)))
            val (lat, lng, zoom) = controller.initial
            // The 3D style extrudes buildings when the camera is pitched; other
            // styles start flat. Recenters via newLatLngZoom keep the tilt.
            map.cameraPosition = CameraPosition.Builder()
                .target(LatLng(lat, lng))
                .zoom(zoom)
                .tilt(chosen.tiltDegrees)
                .build()
            map.uiSettings.apply {
                setAllGesturesEnabled(gesturesEnabled)
                isTiltGesturesEnabled = true // let the user flatten / change the 3D angle
                isRotateGesturesEnabled = true
                isCompassEnabled = true
                isLogoEnabled = false
                isAttributionEnabled = false
            }
            map.addOnCameraMoveListener { controller.tick.intValue++ }
            map.addOnCameraIdleListener { controller.tick.intValue++ }
            map.addOnMapClickListener { point ->
                clickState.value?.invoke(point.latitude, point.longitude)
                true
            }
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            controller.map = null
            mapView.onStop()
            mapView.onDestroy()
        }
    }

    LaunchedEffect(gesturesEnabled) {
        controller.map?.uiSettings?.apply {
            setAllGesturesEnabled(gesturesEnabled)
            isTiltGesturesEnabled = gesturesEnabled
            isRotateGesturesEnabled = gesturesEnabled
        }
    }

    // Re-style the live map when the parent changes the Map style setting or the app's theme,
    // reapplying the style's tilt so 3D stays tilted and flat styles flatten.
    LaunchedEffect(style, appDark) {
        val map = controller.map ?: return@LaunchedEffect
        map.setStyle(Style.Builder().fromUri(style.resolvedStyleUrl(appDark)))
        val current = map.cameraPosition
        map.cameraPosition = CameraPosition.Builder(current)
            .tilt(style.tiltDegrees)
            .build()
    }

    Box(modifier = modifier) {
        AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())
        if (overlay != null) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                controller.tick.intValue // observe → redraw when the camera moves
                if (controller.map != null) overlay()
            }
        }
        // A SEPARATE layer for anything that animates every frame (e.g. the live
        // location pulse). Keeping it out of the main overlay means the expensive
        // geofence / route / marker drawing above only repaints when the camera
        // moves — not 60×/sec — which is what made the map janky off-charge.
        if (pulseOverlay != null) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                controller.tick.intValue // follow the camera
                if (controller.map != null) pulseOverlay()
            }
        }
    }
}
