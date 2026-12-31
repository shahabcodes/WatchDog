package com.shahaabapps.watchdog.feature.home

import com.shahaabapps.core.firebase.request.grantEndMillis
import com.shahaabapps.core.firebase.request.runningGrantEnd
import com.shahaabapps.core.model.AppRule
import com.shahaabapps.core.model.TimeRequest

/**
 * The minutes left today of an app with a daily limit, as the child's phone counts them: what is left of
 * the limit, or the extra time a parent gave where that runs longer. Extra time runs by the clock from
 * when it was given, so it is not added on top. A later change to the app's rule ends it.
 */
internal fun leftToday(rule: AppRule, usedMinutes: Int, asks: List<TimeRequest>, nowMillis: Long): Int {
    val ofLimit = ((rule.dailyLimitMinutes ?: 0) - usedMinutes).coerceAtLeast(0)
    val end = runningGrantEnd(asks, rule.packageName, nowMillis)
    if (end <= 0L) return ofLimit
    val since = asks.firstOrNull { it.appPackage == rule.packageName && it.grantEndMillis() == end }?.respondedAtMillis ?: 0L
    if (since < rule.updatedAtMillis) return ofLimit
    val extra = ((end - nowMillis + MINUTE_MILLIS - 1) / MINUTE_MILLIS).toInt()
    return maxOf(ofLimit, extra)
}

private const val MINUTE_MILLIS = 60_000L
