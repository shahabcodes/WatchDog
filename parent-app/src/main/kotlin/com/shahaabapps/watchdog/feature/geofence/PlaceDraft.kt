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

    /** The name the New place sheet starts with (a Today stop's address), or null for the type's name. */
    var pendingName by mutableStateOf<String?>(null)

    /** The place comes from a Today stop: closing its sheet goes back to Today. */
    var fromToday by mutableStateOf(false)

    /**
     * "+ Save as place" on a Today stop: the New place sheet, pinned at the stop
     * and named after its [address]. Not placing: there's nothing to tap, so no
     * "Tap the map" banner, and nothing left behind when the sheet closes.
     */
    fun saveStopAsPlace(lat: Double, lng: Double, address: String?) {
        pending = lat to lng
        pendingRadius = DEFAULT_RADIUS_M
        pendingName = address?.ifBlank { null }
        selectedIcon = "place"
        mode = DrawMode.PIN
        placing = false
        fromToday = true
        showCircleSheet = true
    }

    /** The New place sheet closed without saving. */
    fun dismissCircleSheet() {
        showCircleSheet = false; pending = null; pendingName = null; fromToday = false
    }

    fun circleSaved() {
        showCircleSheet = false; pending = null; placing = false; pendingName = null; fromToday = false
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
