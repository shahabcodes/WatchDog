package com.shahaabapps.core.ui.components

/** One released version and what changed in it. Newest first in [Changelog.entries]. */
data class ReleaseNote(
    val version: String,
    val highlights: List<String>,
)

/**
 * In-app release history shown in the About section. Keep newest first and in
 * sync with CHANGELOG.md at the repo root.
 */
object Changelog {
    val entries: List<ReleaseNote> = listOf(
        ReleaseNote(
            version = "0.1.384",
            highlights = listOf(
                "Your child's location no longer shows as crossed out after switching screens",
                "Places, rules and screen time load reliably when Watch Dog starts",
            ),
        ),
        ReleaseNote(
            version = "0.1.382",
            highlights = listOf(
                "A live \"Show me how\" guide for each feature",
                "Supervised screenshots load newest first, without the wait",
                "Blocked apps are blocked as soon as they open, and new blocks apply at once",
            ),
        ),
        ReleaseNote(
            version = "0.1.378",
            highlights = listOf(
                "Screenshots taken one after the other no longer fail",
            ),
        ),
        ReleaseNote(
            version = "0.1.377",
            highlights = listOf(
                "Asks stay in sync: answer in the bell, a widget or a notification and it clears everywhere",
                "Approve in one tap, or \"Not now\" with Undo; your child is told kindly",
                "Screen time reaches you live and adds up the same on every screen",
                "A cleaner dashboard: phone details on their own screen, Settings next to the bell",
                "Apps, Map, bell and widgets say whose they are; avatar colours match everywhere",
                "Shield follows dark mode and speaks to children in plain, kind words",
                "Blocked apps are covered instantly, and an update forced in from a computer is reported",
                "Your child can add restrictions in Shield; only a parent can remove them",
                "Blocked apps' sideloaded updates are stopped at Android's install screen",
                "Pair by typing the code from Shield when you can't scan it",
                "Shield asks the child's name, and shows when setup isn't finished",
                "Many fixes: Bedtime no longer blocks the home screen, the ring always stops, " +
                    "signing back in restores access, declined asks are shown to the child",
            ),
        ),
        ReleaseNote(
            version = "0.3",
            highlights = listOf(
                "Live child location on Watch Dog, Family-Link style",
                "Ring the child's device with a full-screen alarm — stop it with the volume or power button",
                "Guided setup now asks for every permission it needs",
                "Confirmations before deleting places or rules; undo while drawing",
                "Warmer, more colorful look",
            ),
        ),
        ReleaseNote(
            version = "0.2",
            highlights = listOf(
                "Custom map markers and polygon areas",
                "Multiple allowed-hours windows per app",
                "Screen-time usage reports and a geofence activity feed",
            ),
        ),
        ReleaseNote(
            version = "0.1",
            highlights = listOf(
                "QR-code pairing and family profiles",
                "App time limits, blocking and schedules",
                "Location geofences with enter/leave alerts",
            ),
        ),
    )
}
