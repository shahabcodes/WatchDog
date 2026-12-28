package com.shahaabapps.watchdog.util

import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import java.time.LocalTime

/** OpenFreeMap "liberty" vector style — free, OpenStreetMap-based, no API key. */
const val OPENFREEMAP_STYLE = "https://tiles.openfreemap.org/styles/liberty"

/** OpenFreeMap "dark" vector style, used at night. */
const val OPENFREEMAP_DARK_STYLE = "https://tiles.openfreemap.org/styles/dark"

/** Default camera pitch so the map shows a 3D (tilted, building-extruded) view. */
const val MAP_TILT_DEGREES = 50.0

/** True between 18:00 and 06:00 local time — when the map should go dark. */
fun isNightNow(): Boolean = isNightHour(LocalTime.now().hour)

/** The hour the map goes light in the morning, and dark in the evening. */
private const val DAY_START_HOUR = 6
private const val NIGHT_START_HOUR = 18

/** True for hours 18–23 and 0–5. */
internal fun isNightHour(hour: Int): Boolean = hour < DAY_START_HOUR || hour >= NIGHT_START_HOUR

/**
 * The map styles a parent can pick (Settings → Map style). OpenFreeMap's own
 * "3D" option is just the Liberty vector style rendered with a camera pitch
 * (the style extrudes buildings when tilted), so 3D = Liberty + tilt here.
 * [AUTO] is Liberty by day, Dark at night.
 *
 * Every style follows the app's theme: while the app is dark the map is dark
 * too (keeping the style's tilt), so a dark screen never holds a bright map.
 */
enum class MapStyle(
    val label: String,
    val description: String,
    private val styleUrl: String,
    val tiltDegrees: Double,
    private val auto: Boolean = false,
) {
    THREE_D("3D", str(R.string.p_tilted_view_with_buildings), OPENFREEMAP_STYLE, MAP_TILT_DEGREES),
    LIBERTY(str(R.string.p_standard), str(R.string.p_flat_detailed_streets), OPENFREEMAP_STYLE, 0.0),
    BRIGHT(str(R.string.p_bright), str(R.string.p_light_high_contrast), "https://tiles.openfreemap.org/styles/bright", 0.0),
    POSITRON(str(R.string.p_muted), str(R.string.p_soft_low_contrast_colours), "https://tiles.openfreemap.org/styles/positron", 0.0),
    DARK(str(R.string.p_dark), str(R.string.p_dark_everywhere), OPENFREEMAP_DARK_STYLE, 0.0),
    AUTO(str(R.string.p_auto), str(R.string.p_dark_at_night_light_by_day), OPENFREEMAP_STYLE, 0.0, auto = true);

    /**
     * The tile style URL to load: the dark style while the app is dark
     * ([appDark]) or, for [auto], at night; the chosen style otherwise.
     */
    fun resolvedStyleUrl(appDark: Boolean = false): String = resolvedStyleUrl(appDark, isNightNow())

    internal fun resolvedStyleUrl(appDark: Boolean, night: Boolean): String =
        if (showsDark(appDark, night)) OPENFREEMAP_DARK_STYLE else styleUrl

    /** A short cache-key token that varies when the resolved style changes. */
    fun cacheToken(appDark: Boolean = false): String = cacheToken(appDark, isNightNow())

    internal fun cacheToken(appDark: Boolean, night: Boolean): String =
        if (showsDark(appDark, night)) "$name-dark" else name

    private fun showsDark(appDark: Boolean, night: Boolean): Boolean = appDark || (auto && night)

    companion object {
        val DEFAULT = THREE_D
        fun from(name: String?): MapStyle =
            entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}
