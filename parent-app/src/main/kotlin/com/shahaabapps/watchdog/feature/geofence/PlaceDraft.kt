package com.shahaabapps.watchdog.feature.geofence

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

internal const val DEFAULT_RADIUS_M = 150f

internal enum class DrawMode { PIN, AREA }

/**
 * Adding a place on the map: what's being added (a pin of some type, or an area),
 * where, and which of its sheets is open. Taps only drop a place after the parent
 * picks a type from +; otherwise tapping / panning just looks around. Cancel in
 * the banner leaves this mode.
 */
@Stable
internal class PlaceDraft {
    var mode by mutableStateOf(DrawMode.PIN)
    var placing by mutableStateOf(false)
    var pending by mutableStateOf<Pair<Double, Double>?>(null)

    /** The new place's radius while its sheet is open, drawn live on the map. */
    var pendingRadius by mutableFloatStateOf(DEFAULT_RADIUS_M)
    var area by mutableStateOf<List<Pair<Double, Double>>>(emptyList())
    var selectedIcon by mutableStateOf("home")
    var showCategorySheet by mutableStateOf(false)
    var showCircleSheet by mutableStateOf(false)
    var showAreaSheet by mutableStateOf(false)

    /** A tap on the map while placing: drop the pin there, or add a corner to the area. */
    fun tap(lat: Double, lng: Double) {
        if (!placing) return
        when (mode) {
            DrawMode.PIN -> dropPin(lat, lng)
            DrawMode.AREA -> area = area + (lat to lng)
        }
    }

    /** Put the new place at [lat]/[lng] and open its sheet. */
    fun dropPin(lat: Double, lng: Double) {
        pending = lat to lng
        pendingRadius = DEFAULT_RADIUS_M
        showCircleSheet = true
    }

    /** A type picked from +: place a pin of it. */
    fun pickCategory(key: String) {
        mode = DrawMode.PIN; area = emptyList(); selectedIcon = key
        placing = true
        showCategorySheet = false
    }

    /** "Draw area" picked from +. */
    fun pickArea() {
        mode = DrawMode.AREA; pending = null
        placing = true
        showCategorySheet = false
    }

    /** Cancel in the placing banner: back to just looking at the map. */
    fun cancel() {
        placing = false
        pending = null
        area = emptyList()
        mode = DrawMode.PIN
    }

    /** "+ Save as place" on a Today stop: a Home pin there, with its sheet open. */
    fun saveStopAsPlace(lat: Double, lng: Double) {
        pending = lat to lng
        pendingRadius = DEFAULT_RADIUS_M
        selectedIcon = "home"
        mode = DrawMode.PIN
        placing = true
        showCircleSheet = true
    }

    fun dismissCircleSheet() {
        showCircleSheet = false; pending = null
    }

    fun circleSaved() {
        showCircleSheet = false; pending = null; placing = false
    }

    fun areaSaved() {
        showAreaSheet = false; area = emptyList(); placing = false; mode = DrawMode.PIN
    }

    /** [area] without the corner at [index] (put back with [restorePoint]). */
    fun removePoint(index: Int): Pair<Double, Double>? {
        if (index !in area.indices) return null
        val removed = area[index]
        area = area.filterIndexed { i, _ -> i != index }
        return removed
    }

    fun restorePoint(index: Int, point: Pair<Double, Double>) {
        area = area.toMutableList().apply { add(index.coerceAtMost(size), point) }
    }
}
