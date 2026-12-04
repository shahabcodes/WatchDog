package com.shahaabapps.watchdog.feature.geofence

import com.shahaabapps.core.model.GeoMath
import com.shahaabapps.core.model.Geofence
import com.shahaabapps.core.model.GeofenceShape
import com.shahaabapps.core.model.GeofenceTrigger
import com.shahaabapps.core.model.TravelStop
import com.shahaabapps.watchdog.feature.travel.TravelStopItem
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// Plain text for the map, its places and the Today view (no Compose), so it can
// be unit tested.

/** Past this the "Updated …" pill turns amber and warns the location may be out of date. */
internal const val OUTDATED_FIX_MS = 10 * 60_000L

/** "2 min ago" / "just now" from an age in millis. */
internal fun agoLabel(ageMs: Long): String {
    val mins = ageMs / 60_000
    return when {
        mins < 1 -> "just now"
        mins < 60 -> "$mins min ago"
        mins < 1440 -> "${mins / 60} h ago"
        else -> "${mins / 1440} d ago"
    }
}

/** The pill saying how fresh the live location is; an old one says it may be out of date. */
internal fun freshnessLabel(ageMs: Long): String =
    if (ageMs > OUTDATED_FIX_MS) "Updated ${agoLabel(ageMs)} · may be out of date" else "Updated ${agoLabel(ageMs)}"

/** "2 min ago" for an event at [millis]; blank when unknown. */
internal fun relativeTime(millis: Long, now: Long = System.currentTimeMillis()): String {
    if (millis <= 0) return ""
    val diff = now - millis
    val mins = diff / 60_000
    return when {
        mins < 1 -> "just now"
        mins < 60 -> "$mins min ago"
        mins < 1440 -> "${mins / 60} h ago"
        else -> "${mins / 1440} d ago"
    }
}

/** A starting name for a new place of this type ("" for Other, so the parent names it). */
internal fun categoryName(key: String): String =
    if (key == "place") "" else PlaceIcons.nameFor(key)

/** "a school" — what the placing banner says a tap will drop. */
internal fun categoryLabel(key: String): String = when (key) {
    "place", "" -> "a place"
    else -> "a ${PlaceIcons.nameFor(key).lowercase()}"
}

internal fun placingHint(area: Boolean, selectedIcon: String): String =
    if (area) "Tap points to outline an area (3 or more)" else "Tap the map to drop ${categoryLabel(selectedIcon)}"

/** "3 points" while outlining an area. */
internal fun pointsLabel(count: Int): String = "$count point${if (count == 1) "" else "s"}"

internal fun triggerFor(enter: Boolean, exit: Boolean): GeofenceTrigger = when {
    enter && exit -> GeofenceTrigger.ENTER_EXIT
    exit -> GeofenceTrigger.EXIT
    else -> GeofenceTrigger.ENTER
}

/** "Tell me when Leo arrives" / "… leaves" ("they" before the name is known). */
internal fun alertToggleTitle(childName: String?, arrive: Boolean): String {
    val who = childName?.ifBlank { null }
    return if (arrive) {
        if (who != null) "Tell me when $who arrives" else "Tell me when they arrive"
    } else {
        if (who != null) "Tell me when $who leaves" else "Tell me when they leave"
    }
}

internal fun radiusLabel(radius: Float): String = "Size: ${radius.toInt()} m around the pin"

internal fun radiusDescription(radius: Float): String = "${radius.toInt()} metres"

/** "Area · 5 points" or "150 m radius", under a place in the list. */
internal fun placeDetail(geofence: Geofence): String =
    if (geofence.shape == GeofenceShape.POLYGON) "Area · ${geofence.points.size} points"
    else "${geofence.radiusMeters.toInt()} m radius"

/** "Arrived at School" / "Left School", by the saved name, else the event's, else "a place". */
internal fun placeEventTitle(entered: Boolean, savedName: String?, eventName: String): String =
    "${if (entered) "Arrived at" else "Left"} ${savedName ?: eventName.ifBlank { "a place" }}"

/** The Today sheet's header: "3 places · 4.2 km", or that there were no trips. */
internal fun daySummary(placesCount: Int, distanceKm: Double, dateLabel: String): String =
    if (placesCount == 0 && distanceKm < 0.05) {
        "No trips ${if (dateLabel == "Today") "yet today" else "this day"}"
    } else {
        "$placesCount place${if (placesCount == 1) "" else "s"} · ${"%.1f".format(distanceKm)} km"
    }

/** "12 min · 3.1 km" travel between an older stop and the newer one above it. */
internal fun legLabel(newer: TravelStop, older: TravelStop): String {
    val meters = GeoMath.distanceMeters(
        older.latitude, older.longitude, newer.latitude, newer.longitude,
    )
    val gapMin = ((newer.arrivalMillis - older.departureMillis) / 60_000L).coerceAtLeast(0)
    val dist = if (meters >= 1000) "%.1f km".format(meters / 1000.0) else "${meters.toInt()} m"
    return "↕ ${durationShort(gapMin)} · $dist"
}

/** "Home 7:50 → Office 16:05" endpoints of the day (null when no recorded stops). */
internal fun dayDigest(stops: List<TravelStopItem>, time: (Long) -> String = { timeLabel(it) }): String? {
    val recorded = stops.filter { !it.current }
    if (recorded.isEmpty()) return null
    val chrono = recorded.sortedBy { it.stop.arrivalMillis }
    val first = chrono.first()
    val last = chrono.last()
    fun name(it: TravelStopItem) = it.placeName ?: it.address ?: "a stop"
    return if (chrono.size == 1) {
        "${name(first)} · ${time(first.stop.arrivalMillis)}"
    } else {
        "${name(first)} ${time(first.stop.arrivalMillis)} → ${name(last)} ${time(last.stop.arrivalMillis)}"
    }
}

/** A stop's name in the timeline. */
internal fun stopTitle(item: TravelStopItem): String =
    item.placeName ?: item.address ?: if (item.current) "Current location" else "Stop"

/** "2:10 PM – 3:05 PM · 55m", or "Here now" for where they are. */
internal fun stopDetail(item: TravelStopItem, time: (Long) -> String = { timeLabel(it) }): String =
    if (item.current) {
        "Here now"
    } else {
        "${time(item.stop.arrivalMillis)} – ${time(item.stop.departureMillis)} · ${durationShort(item.stop.durationMinutes)}"
    }

/** "1h 30m" / "45m" / "2h". */
internal fun durationShort(minutes: Long): String {
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h > 0 && m > 0 -> "${h}h ${m}m"
        h > 0 -> "${h}h"
        else -> "${m}m"
    }
}

private val playbackTimeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
private val playbackDateFormatter = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())

internal fun timeLabel(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
    Instant.ofEpochMilli(millis).atZone(zone).toLocalTime().format(playbackTimeFormatter)

/** "8:05 AM" from minutes after midnight. */
internal fun minuteLabel(min: Int): String {
    val h = min / 60
    val m = min % 60
    val ampm = if (h < 12) "AM" else "PM"
    val h12 = when {
        h == 0 -> 12
        h > 12 -> h - 12
        else -> h
    }
    return "%d:%02d %s".format(h12, m, ampm)
}

/** "Today", else "Mon, Mar 3". */
internal fun dateLabel(date: LocalDate, today: LocalDate = LocalDate.now()): String =
    if (date == today) "Today" else date.format(playbackDateFormatter)
