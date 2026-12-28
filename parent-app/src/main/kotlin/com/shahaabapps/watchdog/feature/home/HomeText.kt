package com.shahaabapps.watchdog.feature.home

import com.shahaabapps.core.model.RequestKind
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.watchdog.feature.overview.ProtectionGap

// The words on Home, kept apart from the screen so they can be tested.

/** Where one child is, as far as this phone knows. */
internal data class Whereabouts(
    val name: String,
    /** False until a position has arrived (or was remembered from last time). */
    val known: Boolean,
    /** The saved place they are inside, if any. */
    val place: String? = null,
    /** That place is their home. */
    val home: Boolean = false,
    /** The street or landmark they are near, when at no saved place. */
    val near: String? = null,
)

/** A saved place counts as home by its icon or its name. */
internal fun isHomePlace(name: String, icon: String): Boolean =
    icon == "home" || name.trim().equals("home", ignoreCase = true)

/** "Good evening, Nadia": by the hour, with the parent's first name once it is known. */
internal fun greeting(hour: Int, parentName: String?): String {
    val part = when (hour) {
        in MORNING_FROM until NOON -> "Good morning"
        in NOON until EVENING_FROM -> "Good afternoon"
        else -> "Good evening"
    }
    val first = parentName?.trim()?.substringBefore(' ').orEmpty()
    return if (first.isEmpty()) part else "$part, $first"
}

/** The line under a child's name on their card. */
internal fun placeLine(where: Whereabouts): String = when {
    !where.known -> "Finding…"
    where.home -> "At home"
    where.place != null -> "At ${where.place}"
    where.near != null -> "Near ${where.near}"
    else -> "Out"
}

/**
 * Home's headline: one or two children by name ("Leo is home, Emma is at
 * Grandma's", "Both are out"), a larger family by count ("1 at home, 2 out").
 */
internal fun headline(children: List<Whereabouts>): String {
    val known = children.filter { it.known }
    return when {
        children.isEmpty() -> ""
        known.isEmpty() -> if (children.size == 1) "Finding ${children[0].name}…" else "Finding everyone…"
        children.size == 1 -> "${children[0].name} ${isWhere(children[0])}"
        children.size == 2 -> pairHeadline(children[0], children[1])
        else -> countHeadline(known)
    }
}

private fun pairHeadline(a: Whereabouts, b: Whereabouts): String {
    val together = a.known && b.known && isWhere(a) == isWhere(b)
    return when {
        together -> "Both are ${isWhere(a).removePrefix("is ")}"
        !a.known -> "${b.name} ${isWhere(b)}"
        !b.known -> "${a.name} ${isWhere(a)}"
        else -> "${a.name} ${isWhere(a)}, ${b.name} ${isWhere(b)}"
    }
}

private fun countHeadline(known: List<Whereabouts>): String {
    val home = known.count { it.home }
    val out = known.size - home
    return when {
        out == 0 -> "Everyone is home"
        home == 0 -> "Everyone is out"
        else -> "$home at home, $out out"
    }
}

/** "is home", "is at Grandma's", "is out". The street they are near is on their card: it is too long for a headline. */
private fun isWhere(where: Whereabouts): String = when {
    where.home -> "is home"
    where.place != null -> "is at ${where.place}"
    else -> "is out"
}

/** A waiting ask as a question: "15 more minutes?". */
internal fun askTitle(ask: TimeRequest): String {
    val app = ask.appLabel.ifBlank { "an app" }
    return when (ask.kind) {
        RequestKind.MORE_TIME -> "${ask.minutes} more minutes?"
        RequestKind.UNLOCK_APP -> "Open $app?"
        RequestKind.EXTEND_BEDTIME -> "Stay up ${ask.minutes} more minutes?"
        RequestKind.USE_IN_SCHOOL -> "Use $app during school?"
        RequestKind.SUPERVISED_ACCESS -> "Use $app with screenshots?"
        RequestKind.LIFT_HOURS -> "Use $app outside its hours?"
        RequestKind.ALLOW_INSTALL -> "Install $app?"
    }
}

/** Who asks, and for which app when the question doesn't already name it: "Leo, for YouTube". */
internal fun askDetail(ask: TimeRequest, childName: String): String =
    if (ask.kind == RequestKind.MORE_TIME && ask.appLabel.isNotBlank()) "$childName, for ${ask.appLabel}" else childName

/** A protection that is off, in a few words. The child's page says what fixes it. */
internal fun gapTitle(gap: ProtectionGap): String = when (gap) {
    ProtectionGap.UNINSTALL -> "Uninstall protection is off"
    ProtectionGap.ACCESSIBILITY -> "App blocking is off"
    ProtectionGap.USAGE_ACCESS -> "Screen time tracking is off"
    ProtectionGap.CLOCK -> "The clock was changed"
    ProtectionGap.FAKE_GPS -> "A fake location app is on"
    ProtectionGap.USB_DEBUGGING -> "USB debugging is on"
}

/** How many children share a row of cards on Home: every row is full. */
internal enum class CardLayout { WIDE, TALL, SLIM, SMALL }

internal fun cardLayout(children: Int): CardLayout = when (children) {
    1 -> CardLayout.WIDE
    2 -> CardLayout.TALL
    SLIM_ROW -> CardLayout.SLIM
    else -> CardLayout.SMALL
}

/** Rows of small cards, two to a row; with an odd number the last child has a row to itself. */
internal fun <T> smallCardRows(children: List<T>): List<List<T>> = children.chunked(2)

private const val MORNING_FROM = 4
private const val NOON = 12
private const val EVENING_FROM = 17
private const val SLIM_ROW = 3
