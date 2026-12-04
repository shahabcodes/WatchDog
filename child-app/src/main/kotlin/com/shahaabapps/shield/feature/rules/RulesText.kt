package com.shahaabapps.shield.feature.rules

import com.shahaabapps.core.model.FocusWindow
import com.shahaabapps.core.model.GeofenceTrigger
import com.shahaabapps.core.model.ProtectionSettings

/** Which "New apps" option the parent chose: 0 block, 1 supervise, 2 allow. */
internal fun newAppsChoice(p: ProtectionSettings): Int = when {
    !p.blockNewApps -> 2
    p.newAppsBlocked -> 0
    else -> 1
}

/** A focus time's subtitle: "Off", or its hours, days and the apps that stay open. */
internal fun focusSubtitle(w: FocusWindow, label: (String) -> String): String = if (!w.enabled) {
    "Off"
} else {
    buildString {
        append("${clock(w.startMinute)} – ${clock(w.endMinute)} · ${daysLabel(w.days)}")
        append("\nApps pause")
        if (w.allowedPackages.isNotEmpty()) {
            append(", except ")
            append(w.allowedPackages.map(label).sortedBy { it.lowercase() }.joinToString(", "))
        }
    }
}

internal fun placeDetail(active: Boolean, trigger: GeofenceTrigger): String = when {
    !active -> "Alerts off"
    trigger == GeofenceTrigger.ENTER -> "Your parent is told when you arrive"
    trigger == GeofenceTrigger.EXIT -> "Your parent is told when you leave"
    else -> "Your parent is told when you arrive and leave"
}

internal fun clock(minuteOfDay: Int): String {
    val h = (minuteOfDay / 60) % 24
    val m = minuteOfDay % 60
    val h12 = if (h % 12 == 0) 12 else h % 12
    return "%d:%02d %s".format(h12, m, if (h < 12) "AM" else "PM")
}

internal fun daysLabel(days: Set<Int>): String = when {
    days.size == 7 -> "Every day"
    days == setOf(1, 2, 3, 4, 5) -> "Weekdays"
    days == setOf(6, 7) -> "Weekends"
    days.isEmpty() -> "No days"
    else -> {
        val names = listOf("", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        days.sorted().joinToString(", ") { names.getOrElse(it) { "" } }
    }
}
