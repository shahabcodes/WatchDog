package com.shahaabapps.watchdog.feature.geofence

import com.shahaabapps.core.model.GeoMath
import com.shahaabapps.core.model.Geofence
import com.shahaabapps.core.model.GeofenceShape
import com.shahaabapps.core.model.GeofenceTrigger
import com.shahaabapps.core.model.TravelStop
import com.shahaabapps.core.ui.text.amPm
import com.shahaabapps.core.ui.text.kilometres
import com.shahaabapps.core.ui.text.shortDistance
import com.shahaabapps.core.ui.text.shortDuration
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.travel.TravelStopItem
import com.shahaabapps.watchdog.util.HOURS_PER_HALF_DAY
import com.shahaabapps.watchdog.util.MINUTES_PER_DAY
import com.shahaabapps.watchdog.util.MINUTES_PER_HOUR
import com.shahaabapps.watchdog.util.MINUTE_MS
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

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

/** "2 min ago" for an event at [millis]; blank when unknown. */
internal fun relativeTime(millis: Long, now: Long = System.currentTimeMillis()): String {
    if (millis <= 0) return ""
    return agoLabel(now - millis)
}

/** A starting name for a new place of this type ("" for Other, so the parent names it). */
internal fun categoryName(key: String): String =
    if (key == "place") "" else PlaceIcons.nameFor(key)

/** "a school" — what the placing banner says a tap will drop. */
internal fun categoryLabel(key: String): String = when (key) {
    "place", "" -> str(R.string.pb_a_place)
    else -> str(R.string.pb_a_x, PlaceIcons.nameFor(key).lowercase())
}

internal fun placingHint(area: Boolean, selectedIcon: String): String =
    if (area) str(R.string.p_tap_points_to_outline_an_area_3_or) else str(R.string.p_tap_the_map_to_drop_x, categoryLabel(selectedIcon))

/** "3 points" while outlining an area. */
internal fun pointsLabel(count: Int): String =
    if (count == 1) str(R.string.pb_1_point) else str(R.string.pb_x_points, count)

internal fun triggerFor(enter: Boolean, exit: Boolean): GeofenceTrigger = when {
    enter && exit -> GeofenceTrigger.ENTER_EXIT
    exit -> GeofenceTrigger.EXIT
    else -> GeofenceTrigger.ENTER
}

/** "Tell me when Leo arrives" / "… leaves" ("they" before the name is known). */
internal fun alertToggleTitle(childName: String?, arrive: Boolean): String {
    val who = childName?.ifBlank { null }
    return if (arrive) {
        if (who != null) str(R.string.p_tell_me_when_x_arrives, who) else str(R.string.p_tell_me_when_they_arrive)
    } else {
        if (who != null) str(R.string.p_tell_me_when_x_leaves, who) else str(R.string.p_tell_me_when_they_leave)
    }
}

internal fun radiusLabel(radius: Float): String = str(R.string.p_size_x_m_around_the_pin, radius.toInt())

internal fun radiusDescription(radius: Float): String = str(R.string.pb_x_metres, radius.toInt())

/** "Area · 5 points" or "150 m radius", under a place in the list. */
internal fun placeDetail(geofence: Geofence): String =
    if (geofence.shape == GeofenceShape.POLYGON) str(R.string.p_area_x_points, geofence.points.size)
    else str(R.string.p_x_m_radius, geofence.radiusMeters.toInt())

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

/** "12 min · 3.1 km" travel between an older stop and the newer one above it. */
internal fun legLabel(newer: TravelStop, older: TravelStop): String {
    val meters = GeoMath.distanceMeters(
        older.latitude, older.longitude, newer.latitude, newer.longitude,
    )
    val gapMin = ((newer.arrivalMillis - older.departureMillis) / MINUTE_MS).coerceAtLeast(0)
    val dist = shortDistance(meters.toDouble())
    return "↕ ${durationShort(gapMin)} · $dist"
}

/** "Home 7:50 → Office 16:05" endpoints of the day (null when no recorded stops). */
internal fun dayDigest(stops: List<TravelStopItem>, time: (Long) -> String = { timeLabel(it) }): String? {
    val recorded = stops.filter { !it.current }
    if (recorded.isEmpty()) return null
    val chrono = recorded.sortedBy { it.stop.arrivalMillis }
    val first = chrono.first()
    val last = chrono.last()
    fun name(it: TravelStopItem) = it.placeName ?: it.address ?: str(R.string.pb_a_stop)
    return if (chrono.size == 1) {
        "${name(first)} · ${time(first.stop.arrivalMillis)}"
    } else {
        "${name(first)} ${time(first.stop.arrivalMillis)} → ${name(last)} ${time(last.stop.arrivalMillis)}"
    }
}

/** A stop's name in the timeline. */
internal fun stopTitle(item: TravelStopItem): String =
    item.placeName ?: item.address ?: if (item.current) str(R.string.p_current_location) else str(R.string.p_stop)

/** "2:10 PM – 3:05 PM · 55m", or "Here now" for where they are. */
internal fun stopDetail(item: TravelStopItem, time: (Long) -> String = { timeLabel(it) }): String =
    if (item.current) {
        str(R.string.p_here_now)
    } else {
        "${time(item.stop.arrivalMillis)} – ${time(item.stop.departureMillis)} · ${durationShort(item.stop.durationMinutes)}"
    }

/** "1h 30m" / "45m" / "2h". */
internal fun durationShort(minutes: Long): String = shortDuration(minutes.toInt())

private val playbackTimeFormatter: DateTimeFormatter get() = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
private val playbackDateFormatter: DateTimeFormatter get() = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())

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

/** "Today", else "Mon, Mar 3". */
internal fun dateLabel(date: LocalDate, today: LocalDate = LocalDate.now()): String =
    if (date == today) str(R.string.p_today) else date.format(playbackDateFormatter)
