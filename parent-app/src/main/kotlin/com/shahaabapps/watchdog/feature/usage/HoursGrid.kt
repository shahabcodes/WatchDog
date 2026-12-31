package com.shahaabapps.watchdog.feature.usage

import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.core.model.IsoDays
import com.shahaabapps.core.model.TimeWindow
import com.shahaabapps.core.ui.text.AppText
import com.shahaabapps.core.ui.text.LockWords
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.focus.SLOT_MINUTES
import com.shahaabapps.watchdog.feature.home.clock
import com.shahaabapps.watchdog.util.MINUTES_PER_DAY
import com.shahaabapps.watchdog.util.MINUTES_PER_HOUR
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.BitSet
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/*
 * An app's open hours as the "Hours" control shows and changes them, with no
 * drawing in it. What is stored is a list of times, each with its days
 * (TimeWindow). The control works on a week of open minutes: for each day, the
 * 1440 minutes from 6 AM to 6 AM the next morning, so the hours after midnight
 * stand with the evening before, as the stored times count them too. [weekOf]
 * reads the stored times exactly as the child's phone does; [packWeek] writes a
 * week back as open hours that mean the same, minute for minute.
 */

/** The control's day starts at 6 AM. */
private const val DAY_START = 6 * MINUTES_PER_HOUR

/** Minutes from 6 AM to midnight: from here on a day's minutes are on the next calendar day. */
private const val TO_MIDNIGHT = MINUTES_PER_DAY - DAY_START

/** A half hour counts as open when at least this much of it is. */
private const val OPEN_SHARE = SLOT_MINUTES / 2

/** More times than this are counted, not listed: "Open at 4 times". */
private const val MAX_SAID = 3

/** A day whose hours take this many words or more is set in smaller letters. */
internal const val LONG_SAY = 30

/** At most this many times can be set for one app. */
internal const val MAX_SPANS = 6

/** The first time added lasts five hours; one added after it, an hour. */
private const val FIRST_SPAN_MINUTES = 5 * MINUTES_PER_HOUR

/** Where a new time is tried, in minutes from 6 AM: 3 PM, 4 PM, 7 AM, 6 PM, 9 AM, 8 PM. */
private val NEW_SPAN_AT = listOf(540, 600, 60, 720, 180, 840)

/** A time moved to last longer than this is taken as its other end having been passed. */
private const val LONGEST_SPAN = 18 * MINUTES_PER_HOUR

/** ...unless it was that long already and the end moved no more than this. */
private const val NEAR_MOVE = 3 * MINUTES_PER_HOUR

private const val HALF_DAY_MINUTES = MINUTES_PER_DAY / 2

/** "Evening" opens at 5 PM. */
private const val EVENING_FROM = 17 * MINUTES_PER_HOUR

/** The week read from Sunday, as the design has it. A day's number stays Monday = 1. */
internal val WEEK_FROM_SUNDAY = listOf(IsoDays.SUNDAY) + (IsoDays.MONDAY until IsoDays.SUNDAY)

/**
 * One set time: [from] and [to] in minutes of the day, on [days] (1 = Monday). A
 * [to] at or before [from] runs past midnight, into the morning after each of its days.
 */
internal data class HourSpan(val from: Int, val to: Int, val days: Set<Int> = IsoDays.ALL) {
    /** Minutes it lasts. */
    val minutes: Int
        get() = Math.floorMod(to - from, MINUTES_PER_DAY).let { if (it == 0 && to != from) MINUTES_PER_DAY else it }
}

/** Minutes from 6 AM to [minute] of the day. */
internal fun sinceSix(minute: Int): Int = Math.floorMod(minute - DAY_START, MINUTES_PER_DAY)

/** The minute of the day that is [along] minutes after 6 AM. */
internal fun clockAt(along: Int): Int = Math.floorMod(along + DAY_START, MINUTES_PER_DAY)

private fun dayAfter(day: Int): Int = if (day == IsoDays.SUNDAY) IsoDays.MONDAY else day + 1

/**
 * The week of open minutes [spans] make: one set of 1440 minutes from 6 AM for each
 * day, Monday first. No times at all is open all day; otherwise a minute is open
 * when it is inside one of them, or outside all of them when they are [blocks]
 * (closed hours). Each minute is asked of [TimeWindow.contains], the same question
 * the child's phone asks.
 */
internal fun weekOf(spans: List<HourSpan>, blocks: Boolean): List<BitSet> {
    val windows = spans.map { TimeWindow(it.from, it.to, it.days) }
    return IsoDays.RANGE.map { day ->
        val bits = BitSet(MINUTES_PER_DAY)
        if (windows.isEmpty()) {
            bits.set(0, MINUTES_PER_DAY)
        } else {
            for (along in 0 until MINUTES_PER_DAY) {
                val on = if (along < TO_MIDNIGHT) day else dayAfter(day)
                val minute = clockAt(along)
                if (windows.any { it.contains(on, minute) } != blocks) bits.set(along)
            }
        }
        bits
    }
}

/** The stretches of open (or, with [open] false, closed) minutes in one day, as start and length. None runs past 6 AM. */
internal fun runsOf(bits: BitSet, open: Boolean = true): List<Pair<Int, Int>> {
    val runs = mutableListOf<Pair<Int, Int>>()
    var at = 0
    while (at < MINUTES_PER_DAY) {
        val start = if (open) bits.nextSetBit(at) else bits.nextClearBit(at)
        if (start < 0 || start >= MINUTES_PER_DAY) break
        val after = if (open) bits.nextClearBit(start) else bits.nextSetBit(start)
        val end = if (after < 0) MINUTES_PER_DAY else min(after, MINUTES_PER_DAY)
        runs += start to end - start
        at = end
    }
    return runs
}

/** The same stretches as they are said: one that ends at 6 AM and one that starts there are one. */
private fun saidRuns(bits: BitSet, open: Boolean): List<Pair<Int, Int>> {
    val runs = runsOf(bits, open)
    val first = runs.firstOrNull()
    val last = runs.lastOrNull()
    if (runs.size < 2 || first == null || last == null) return runs
    val joins = first.first == 0 && last.first + last.second == MINUTES_PER_DAY
    return if (joins) runs.drop(1).dropLast(1) + (last.first to last.second + first.second) else runs
}

/** The end of a stretch as a time of day: midnight is the end of its day, not minute 0. */
private fun clockEnd(along: Int): Int = clockAt(along).let { if (it == 0) MINUTES_PER_DAY else it }

/** One stretch of [day] as stored times: the time, and the calendar day it is on. */
private fun storedRun(start: Int, length: Int, day: Int): List<Pair<Pair<Int, Int>, Int>> = when {
    // All 24 hours: from 6 AM on the day itself, and until 6 AM on the day after.
    length == MINUTES_PER_DAY -> listOf((DAY_START to MINUTES_PER_DAY) to day, (0 to DAY_START) to dayAfter(day))
    // It starts after midnight, so it is on the next calendar day.
    start >= TO_MIDNIGHT -> listOf((clockAt(start) to clockEnd(start + length)) to dayAfter(day))
    // It starts before midnight; if it runs past it, its end is before its start, as stored times have it.
    else -> listOf((clockAt(start) to clockEnd(start + length)) to day)
}

private fun Set<Int>.dayAfterEach(): Set<Int> = map(::dayAfter).toSet()

/** A time that ends at 6 AM and the one that starts there on the same mornings are one time. */
private fun joinedAtSix(spans: List<HourSpan>): List<HourSpan> {
    val left = spans.toMutableList()
    for (early in spans.filter { it.to == DAY_START && it.from != DAY_START }) {
        val overnight = early.from > DAY_START
        val mornings = if (overnight) early.days.dayAfterEach() else early.days
        val late = left.firstOrNull {
            it.from == DAY_START && it.to > DAY_START && it.days == mornings && (!overnight || it.to < early.from)
        }
        if (late != null && early in left) {
            left[left.indexOf(early)] = HourSpan(early.from, late.to, early.days)
            left.remove(late)
        }
    }
    return left
}

/**
 * [week] as open hours to store: an empty list when every minute is open (no set
 * hours), null when no minute is (that is "Closed", not hours). Days with the same
 * time share one entry. [weekOf] of the result, as open hours, is [week] again.
 */
internal fun packWeek(week: List<BitSet>): List<HourSpan>? {
    if (week.all { it.cardinality() == MINUTES_PER_DAY }) return emptyList()
    val found = LinkedHashMap<Pair<Int, Int>, MutableSet<Int>>()
    week.forEachIndexed { index, bits ->
        for ((start, length) in runsOf(bits)) {
            for ((time, on) in storedRun(start, length, index + 1)) found.getOrPut(time) { sortedSetOf() }.add(on)
        }
    }
    if (found.isEmpty()) return null
    return joinedAtSix(found.map { (time, days) -> HourSpan(time.first, time.second, days.toSet()) })
        .sortedWith(compareBy({ sinceSix(it.from) }, { it.minutes }))
}

/** The times the "Custom" list shows: closed hours are shown as the open hours they leave. */
internal fun shownSpans(spans: List<HourSpan>, blocks: Boolean): List<HourSpan> =
    if (blocks && spans.isNotEmpty()) packWeek(weekOf(spans, true)).orEmpty() else spans

/** Days that have the same hours, and those hours. */
internal class DayGroup(val days: List<Int>, val bits: BitSet)

/** The week as groups of days with the same hours, read from Sunday. */
internal fun groupsOf(week: List<BitSet>): List<DayGroup> {
    val groups = mutableListOf<Pair<MutableList<Int>, BitSet>>()
    for (day in WEEK_FROM_SUNDAY) {
        val bits = week[day - 1]
        groups.firstOrNull { it.second == bits }?.first?.add(day) ?: groups.add(mutableListOf(day) to bits)
    }
    return groups.map { DayGroup(it.first, it.second) }
}

/** The group [day] is in. */
internal fun groupOf(groups: List<DayGroup>, day: Int): DayGroup = groups.firstOrNull { day in it.days } ?: groups.first()

/** The day a group is kept by while it changes: [today] when it has it, else its first. */
internal fun anchorDay(days: List<Int>, today: Int): Int = if (today in days) today else days.first()

private fun dayName(day: Int, style: TextStyle): String = DayOfWeek.of(day).getDisplayName(style, AppText.locale())

/** "Monday", "Mon to Fri", "Mon, Wed and Sat"; null for all seven. */
private fun someDays(days: Collection<Int>): String? {
    val set = days.toSet()
    if (set.size >= IsoDays.DAYS_PER_WEEK) return null
    if (set.size == 1) return dayName(set.first(), TextStyle.FULL)
    // Three or more days in a row, also round the end of the week: "Sat to Mon".
    for (first in IsoDays.RANGE) {
        var count = 0
        var day = first
        while (count < IsoDays.DAYS_PER_WEEK && day in set) {
            count++
            day = dayAfter(day)
        }
        if (count == set.size && count > 2) {
            val last = Math.floorMod(first - 1 + count - 1, IsoDays.DAYS_PER_WEEK) + 1
            return str(R.string.pa_x_to_x, dayName(first, TextStyle.SHORT), dayName(last, TextStyle.SHORT))
        }
    }
    val names = set.sorted().map { dayName(it, TextStyle.SHORT) }
    return str(R.string.pa_x_and_x, names.dropLast(1).commaJoined(), names.last())
}

/** The days in words, to stand alone: "Every day", "Mon to Fri", "Saturday". */
internal fun daysWords(days: Collection<Int>): String = someDays(days) ?: str(R.string.p_every_day)

/** "Open 4 PM to 8 PM", "Closed 9 PM to 7 AM", "Open at 4 times", "Open all day": one day's hours in a line. */
internal fun hoursSay(bits: BitSet): String {
    val open = bits.get(0, MINUTES_PER_DAY).cardinality()
    if (open == MINUTES_PER_DAY) return str(R.string.py_open_all_day)
    if (open == 0) return str(R.string.ph_closed_all_day)
    val opens = saidRuns(bits, open = true)
    val closes = saidRuns(bits, open = false)
    // Mostly open: the closed time is the shorter thing to say.
    val closed = open > HALF_DAY_MINUTES && closes.size <= opens.size
    val times = (if (closed) closes else opens).map { (start, length) ->
        str(R.string.pa_x_to_x, clock(clockAt(start)), clock(clockAt(start + length)))
    }
    return when {
        times.size > MAX_SAID -> str(if (closed) R.string.ph_closed_at_x_times else R.string.ph_open_at_x_times, times.size)
        times.size == 1 -> str(if (closed) R.string.ph_closed_x else R.string.ph_open_x, times[0])
        else -> {
            val all = str(R.string.pa_x_and_x, times.dropLast(1).commaJoined(), times.last())
            str(if (closed) R.string.ph_closed_x else R.string.ph_open_x, all)
        }
    }
}

/** Under the headline: "4 h open, every day", "2 h open, Mon to Fri"; just the days when open or closed all day. */
internal fun hoursSub(bits: BitSet, days: Collection<Int>): String {
    val open = bits.get(0, MINUTES_PER_DAY).cardinality()
    if (open == 0 || open == MINUTES_PER_DAY) return daysWords(days)
    val length = LockWords.minutes(open)
    return someDays(days)?.let { str(R.string.ph_x_open_x, length, it) } ?: str(R.string.ph_x_open_every_day, length)
}

/**
 * The "Hours" row of an app's page: "Open all day" with no set hours, else the
 * hours of [today] ("Open 4 PM to 8 PM"), with "today" when other days differ.
 */
internal fun hoursToday(spans: List<HourSpan>, blocks: Boolean, today: Int): String {
    if (spans.isEmpty()) return str(R.string.py_open_all_day)
    val week = weekOf(spans, blocks)
    val bits = week[today - 1]
    return if (week.all { it == bits }) hoursSay(bits) else str(R.string.ph_x_today, hoursSay(bits))
}

/** Under one time of the "Custom" list: "Mon to Fri, 4h". */
internal fun spanLine(span: HourSpan): String = str(R.string.pz_x_comma_x, daysWords(span.days), LockWords.minutes(span.minutes))

/** How much of the half hour [cell] (counted from 6 AM) is open, as shares of it from its start; null when none is. */
internal fun cellPart(bits: BitSet, cell: Int): Pair<Float, Float>? {
    val start = cell * SLOT_MINUTES
    val first = bits.nextSetBit(start)
    if (first < 0 || first >= start + SLOT_MINUTES) return null
    val last = bits.previousSetBit(start + SLOT_MINUTES - 1)
    return (first - start).toFloat() / SLOT_MINUTES to (last + 1 - start).toFloat() / SLOT_MINUTES
}

private fun cellOpen(bits: BitSet, cell: Int): Boolean =
    bits.get(cell * SLOT_MINUTES, (cell + 1) * SLOT_MINUTES).cardinality() >= OPEN_SHARE

/**
 * A finger that came down on half hour [from] and is now on [to]. A tap flips
 * that half hour. A slide that starts on an open half hour next to a closed one,
 * towards it, opens what it passes ("Slide to open"); any other slide gives what
 * it passes the opposite of where it started ("Slide over open hours to close").
 * Returns the day after it, and whether the slide opens.
 */
internal fun slid(before: BitSet, from: Int, to: Int, cells: Int = MINUTES_PER_DAY / SLOT_MINUTES): Pair<BitSet, Boolean> {
    val was = cellOpen(before, from)
    val step = Integer.signum(to - from)
    val next = from + step
    val opens = if (step != 0 && next in 0 until cells && cellOpen(before, next) != was) was else !was
    val after = before.clone() as BitSet
    after.set(min(from, to) * SLOT_MINUTES, (max(from, to) + 1) * SLOT_MINUTES, opens)
    return Pair(after, opens)
}

/** What the bubble over a slide says: the stretch the finger is in, "Open 4 PM to 6 PM" or "Closed 9 PM to 7 AM". */
internal fun slideSay(bits: BitSet, cell: Int, opens: Boolean): String {
    val open = bits.get(0, MINUTES_PER_DAY).cardinality()
    if (open == MINUTES_PER_DAY) return str(R.string.py_open_all_day)
    if (open == 0) return str(R.string.ph_closed_all_day)
    var start = cell * SLOT_MINUTES
    var end = start
    // The stretch may run round 6 AM; it ends somewhere, as the day is neither all open nor all closed.
    while (bits[Math.floorMod(start - 1, MINUTES_PER_DAY)] == opens) start = Math.floorMod(start - 1, MINUTES_PER_DAY)
    while (bits[Math.floorMod(end, MINUTES_PER_DAY)] == opens) end++
    val time = str(R.string.pa_x_to_x, clock(clockAt(start)), clock(clockAt(end)))
    return str(if (opens) R.string.ph_open_x else R.string.ph_closed_x, time)
}

/** The time "Add a time" adds: the first five hours from 3 PM, a later one an hour where [bits] has none open yet. */
internal fun newSpan(shown: List<HourSpan>, bits: BitSet): HourSpan {
    val at = NEW_SPAN_AT.firstOrNull { shown.isEmpty() || bits.get(it, it + MINUTES_PER_HOUR).isEmpty } ?: NEW_SPAN_AT.first()
    return HourSpan(clockAt(at), clockAt(at + if (shown.isEmpty()) FIRST_SPAN_MINUTES else MINUTES_PER_HOUR))
}

/**
 * [span] with its start (or its end) moved to [minute]. Moving one end onto or past
 * the other pushes that one along by half an hour, so a time is never empty and
 * never turns into nearly the whole day by mistake.
 */
internal fun withEnd(span: HourSpan, start: Boolean, minute: Int): HourSpan {
    val moved = if (start) span.copy(from = minute) else span.copy(to = minute)
    val turn = abs(Math.floorMod(minute - (if (start) span.from else span.to) + HALF_DAY_MINUTES, MINUTES_PER_DAY) - HALF_DAY_MINUTES)
    val passed = moved.minutes > LONGEST_SPAN && !(span.minutes > LONGEST_SPAN && turn <= NEAR_MOVE)
    return when {
        moved.minutes > 0 && !passed -> moved
        start -> moved.copy(to = Math.floorMod(minute + SLOT_MINUTES, MINUTES_PER_DAY))
        else -> moved.copy(from = Math.floorMod(minute - SLOT_MINUTES, MINUTES_PER_DAY))
    }
}

/** [span] with [day] switched on or off; null when it is its only day ("Keep at least one day"). */
internal fun withDay(span: HourSpan, day: Int): HourSpan? = when {
    day !in span.days -> span.copy(days = span.days + day)
    span.days.size == 1 -> null
    else -> span.copy(days = span.days - day)
}

/** A ready-made time: its name, and the hours it sets for the days shown. */
internal class HoursPreset(val name: String, val spans: List<HourSpan>, val blocks: Boolean = false) {
    /** One day of it. */
    val bits: BitSet get() = weekOf(spans, blocks).first()
}

/**
 * The ready-made times: "All day" always; the others are made from the child's
 * own bedtime and school time, so each is offered only once those have loaded
 * ([rest]) and are switched on.
 */
internal fun hoursPresets(rest: FocusSettings?): List<HoursPreset> = buildList {
    add(HoursPreset(str(R.string.ph_all_day), emptyList()))
    val bed = rest?.bedtime?.takeIf { it.enabled && it.startMinute != it.endMinute }
    val school = rest?.school?.takeIf { it.enabled && it.startMinute != it.endMinute }
    if (bed != null && school != null && school.endMinute != bed.startMinute) {
        add(HoursPreset(str(R.string.ph_after_school), listOf(HourSpan(school.endMinute, bed.startMinute))))
    }
    if (bed != null && bed.startMinute > EVENING_FROM) {
        add(HoursPreset(str(R.string.inbox_evening), listOf(HourSpan(EVENING_FROM, bed.startMinute))))
    }
    if (school != null) {
        add(HoursPreset(str(R.string.ph_not_in_school), listOf(HourSpan(school.startMinute, school.endMinute)), blocks = true))
    }
    if (bed != null) {
        add(HoursPreset(str(R.string.ph_not_at_night), listOf(HourSpan(bed.startMinute, bed.endMinute)), blocks = true))
    }
}

/** [week] with the hours of [preset] on [days]. */
internal fun withPreset(week: List<BitSet>, days: List<Int>, preset: HoursPreset): List<BitSet> {
    val bits = preset.bits
    return week.mapIndexed { index, old -> if (index + 1 in days) bits else old }
}
