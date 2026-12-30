package com.shahaabapps.watchdog.feature.geofence

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsSubway
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalAirport
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material.icons.filled.Park
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Work
import androidx.compose.ui.graphics.vector.ImageVector
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R

/** The selectable icons for a saved place, keyed by a stable string stored on the geofence. */
object PlaceIcons {

    val options: List<Pair<String, ImageVector>> = listOf(
        "home" to Icons.Filled.Home,
        "school" to Icons.Filled.School,
        "work" to Icons.Filled.Work,
        "mosque" to Icons.Filled.Mosque,
        "gym" to Icons.Filled.FitnessCenter,
        "park" to Icons.Filled.Park,
        "shop" to Icons.Filled.ShoppingBag,
        "food" to Icons.Filled.Restaurant,
        "hospital" to Icons.Filled.LocalHospital,
        "airport" to Icons.Filled.LocalAirport,
        "metro" to Icons.Filled.DirectionsSubway,
        "friends" to Icons.Filled.Groups,
        "family" to Icons.Filled.Favorite,
        "sport" to Icons.Filled.SportsSoccer,
        "place" to Icons.Filled.Place,
    )

    /**
     * The name of each place type, in [options] order. The + menu and the place
     * sheet's icon row both use this list, so they always offer the same types.
     */
    val names: List<Pair<String, String>> = listOf(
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
        "place" to str(R.string.p_other),
    )

    private val byKey = options.toMap()
    private val nameByKey = names.toMap()

    fun forKey(key: String?): ImageVector = byKey[key] ?: Icons.Filled.Place

    fun nameFor(key: String?): String = nameByKey[key] ?: str(R.string.p_other)
}
