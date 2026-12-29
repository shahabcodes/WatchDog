package com.shahaabapps.shield.feature.kid

import com.shahaabapps.core.model.TimeWindow
import com.shahaabapps.core.ui.text.shortDuration
import com.shahaabapps.core.ui.text.shortHours
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.MINUTES_PER_HOUR
import com.shahaabapps.shield.R
import com.shahaabapps.shield.SECONDS_PER_MINUTE
import com.shahaabapps.shield.feature.rules.clock

/** From this interval on, a watched app's screenshots are described in minutes. */
private const val MINUTES_WORDING_FROM_SECONDS = 300

/**
 * How Shield names a blocked app everywhere the child sees it: the block screen
 * ("YouTube is off for now"), My apps and My time.
 */
internal const val OFF_FOR_NOW = "closed for now"

/** A daily limit as "1h", "1h 30m" or "45m". */
internal fun formatLimit(min: Int): String = when {
    min % MINUTES_PER_HOUR == 0 -> shortHours(min / MINUTES_PER_HOUR)
    else -> shortDuration(min)
}

/** Time windows as "8:00 AM – 11:00 AM, 2:00 PM – 4:00 PM". */
internal fun hoursText(windows: List<TimeWindow>): String =
    windows.joinToString(", ") { "${clock(it.startMinuteOfDay)} – ${clock(it.endMinuteOfDay)}" }

/** How often a watched app is screenshotted, in the child's words. */
internal fun watchOften(seconds: Int): String = when {
    seconds >= MINUTES_WORDING_FROM_SECONDS -> str(R.string.k_about_every_x_minutes, seconds / SECONDS_PER_MINUTE)
    seconds >= SECONDS_PER_MINUTE -> str(R.string.k_about_once_a_minute)
    else -> str(R.string.k_about_x_times_a_minute, SECONDS_PER_MINUTE / seconds)
}
