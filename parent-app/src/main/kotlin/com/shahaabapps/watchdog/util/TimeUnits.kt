package com.shahaabapps.watchdog.util

// Calendar and clock constants shared by the app's time formatting and age checks.

internal const val SECONDS_PER_MINUTE = 60
internal const val MINUTES_PER_HOUR = 60
internal const val HOURS_PER_DAY = 24
internal const val HOURS_PER_HALF_DAY = 12
internal const val DAYS_PER_WEEK = 7
internal const val MINUTES_PER_DAY = MINUTES_PER_HOUR * HOURS_PER_DAY
internal const val LAST_MINUTE_OF_DAY = MINUTES_PER_DAY - 1

internal const val SECOND_MS = 1_000L
internal const val MINUTE_MS = SECONDS_PER_MINUTE * SECOND_MS
internal const val HOUR_MS = MINUTES_PER_HOUR * MINUTE_MS
internal const val DAY_MS = HOURS_PER_DAY * HOUR_MS
