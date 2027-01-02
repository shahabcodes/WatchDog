package com.shahaabapps.watchdog.ui.shell

import com.shahaabapps.core.ui.components.GrownUpCharacter
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.dashboard.FamilyParent
import com.shahaabapps.watchdog.feature.kids.birthDateText
import com.shahaabapps.watchdog.feature.kids.isBirthDate
import com.shahaabapps.watchdog.feature.overview.relativeTime
import com.shahaabapps.watchdog.util.MINUTE_MS
import java.time.Instant
import java.time.Period
import java.time.ZoneId
import java.time.ZoneOffset

/** Plain text and checks for the Children screen. */

private const val ONLINE_WINDOW_MS = 5 * MINUTE_MS

/** A phone that checked in within the last 5 minutes shows as "Online". */
internal fun deviceOnline(lastSeenMillis: Long, nowMillis: Long): Boolean =
    lastSeenMillis > 0 && nowMillis - lastSeenMillis < ONLINE_WINDOW_MS

/** Title once a restore was accepted; [waitMinutes] > 0 when it waits for the other parents. */
internal fun restoreDoneTitle(waitMinutes: Int): String =
    if (waitMinutes > 0) str(R.string.p_restore_waiting) else str(R.string.p_phone_restored)

/** What happens next after a restore was accepted. */
internal fun restoreDoneMessage(waitMinutes: Int): String =
    if (waitMinutes > 0)
        str(R.string.p_another_parent_also_supervises, waitMinutes)
    else
        str(R.string.p_the_reinstalled_phone_is_becoming)

/** The line under a child's name on their Family card: their one device by its own name ([device]), or how many they have. */
internal fun familyCardLine(devices: Int, device: String, restoreWaiting: Boolean): String = when {
    restoreWaiting -> str(R.string.p_restore_waiting)
    devices > 1 -> str(R.string.family_x_devices, devices)
    else -> device
}

/**
 * A device's line on the child's Family page: "Online, 82% battery", "Offline. Last seen 2 h ago".
 * The battery is only said while it is reachable, and "last seen" only for a device that was seen at all.
 */
internal fun deviceStateLine(online: Boolean, batteryPercent: Int, lastSeenMillis: Long = 0, nowMillis: Long = 0): String = when {
    online && batteryPercent > 0 -> str(R.string.py_online_x_battery, batteryPercent)
    online -> str(R.string.p_online)
    lastSeenMillis > 0 -> str(R.string.py_offline_last_seen_x, relativeTime(lastSeenMillis, nowMillis))
    else -> str(R.string.p_offline)
}

/** The line under "Picture" on a child's page. */
internal fun pictureLine(hasPhoto: Boolean): String =
    if (hasPhoto) str(R.string.px_change_or_delete_it) else str(R.string.px_shows_on_the_map_in_widgets_and)

/**
 * The Family page's parent cards. [nameOf] names the child a phone belongs to; [open] opens what can be done
 * about a parent; [openMe] opens your own profile, where the shell gives a way to it. A parent in [leaving]
 * (by email) is being removed, and says so.
 */
internal fun parentLines(
    parents: List<FamilyParent>,
    nameOf: (String) -> String?,
    open: (FamilyParent) -> Unit,
    openMe: (() -> Unit)? = null,
    leaving: List<String> = emptyList(),
    /** The photo you chose for yourself, shown on your own ("You") card; null for none. */
    myPhotoUrl: String? = null,
): List<ParentLine> =
    parents.zip(parentCharacters(parents.map { it.uid })) { p, character ->
        val names = p.phones.mapNotNull(nameOf).distinct()
        val line = when {
            p.me -> ""
            p.email.isNotBlank() && p.email in leaving -> str(R.string.qu_leaving)
            names.isEmpty() -> ""
            else -> str(R.string.family_parent_of, joinNames(names))
        }
        // Only your own photo is known here; other parents keep their character.
        ParentLine(parentTitle(p), line, if (p.me) openMe else ({ open(p) }), character, p.email, if (p.me) myPhotoUrl else null)
    }

/** "You", a parent's email, or "A parent account" while the email is not known. */
private fun parentTitle(p: FamilyParent): String = when {
    p.me -> str(R.string.family_you)
    else -> p.email.ifBlank { str(R.string.p_a_parent_account) }
}

/**
 * The line under "Parents" on a child's page: "You and adam@example.com", "Only you". Until the parents of the
 * child's [phone] have been read it says what the row is for.
 */
internal fun childParentsLine(parents: List<FamilyParent>, phone: String?, childName: String): String {
    val theirs = parents.filter { phone in it.phones }
    return when {
        theirs.none { it.me } -> str(R.string.p_who_else_looks_after_x, childName)
        theirs.size == 1 -> str(R.string.qu_only_you)
        else -> joinNames(theirs.map(::parentTitle))
    }
}

/**
 * The small line at the foot of Family: "You and adam@example.com look after Leo and Emma. Tap a child to open
 * their page." When the parents do not all look after every one of [phones] (one phone of each child), or have
 * not been read, only the last sentence.
 */
internal fun familyFootLine(parents: List<FamilyParent>, phones: List<String>, nameOf: (String) -> String?): String {
    val same = parents.any { it.me } && parents.all { it.phones.toSet() == phones.toSet() }
    val names = phones.mapNotNull(nameOf)
    if (!same || names.isEmpty()) return str(R.string.py_tap_a_child_to_open_their_page)
    return str(R.string.qu_x_look_after_x_tap_a_child, joinNames(parents.map(::parentTitle)), joinNames(names))
}

/**
 * The grown-up each parent is drawn as, in the order of [uids] (you first). No parent chooses one and
 * none is stored: it follows from the account, so a parent keeps theirs every time the page opens.
 * Two parents whose accounts lead to the same one are told apart: the later one takes the next that
 * is free. With more parents than characters some are shared.
 */
internal fun parentCharacters(uids: List<String>): List<GrownUpCharacter> {
    val all = GrownUpCharacter.entries
    val taken = mutableSetOf<GrownUpCharacter>()
    return uids.map { uid ->
        val own = uid.hashCode().mod(all.size)
        val pick = all.indices.map { all[(own + it) % all.size] }.firstOrNull { it !in taken } ?: all[own]
        taken += pick
        pick
    }
}

/** The oldest age a date of birth is read as; anything past it is a mistyped year. */
internal const val OLDEST_AGE = 120

/**
 * Whole years from a date of birth to today, or null when there is none or it is not a real age
 * (in the future, or longer ago than anyone lives). [bornMillis] is the start of that day in UTC, as
 * the date picker on the child's phone stores it; today is the day it is in [zone].
 */
internal fun ageInYears(bornMillis: Long?, nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Int? {
    if (bornMillis == null) return null
    val born = Instant.ofEpochMilli(bornMillis).atZone(ZoneOffset.UTC).toLocalDate()
    val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
    if (born.isAfter(today)) return null
    return Period.between(born, today).years.takeIf { it <= OLDEST_AGE }
}

/** The line under "Date of birth" on a child's page: the date stored, or that none is. */
internal fun birthDateLine(bornMillis: Long?, nowMillis: Long): String =
    bornMillis?.takeIf { isBirthDate(it, nowMillis) }?.let { birthDateText(it) } ?: str(R.string.pf2_not_set_tap_to_add_it)

/** The name at the top of a child's page: "Leo, 12" once their age is known, else the name alone. */
internal fun childHeadTitle(name: String, age: Int?): String =
    if (age == null) name else str(R.string.pf_x_comma_age_x, name, age)

/** "Emma", "Emma and Leo", "Emma, Leo and Max". */
internal fun joinNames(names: List<String>): String = when (names.size) {
    0 -> ""
    1 -> names[0]
    else -> str(R.string.family_x_and_y, names.dropLast(1).joinToString(str(R.string.family_comma)), names.last())
}
