package com.shahaabapps.watchdog.feature.geofence

import com.shahaabapps.core.model.ChildLocation
import com.shahaabapps.core.model.GeoMath
import com.shahaabapps.core.model.Geofence
import com.shahaabapps.core.model.GeofenceTrigger
import com.shahaabapps.core.model.TravelStop
import com.shahaabapps.core.ui.text.AppText
import com.shahaabapps.core.ui.text.amPm
import com.shahaabapps.core.ui.text.kilometres
import com.shahaabapps.core.ui.text.shortDistance
import com.shahaabapps.core.ui.text.shortDuration
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.home.Whereabouts
import com.shahaabapps.watchdog.feature.home.headline
import com.shahaabapps.watchdog.feature.home.isHomePlace
import com.shahaabapps.watchdog.feature.travel.TravelStopItem
import com.shahaabapps.watchdog.util.HOURS_PER_HALF_DAY
import com.shahaabapps.watchdog.util.MINUTES_PER_DAY
import com.shahaabapps.watchdog.util.MINUTES_PER_HOUR
import com.shahaabapps.watchdog.util.MINUTE_MS
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

// Plain text for the map, its places and the Today view (no Compose), so it can
// be unit tested.

/** Past this the "Updated …" pill turns amber and warns the location may be out of date. */
internal const val OUTDATED_FIX_MS = 10 * MINUTE_MS

/** Below this distance (km) a day with no places counts as no trips. */
private const val NO_TRIP_KM = 0.05

/** "2 min ago" / "just now" from an age in millis. */
internal fun agoLabel(ageMs: Long): String {
    val mins = ageMs / MINUTE_MS
    return when {
        mins < 1 -> str(R.string.pb_just_now)
        mins < MINUTES_PER_HOUR -> str(R.string.p_x_min_ago, mins)
        mins < MINUTES_PER_DAY -> str(R.string.p_x_h_ago, mins / MINUTES_PER_HOUR)
        else -> str(R.string.p_x_d_ago, mins / MINUTES_PER_DAY)
    }
}

/** The pill saying how fresh the live location is; an old one says it may be out of date. */
internal fun freshnessLabel(ageMs: Long): String =
    if (ageMs > OUTDATED_FIX_MS) str(
        R.string.p_updated_x_may_be_out_of_date,
        agoLabel(ageMs),
    ) else str(R.string.p_updated_x, agoLabel(ageMs))

/** A starting name for a new place of this type ("" for Other, so the parent names it). */
internal fun categoryName(key: String): String =
    if (key == "place") "" else PlaceIcons.nameFor(key)

internal fun triggerFor(enter: Boolean, exit: Boolean): GeofenceTrigger = when {
    enter && exit -> GeofenceTrigger.ENTER_EXIT
    exit -> GeofenceTrigger.EXIT
    else -> GeofenceTrigger.ENTER
}

internal fun radiusDescription(radius: Float): String = str(R.string.pb_x_metres, radius.toInt())

/** Under a place in the list: which messages it sends ("Tells you when a child arrives or leaves"), or "No messages". */
internal fun placeMessagesLine(geofence: Geofence): String {
    val arrives = geofence.active && geofence.trigger != GeofenceTrigger.EXIT
    val leaves = geofence.active && geofence.trigger != GeofenceTrigger.ENTER
    return when {
        arrives && leaves -> str(R.string.px_tells_you_when_a_child_arrives_or_leaves)
        arrives -> str(R.string.px_tells_you_when_a_child_arrives)
        leaves -> str(R.string.px_tells_you_when_a_child_leaves)
        else -> str(R.string.px_no_messages)
    }
}

/** "Arrived at School" / "Left School", by the saved name, else the event's, else "a place". */
internal fun placeEventTitle(entered: Boolean, savedName: String?, eventName: String): String {
    val place = savedName ?: eventName.ifBlank { str(R.string.pb_a_place) }
    return if (entered) str(R.string.p_arrived_at_x, place) else str(R.string.p_left_x, place)
}

/**
 * The Today sheet's header: "3 places · 4.2 km", "Stayed at 1 place" when they
 * barely moved (no "0.0 km"), or that there were no trips.
 */
internal fun daySummary(placesCount: Int, distanceKm: Double, dateLabel: String): String {
    val places = if (placesCount == 1) str(R.string.pb_1_place) else str(R.string.pb_x_places, placesCount)
    return when {
        placesCount == 0 && distanceKm < NO_TRIP_KM ->
            if (dateLabel == str(R.string.p_today)) str(R.string.pb_no_trips_yet_today) else str(R.string.pb_no_trips_this_day)
        distanceKm < SHOWN_KM -> str(R.string.p_stayed_at_x, places)
        else -> "$places · ${kilometres(distanceKm)}"
    }
}

/** What TalkBack says for the Places button: "Places, 2 saved". */
internal fun placesButtonDescription(count: Int): String =
    if (count == 0) str(R.string.p_places_none_saved_yet) else str(R.string.p_places_x_saved, count)

/** Distances under this would read "0.0 km", so they aren't shown. */
private const val SHOWN_KM = 0.1

/** "3.1 km in 12m": the way between an older stop and the next one. */
internal fun legLabel(newer: TravelStop, older: TravelStop): String {
    val meters = GeoMath.distanceMeters(
        older.latitude, older.longitude, newer.latitude, newer.longitude,
    )
    val gapMin = ((newer.arrivalMillis - older.departureMillis) / MINUTE_MS).coerceAtLeast(0)
    val dist = shortDistance(meters.toDouble())
    return str(R.string.py_x_in_x, dist, durationShort(gapMin))
}

/** The same, and for how long no position came in on that way ([silentMinutes]) when there was such a time. */
internal fun legWords(newer: TravelStop, older: TravelStop, silent: Long): String {
    val leg = legLabel(newer, older)
    return if (silent <= 0) leg else str(R.string.qt_x_no_position_for_x, leg, durationShort(silent))
}

/** A stop's name in the timeline. */
internal fun stopTitle(item: TravelStopItem): String =
    item.placeName ?: item.address ?: if (item.current) str(R.string.p_current_location) else str(R.string.p_stop)

/**
 * "2:10 PM to 3:05 PM, 55m"; "2:10 PM to now, 55m" for a stay that is still going on; "Here now" for
 * a place they have only just got to.
 */
internal fun stopDetail(
    item: TravelStopItem,
    time: (Long) -> String = { timeLabel(it) },
    nowMs: Long = System.currentTimeMillis(),
): String = when {
    item.current -> str(R.string.p_here_now)
    item.stillThere -> {
        val minutes = ((nowMs - item.stop.arrivalMillis) / MINUTE_MS).coerceAtLeast(0)
        str(R.string.qt_x_to_now_x, time(item.stop.arrivalMillis), durationShort(minutes))
    }
    else ->
        str(
            R.string.py_x_to_x_x,
            time(item.stop.arrivalMillis),
            time(item.stop.departureMillis),
            durationShort(item.stop.durationMinutes),
        )
}

/** "1h 30m" / "45m" / "2h". */
internal fun durationShort(minutes: Long): String = shortDuration(minutes.toInt())

private val playbackTimeFormatter: DateTimeFormatter get() = DateTimeFormatter.ofPattern("h:mm a", AppText.locale())
private val playbackDateFormatter: DateTimeFormatter get() = DateTimeFormatter.ofPattern("EEE, MMM d", AppText.locale())

internal fun timeLabel(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
    Instant.ofEpochMilli(millis).atZone(zone).toLocalTime().format(playbackTimeFormatter)

/** "8:05 AM" from minutes after midnight. */
internal fun minuteLabel(min: Int): String {
    val h = min / MINUTES_PER_HOUR
    val m = min % MINUTES_PER_HOUR
    val ampm = amPm(h)
    val h12 = when {
        h == 0 -> HOURS_PER_HALF_DAY
        h > HOURS_PER_HALF_DAY -> h - HOURS_PER_HALF_DAY
        else -> h
    }
    return "%d:%02d %s".format(h12, m, ampm)
}

/** "Today", "Yesterday", the weekday for the other days "Which day?" offers, else "Mon, Mar 3". */
internal fun dateLabel(date: LocalDate, today: LocalDate = LocalDate.now()): String = when {
    date == today -> str(R.string.p_today)
    date == today.minusDays(1) -> str(R.string.p_yesterday)
    date in quickDays(today) -> date.format(DateTimeFormatter.ofPattern("EEEE", AppText.locale()))
    else -> date.format(playbackDateFormatter)
}

/** A day's name inside a line ("Leo, today", "4 places, yesterday"); a weekday or a date keeps its capitals. */
internal fun inSentence(dateLabel: String): String =
    if (dateLabel == str(R.string.p_today) || dateLabel == str(R.string.p_yesterday)) dateLabel.lowercase() else dateLabel

/**
 * Where a child is, from their last position and the saved places: the nearest
 * active place whose circle holds them (as Home and their own page work it out),
 * else the street they are [near]. Until the places have loaded ([places] null)
 * the place this phone [remembered] for them stands in.
 */
internal fun whereaboutsOf(
    name: String,
    location: ChildLocation?,
    places: List<Geofence>?,
    remembered: String?,
    near: String?,
): Whereabouts {
    if (location == null) return Whereabouts(name, known = false)
    val inside = places
        ?.filter { it.active }
        ?.mapNotNull { g ->
            val d = GeoMath.distanceMeters(location.latitude, location.longitude, g.latitude, g.longitude)
            if (d <= g.radiusMeters) g to d else null
        }
        ?.minByOrNull { it.second }
        ?.first
    val placeName = if (places != null) inside?.name?.ifBlank { str(R.string.p_a_saved_place) } else remembered
    val home = if (inside != null) isHomePlace(inside.name, inside.icon) else placeName?.let { isHomePlace(it, "") } == true
    return Whereabouts(name, known = true, place = placeName, home = home, near = near)
}

/**
 * The live map's headline (prototype "Leo is home"): Home's own sentence for one
 * child, or the street they are near when they are at no saved place.
 */
internal fun liveHeadline(where: Whereabouts): String =
    if (where.atNoSavedPlace() && where.near != null) {
        str(R.string.p_near_x, where.near)
    } else {
        headline(listOf(where))
    }

/** Found, but at no saved place and not at home. */
private fun Whereabouts.atNoSavedPlace(): Boolean = known && place == null && !home

/**
 * The replay's headline (prototype "On the way to football" / "Home"): the stop
 * the moment [tMs] falls in, or that they were on the way between two. Looking
 * back, the way's end is known: it is the next stop of that day, and when that
 * is a saved place the headline names it ("On the way to School", "On the way
 * home"). A way with no stop after it yet, or one that ends at no saved place,
 * stays "On the way": where a child is heading is not known before they arrive.
 */
internal fun momentHeadline(stops: List<TravelStopItem>, tMs: Long): String {
    val at = stops.firstOrNull { !it.current && tMs in it.stop.arrivalMillis..it.stop.departureMillis }
        ?: stops.firstOrNull { (it.current || it.stillThere) && tMs >= it.stop.arrivalMillis }
    val place = at?.placeName ?: at?.address
    return when {
        at == null -> wayHeadline(stops, tMs)
        place == null -> str(R.string.p_stop)
        isHomePlace(place, at.placeIcon.orEmpty()) -> str(R.string.p_home)
        else -> str(R.string.p_at_x, place)
    }
}

/** "On the way to School" for a way that ended at a saved place; "On the way" for any other. */
private fun wayHeadline(stops: List<TravelStopItem>, tMs: Long): String {
    val next = stops.filter { it.stop.arrivalMillis > tMs }.minByOrNull { it.stop.arrivalMillis }
    val saved = next?.placeName?.ifBlank { null } ?: return str(R.string.py_on_the_way)
    val home = isHomePlace(saved, next?.placeIcon.orEmpty())
    return if (home) str(R.string.ph_on_the_way_home) else str(R.string.ph_on_the_way_to_x, saved)
}

/**
 * A line of "Latest arrivals" (prototype "Leo got home", "Leo left school",
 * "Emma arrived at Grandma's"). Without the child's name it stays "Arrived at
 * School" / "Left School".
 */
internal fun arrivalLine(childName: String?, entered: Boolean, savedName: String?, eventName: String, home: Boolean): String {
    val who = childName?.ifBlank { null } ?: return placeEventTitle(entered, savedName, eventName)
    val place = savedName?.ifBlank { null } ?: eventName.ifBlank { str(R.string.pb_a_place) }
    return when {
        entered && home -> str(R.string.py_x_got_home, who)
        entered -> str(R.string.py_x_arrived_at_x, who, place)
        else -> str(R.string.py_x_left_x, who, place)
    }
}

/** When something happened: the clock time today ("4:46 PM"), else the day ("Mon, Mar 3"), so an old line isn't read as today's. */
internal fun eventTime(millis: Long, zone: ZoneId = ZoneId.systemDefault(), today: LocalDate = LocalDate.now(zone)): String {
    if (millis <= 0) return ""
    val day = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
    return if (day == today) timeLabel(millis, zone) else day.format(playbackDateFormatter)
}
