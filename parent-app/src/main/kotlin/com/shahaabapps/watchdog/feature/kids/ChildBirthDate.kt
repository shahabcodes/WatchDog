package com.shahaabapps.watchdog.feature.kids

import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.firebase.child.ChildRepository
import com.shahaabapps.watchdog.ui.shell.ageInYears
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/*
 * A child's date of birth, set or corrected by a parent. It is the same stored value the child's
 * own set-up writes (the start of that day in UTC) and is only shown, as the age beside the name.
 */

/** How saving a date of birth went. */
internal enum class BirthDateSave { SAVED, NOT_A_DATE, FAILED }

/**
 * Whether [bornMillis] is a date of birth the app shows an age for: not after today and not
 * longer ago than anyone lives. The same reading as [ageInYears], so a date that is accepted
 * here is one that gives "Leo, 12".
 */
internal fun isBirthDate(bornMillis: Long, nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Boolean =
    ageInYears(bornMillis, nowMillis, zone) != null

/**
 * Stores [bornMillis] as the date of birth on every device in [phoneIds] (all the devices of one
 * child, so each gives the same age); null takes the stored date away from each. A date that is
 * not a real one is refused before anything is sent.
 */
internal suspend fun saveBirthDate(
    repository: ChildRepository,
    phoneIds: List<String>,
    bornMillis: Long?,
    nowMillis: Long,
    zone: ZoneId = ZoneId.systemDefault(),
): BirthDateSave {
    val real = bornMillis == null || isBirthDate(bornMillis, nowMillis, zone)
    if (phoneIds.isEmpty() || !real) return BirthDateSave.NOT_A_DATE
    val saved = coroutineScope {
        phoneIds.distinct().map { id -> async { repository.setChildDateOfBirth(id, bornMillis) } }.awaitAll()
    }
    return if (saved.all { it is AppResult.Success }) BirthDateSave.SAVED else BirthDateSave.FAILED
}

/** The stored date written out ("9 March 2014"); it is a day in UTC, so it reads the same wherever the phone is. */
internal fun birthDateText(bornMillis: Long, locale: Locale = Locale.getDefault()): String =
    DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale)
        .format(Instant.ofEpochMilli(bornMillis).atZone(ZoneOffset.UTC).toLocalDate())
