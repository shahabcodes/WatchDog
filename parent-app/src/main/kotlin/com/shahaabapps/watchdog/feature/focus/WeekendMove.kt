package com.shahaabapps.watchdog.feature.focus

import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.firebase.child.ChildRepository
import com.shahaabapps.core.firebase.focus.FocusRepository
import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.core.model.FocusWindow
import com.shahaabapps.core.model.IsoDays
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.kids.groupKids
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

/** A child's saved bedtime and school time, as read from [childId], one of their phones. */
internal data class SavedTimes(val childId: String, val name: String, val settings: FocusSettings)

/** One school time to move: [settings] is what to save for [childId], school on the new days. */
internal data class SchoolMove(val childId: String, val name: String, val settings: FocusSettings)

/** What the parent is asked after changing the weekend: whose school time would move, and between which weekends. */
internal class WeekendOffer(val names: List<String>, val oldWeekend: Set<Int>, val newWeekend: Set<Int>)

/** The five days that are not the [weekend] (1 = Monday). */
internal fun schoolDaysOf(weekend: Set<Int>): Set<Int> = IsoDays.ALL - weekend

/** What is read when nothing was saved yet, and also when the saved times cannot be opened on this phone yet. */
private val NOTHING_READ = FocusSettings()

/**
 * True when [settings] can only have come from the child's saved times. Nothing
 * saved and times that cannot be opened yet both read as the plain defaults, so
 * anything that differs from them was really read. Only what is saved is looked at.
 */
internal fun reallyRead(settings: FocusSettings): Boolean =
    settings.bedtime != NOTHING_READ.bedtime || settings.school != NOTHING_READ.school ||
        settings.closedUntilMillis != NOTHING_READ.closedUntilMillis || settings.closedSinceMillis != NOTHING_READ.closedSinceMillis

/**
 * The school times that follow the weekend from [oldWeekend] to [newWeekend]:
 * those whose days are exactly the old school days, switched on or off (one
 * that is off stays off). Days the parent chose by hand stay, and bedtime is
 * copied as it is. Times that look like the plain defaults are never saved:
 * they may be real ones this phone cannot open yet, and saving would replace them.
 */
internal fun schoolMoves(saved: List<SavedTimes>, oldWeekend: Set<Int>, newWeekend: Set<Int>): List<SchoolMove> {
    val from = schoolDaysOf(oldWeekend)
    val to = schoolDaysOf(newWeekend)
    if (from == to) return emptyList()
    return saved
        .filter { reallyRead(it.settings) && it.settings.school.days == from }
        .map { SchoolMove(it.childId, it.name, it.settings.copy(school = it.settings.school.copy(days = to))) }
}

/**
 * The school time after the parent changed it in the editor from [before] to
 * [after]. One never set (still the plain default, off) that is switched on
 * starts on [schoolDays], the days that are not the weekend chosen in Settings.
 */
internal fun followWeekend(before: FocusWindow, after: FocusWindow, schoolDays: Set<Int>): FocusWindow =
    if (!before.enabled && after.enabled && before == NOTHING_READ.school) after.copy(days = schoolDays) else after

/**
 * The first and last day of [days] when they follow each other round the week
 * (Sunday to Thursday is 7 to 4); null when they do not make one run.
 */
internal fun dayRun(days: Set<Int>): Pair<Int, Int>? {
    fun before(day: Int) = if (day == IsoDays.MONDAY) IsoDays.SUNDAY else day - 1
    fun after(day: Int) = if (day == IsoDays.SUNDAY) IsoDays.MONDAY else day + 1
    val first = days.singleOrNull { before(it) !in days } ?: return null
    val last = days.singleOrNull { after(it) !in days } ?: return null
    return first to last
}

/** "Move school time to Sunday–Thursday?", for the school days that go with [newWeekend]. */
internal fun moveSchoolTitle(newWeekend: Set<Int>): String {
    val days = schoolDaysOf(newWeekend)
    val (first, last) = dayRun(days) ?: ((days.minOrNull() ?: IsoDays.MONDAY) to (days.maxOrNull() ?: IsoDays.FRIDAY))
    return str(R.string.pf_move_school_time_to_x_x, DAY_NAMES[first - 1], DAY_NAMES[last - 1])
}

/**
 * Moves the children's school times when the weekend changes in Settings. It
 * reads and saves through the same repository the school time editor uses, so a
 * child's other phones follow as they do there.
 */
class WeekendMover @Inject constructor(
    private val authRepository: AuthRepository,
    private val childRepository: ChildRepository,
    private val focusRepository: FocusRepository,
) {
    /** Whose school time would move, or null when there is none (or the times cannot be read just now). */
    internal suspend fun offer(oldWeekend: Set<Int>, newWeekend: Set<Int>): WeekendOffer? {
        val moves = schoolMoves(savedTimes().orEmpty(), oldWeekend, newWeekend)
        return if (moves.isEmpty()) null else WeekendOffer(moves.map { it.name }, oldWeekend, newWeekend)
    }

    /**
     * Saves the school times of [offer] on the new days. They are read again
     * first, so what was changed since the question was asked is kept. False
     * when something could not be read or saved.
     */
    internal suspend fun move(offer: WeekendOffer): Boolean {
        val saved = savedTimes() ?: return false
        return schoolMoves(saved, offer.oldWeekend, offer.newWeekend)
            .map { focusRepository.save(it.childId, it.settings) }
            .all { it is AppResult.Success }
    }

    /** Every child's saved times, one phone for each child; null when any of them did not answer. */
    private suspend fun savedTimes(): List<SavedTimes>? {
        val uid = authRepository.currentUserIdOrNull() ?: return null
        val children = withTimeoutOrNull(READ_MS) { childRepository.observeLinkedChildren(uid).catch { }.firstOrNull() } ?: return null
        return groupKids(children).map { kid ->
            val id = kid.phoneIds.firstOrNull() ?: return null
            val settings = withTimeoutOrNull(READ_MS) { focusRepository.observeSaved(id).catch { }.firstOrNull() } ?: return null
            SavedTimes(id, kid.name, settings)
        }
    }

    private companion object {
        /** How long one read may take: no answer means no question, never a guess. */
        const val READ_MS = 8_000L
    }
}
