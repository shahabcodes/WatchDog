package com.shahaabapps.watchdog.feature.geofence

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Park
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.ui.graphics.vector.ImageVector
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.TileTone
import com.shahaabapps.watchdog.R

/** The colours a kind of place is drawn in. */
internal typealias PlaceHue = TileTone

/** The icons for a saved place, keyed by a stable string stored on the geofence. */
object PlaceIcons {

    /** What a place without a kind of its own is stored as ("Other"). */
    private const val OTHER = "place"

    /** The kinds offered for a new place, in the design's order. */
    private val offered = listOf("home", "mosque", "school", "family", "sport", "airport", "metro", "shop", "work", OTHER)

    /** The same kinds as the row of icons on a place's page, in the design's order there. */
    private val iconRow = listOf("home", "school", "mosque", "family", "sport", "airport", "metro", "shop", "work", OTHER)

    /** Every kind a saved place can have. The last five are no longer offered, but places saved with them keep their picture. */
    val options: List<Pair<String, ImageVector>> = listOf(
        "home" to OkIcons.Home,
        "mosque" to OkIcons.Mosque,
        "school" to OkIcons.School,
        "family" to OkIcons.Heart,
        "sport" to OkIcons.Ball,
        "airport" to OkIcons.Plane,
        "metro" to OkIcons.Metro,
        "shop" to OkIcons.Shop,
        "work" to OkIcons.Work,
        OTHER to OkIcons.Star,
        "gym" to Icons.Filled.FitnessCenter,
        "park" to Icons.Filled.Park,
        "food" to Icons.Filled.Restaurant,
        "hospital" to Icons.Filled.LocalHospital,
        "friends" to Icons.Filled.Groups,
    )

    private val byKey = options.toMap()
    private val nameByKey = mapOf(
        "home" to str(R.string.pb_place_home),
        "school" to str(R.string.pb_place_school),
        "work" to str(R.string.pb_place_work),
        "mosque" to str(R.string.pb_place_mosque),
        "gym" to str(R.string.pb_place_gym),
        "park" to str(R.string.pb_place_park),
        "shop" to str(R.string.pb_place_shop),
        "food" to str(R.string.pb_place_restaurant),
        "hospital" to str(R.string.pb_place_hospital),
        "airport" to str(R.string.pb_place_airport),
        "metro" to str(R.string.pb_place_metro),
        "friends" to str(R.string.p_friends_house),
        "family" to str(R.string.p_family),
        "sport" to str(R.string.qg_place_sport),
        OTHER to str(R.string.p_other),
    )
    private val hueByKey = mapOf(
        "home" to PlaceHue.BLUE,
        "mosque" to PlaceHue.GREEN,
        "school" to PlaceHue.BLUE,
        "family" to PlaceHue.CORAL,
        "sport" to PlaceHue.GREEN,
        "airport" to PlaceHue.BLUE,
        "metro" to PlaceHue.VIOLET,
        "shop" to PlaceHue.CORAL,
        "work" to PlaceHue.GREY,
        "gym" to PlaceHue.GREEN,
        "park" to PlaceHue.GREEN,
        "food" to PlaceHue.CORAL,
        "hospital" to PlaceHue.CORAL,
        "friends" to PlaceHue.CORAL,
    )

    /** The name of each kind offered in "Add a place", by its key. */
    val names: List<Pair<String, String>> = offered.map { it to nameFor(it) }

    /** The icons a place's page offers: the design's row, and first the place's own [current] one when it is not in it. */
    fun rowFor(current: String): List<String> =
        if (current in iconRow || current !in byKey) iconRow else listOf(current) + iconRow

    fun forKey(key: String?): ImageVector = byKey[key] ?: OkIcons.Star

    fun nameFor(key: String?): String = nameByKey[key] ?: str(R.string.p_other)

    /** The colours of a kind of place. */
    internal fun hueFor(key: String?): PlaceHue = hueByKey[key] ?: PlaceHue.YELLOW
}
