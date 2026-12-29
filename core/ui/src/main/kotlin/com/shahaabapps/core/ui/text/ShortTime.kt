package com.shahaabapps.core.ui.text

import com.shahaabapps.core.ui.R
import java.util.Locale

private const val MINUTES_PER_HOUR = 60
private const val NOON = 12
private const val METERS_PER_KM = 1000.0

/** "1h 45m", "2h", "54m": a length of time in the fewest letters, in the app's language. */
fun shortDuration(minutes: Int): String {
    val h = minutes / MINUTES_PER_HOUR
    val m = minutes % MINUTES_PER_HOUR
    return when {
        h > 0 && m > 0 -> str(R.string.ui_dur_h_m, h, m)
        h > 0 -> str(R.string.ui_dur_h, h)
        else -> str(R.string.ui_dur_m, m)
    }
}

/** "2h": whole hours, also for none ("0h"). */
fun shortHours(hours: Int): String = str(R.string.ui_dur_h, hours)

/** "AM" or "PM" for an hour of the day, in the app's language. */
fun amPm(hour24: Int): String = str(if (hour24 < NOON) R.string.ui_am else R.string.ui_pm)

/** "4.2 km": the digits stay the same in every language. */
fun kilometres(km: Double): String = str(R.string.ui_km, "%.1f".format(Locale.US, km))

/** "4.2 km" from a kilometre up, "350 m" under it. */
fun shortDistance(meters: Double): String =
    if (meters >= METERS_PER_KM) kilometres(meters / METERS_PER_KM) else str(R.string.ui_m, meters.toInt())
