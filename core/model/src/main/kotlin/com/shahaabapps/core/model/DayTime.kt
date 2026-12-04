package com.shahaabapps.core.model

/** ISO-8601 day-of-week numbers (1 = Monday .. 7 = Sunday) and the day sets the apps use. */
object IsoDays {
    const val MONDAY = 1
    const val FRIDAY = 5
    const val SATURDAY = 6
    const val SUNDAY = 7
    const val DAYS_PER_WEEK = 7

    /** Every valid ISO day number. */
    val RANGE: IntRange = MONDAY..SUNDAY

    /** Monday to Sunday. */
    val ALL: Set<Int> = RANGE.toSet()

    /** Monday to Friday. */
    val WEEKDAYS: Set<Int> = (MONDAY..FRIDAY).toSet()

    /** Saturday and Sunday. */
    val WEEKEND: Set<Int> = setOf(SATURDAY, SUNDAY)
}

/** Clock arithmetic for minute-of-day values. */
object DayTime {
    const val SECONDS_PER_MINUTE = 60
    const val MINUTES_PER_HOUR = 60
    const val HOURS_PER_DAY = 24
    const val MINUTES_PER_DAY = MINUTES_PER_HOUR * HOURS_PER_DAY

    /** The last minute of a day (23:59), the largest valid start minute. */
    const val LAST_MINUTE_OF_DAY = MINUTES_PER_DAY - 1
}
