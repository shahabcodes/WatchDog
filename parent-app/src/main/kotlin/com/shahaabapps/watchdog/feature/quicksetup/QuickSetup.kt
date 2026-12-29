package com.shahaabapps.watchdog.feature.quicksetup

import com.shahaabapps.core.model.AppRule
import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.core.model.InstalledApp
import com.shahaabapps.core.model.IsoDays
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.focus.shortClock

// Quick setup's choices and what they write, kept apart from the screen so they can be tested.
// It only fills in rules the pages already write, and it never loosens one that is set.

/** How old the child is, roughly: it picks the answers to start from. */
enum class AgeGroup(val label: String, val bedtimeStart: Int, val limitMinutes: Int) {
    UNDER_8(str(R.string.p_under_8), T_7_30, HALF),
    EIGHT_TO_TEN(str(R.string.p_t_8_to_10), T_8, HOUR),
    ELEVEN_TO_THIRTEEN(str(R.string.p_t_11_to_13), T_9, HOUR),
    FOURTEEN_UP(str(R.string.p_t_14_and_up), T_10, 2 * HOUR),
}

/** The group a child of [years] is in: the answers Quick setup starts from when the date of birth is known. */
fun ageGroupFor(years: Int): AgeGroup = when {
    years < AGE_8 -> AgeGroup.UNDER_8
    years < AGE_11 -> AgeGroup.EIGHT_TO_TEN
    years < AGE_14 -> AgeGroup.ELEVEN_TO_THIRTEEN
    else -> AgeGroup.FOURTEEN_UP
}

private const val AGE_8 = 8
private const val AGE_11 = 11
private const val AGE_14 = 14

/**
 * The four answers. [bedtimeStart] is the minute of the day bedtime begins, or
 * null for none; [limitMinutes] is the time a day for each video and game app,
 * or null for no limit.
 */
data class QuickAnswers(
    val bedtimeStart: Int?,
    val limitMinutes: Int?,
    val askBeforeNewApps: Boolean,
    val school: Boolean,
)

/** The answers already picked for a child of [age]. */
fun answersFor(age: AgeGroup): QuickAnswers =
    QuickAnswers(bedtimeStart = age.bedtimeStart, limitMinutes = age.limitMinutes, askBeforeNewApps = true, school = true)

/** The bedtimes offered for [age]: its own, with one earlier and one later where there is room. */
fun bedtimeChoices(age: AgeGroup): List<Int> = when (age) {
    AgeGroup.UNDER_8 -> listOf(T_7, T_7_30, T_8)
    AgeGroup.EIGHT_TO_TEN -> listOf(T_7_30, T_8, T_9)
    AgeGroup.ELEVEN_TO_THIRTEEN -> listOf(T_8, T_9, T_10)
    AgeGroup.FOURTEEN_UP -> listOf(T_9, T_10, T_11)
}

/** The times a day offered for each video and game app. */
val LIMIT_CHOICES = listOf(HALF, HOUR, 2 * HOUR)

/**
 * Video and game apps Quick setup knows by their package. Nothing in what a
 * phone reports says what kind of app one is, so only these get a time a day.
 */
internal val PLAY_APPS = setOf(
    "com.google.android.youtube",
    "com.google.android.apps.youtube.kids",
    "com.zhiliaoapp.musically",
    "com.ss.android.ugc.trill",
    "com.netflix.mediaclient",
    "com.disney.disneyplus",
    "com.amazon.avod.thirdpartyclient",
    "tv.twitch.android.app",
    "com.instagram.android",
    "com.snapchat.android",
    "com.roblox.client",
    "com.mojang.minecraftpe",
    "com.epicgames.fortnite",
    "com.supercell.brawlstars",
    "com.supercell.clashroyale",
    "com.supercell.clashofclans",
    "com.dts.freefireth",
    "com.dts.freefiremax",
    "com.tencent.ig",
    "com.activision.callofduty.shooter",
    "com.innersloth.spacemafia",
    "com.kiloo.subwaysurf",
    "com.king.candycrushsaga",
    "com.playgendary.stumbleguys",
    "com.nianticlabs.pokemongo",
    "com.ea.gp.fifamobile",
)

/** The video and game apps on the child's device, by name. */
fun playApps(installed: List<InstalledApp>): List<InstalledApp> =
    installed.filter { it.packageName in PLAY_APPS }.sortedBy { it.label.lowercase() }

/** What Quick setup writes. A null [focus] leaves bedtime and school as they are. */
data class QuickPlan(val rules: List<AppRule>, val focus: FocusSettings?, val askBeforeNewApps: Boolean) {
    val isEmpty: Boolean get() = rules.isEmpty() && focus == null && !askBeforeNewApps
}

/**
 * The writes for [answers]. A time a day goes to each video and game app that has
 * no rule yet; an app with a rule keeps it. Bedtime and school are only turned on,
 * never off: "No bedtime" and "No" leave them as they are. School is on
 * [schoolDays], the days that are not the weekend chosen in Settings.
 */
fun quickPlan(
    answers: QuickAnswers,
    installed: List<InstalledApp>,
    rules: List<AppRule>,
    focus: FocusSettings,
    nowMillis: Long,
    schoolDays: Set<Int> = IsoDays.WEEKDAYS,
): QuickPlan {
    val ruled = rules.map { it.packageName }.toSet()
    val limits = answers.limitMinutes?.let { minutes ->
        playApps(installed).filter { it.packageName !in ruled }.map {
            AppRule(packageName = it.packageName, appLabel = it.label, dailyLimitMinutes = minutes, updatedAtMillis = nowMillis)
        }
    }.orEmpty()
    var next = focus
    answers.bedtimeStart?.let { next = next.copy(bedtime = next.bedtime.copy(enabled = true, startMinute = it)) }
    if (answers.school) next = next.copy(school = next.school.copy(enabled = true, days = schoolDays))
    return QuickPlan(rules = limits, focus = next.takeIf { it != focus }, askBeforeNewApps = answers.askBeforeNewApps)
}

/**
 * Whether Quick setup is offered: the child has no app rule and neither bedtime
 * nor school is on. Once any of these is set it is not offered, so it never
 * writes over rules a parent made.
 */
fun isFresh(rules: List<AppRule>, focus: FocusSettings): Boolean =
    rules.isEmpty() && !focus.bedtime.enabled && !focus.school.enabled

/** "Same as Emma": the app rules of [source] that [target] does not have yet. Rules the child has stay. */
fun rulesToCopy(source: List<AppRule>, target: List<AppRule>, nowMillis: Long): List<AppRule> {
    val has = target.map { it.packageName }.toSet()
    return source.filter { it.packageName !in has }
        // Hours added on the other child's own phone are theirs, not a parent's rule.
        .map { it.copy(lockedHours = emptyList(), lockedAllowedHours = emptyList(), updatedAtMillis = nowMillis) }
}

/** "Same as Emma": [source]'s bedtime and school times, with nothing that was pressed for the moment. */
fun focusToCopy(source: FocusSettings): FocusSettings =
    source.copy(schoolTimes = emptyList(), closedUntilMillis = 0L, closedSinceMillis = 0L)

/** One fact of "What Omar gets", in the order they are listed. */
sealed interface GetsLine {
    /** Bedtime comes on, from [start] to [end] (minutes of the day). */
    data class Bedtime(val start: Int, val end: Int) : GetsLine

    /** Bedtime is off after the copy. */
    data object NoBedtime : GetsLine

    /** School time comes on, from [start] to [end]. */
    data class School(val start: Int, val end: Int) : GetsLine

    /** This many apps get a time a day. */
    data class Limits(val count: Int) : GetsLine

    /** This many apps are closed. */
    data class Closed(val count: Int) : GetsLine
}

/**
 * What "Same as Emma" gives the child, from the very writes it makes: [rules]
 * are the app rules it adds ([rulesToCopy]) and [focus] the bedtime and school
 * times it saves ([focusToCopy]). Rules for new apps are not copied, so there
 * is no line for them, and school has a line only when it comes on.
 */
fun copyGets(rules: List<AppRule>, focus: FocusSettings): List<GetsLine> = listOfNotNull(
    if (focus.bedtime.enabled) GetsLine.Bedtime(focus.bedtime.startMinute, focus.bedtime.endMinute) else GetsLine.NoBedtime,
    GetsLine.School(focus.school.startMinute, focus.school.endMinute).takeIf { focus.school.enabled },
    GetsLine.Limits(rules.count { !it.blocked && it.dailyLimitMinutes != null }),
    GetsLine.Closed(rules.count { it.blocked }),
)

/** A line of "What Omar gets" in words: "Bedtime 9 PM to 7 AM", "2 apps with a time limit". */
fun getsWords(line: GetsLine): String = when (line) {
    is GetsLine.Bedtime -> str(R.string.pz_bedtime_x_to_x, shortClock(line.start), shortClock(line.end))
    GetsLine.NoBedtime -> str(R.string.p_no_bedtime)
    is GetsLine.School -> str(R.string.pe_school_x_to_x, shortClock(line.start), shortClock(line.end))
    is GetsLine.Limits ->
        if (line.count == 1) str(R.string.pz_t_1_app_with_a_time_limit) else str(R.string.pz_x_apps_with_a_time_limit, line.count)
    is GetsLine.Closed -> if (line.count == 1) str(R.string.pz_t_1_closed_app) else str(R.string.pz_x_closed_apps, line.count)
}

/** What the button will do, for the line above it: "A time a day for YouTube and Roblox". */
fun limitLine(apps: List<InstalledApp>): String = when (apps.size) {
    0 -> str(R.string.p_no_video_or_game_app_found_on_the)
    1 -> str(R.string.p_for_x_2, apps[0].label)
    2 -> str(R.string.p_for_x_and_x, apps[0].label, apps[1].label)
    else -> str(R.string.p_for_x_x_and_x_more, apps[0].label, apps[1].label, apps.size - 2)
}

private const val HOUR = 60
private const val HALF = 30

// Bedtimes, as minutes of the day.
private const val T_7 = 19 * HOUR
private const val T_7_30 = T_7 + HALF
private const val T_8 = 20 * HOUR
private const val T_9 = 21 * HOUR
private const val T_10 = 22 * HOUR
private const val T_11 = 23 * HOUR
