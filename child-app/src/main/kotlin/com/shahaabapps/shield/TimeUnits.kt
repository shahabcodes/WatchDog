package com.shahaabapps.shield

// Calendar arithmetic shared by enforcement, location and the child's screens.

internal const val SECONDS_PER_MINUTE = 60
internal const val MINUTES_PER_HOUR = 60
internal const val HOURS_PER_DAY = 24
internal const val MINUTES_PER_DAY = MINUTES_PER_HOUR * HOURS_PER_DAY
internal const val DAYS_PER_WEEK = 7

internal const val MILLIS_PER_SECOND = 1_000L
internal const val MILLIS_PER_MINUTE = 60_000L
internal const val MILLIS_PER_HOUR = MINUTES_PER_HOUR * MILLIS_PER_MINUTE
internal const val MILLIS_PER_DAY = HOURS_PER_DAY * MILLIS_PER_HOUR

/** Minutes since midnight. */
internal fun minuteOfDay(hour: Int, minute: Int): Int = hour * MINUTES_PER_HOUR + minute
