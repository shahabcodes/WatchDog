package com.shahaabapps.watchdog.feature.installguard

import com.shahaabapps.core.ui.tour.TourStep

/**
 * The live guide on App installs: its controls, one at a time, over the real
 * screen. It stays on this screen (no screen key), and steps whose control
 * isn't showing (the guard is off, no apps yet) are skipped.
 */
object InstallGuide {

    /**
     * Remembers that Home's "What's new" ran once
     * ([com.shahaabapps.watchdog.feature.guide.AppGuidePrefs]). Not "installs":
     * v0.1.371 saved that when its own auto-started screen guide ended, which
     * then kept "What's new" from ever showing.
     */
    const val ID = "installs_whatsnew"

    private fun step(target: String, title: String, text: String) =
        TourStep(id = target, screen = null, target = target, title = title, text = text)

    /** Once after the update, on Home: the App installs card, then "Show me how". */
    val whatsNew: List<TourStep> = listOf(
        TourStep(
            id = "whatsnew.installs",
            screen = "overview",
            target = "home.protection",
            title = "New: block updates from outside the Play Store",
            text = "Watch Dog can now stop an app you block from being updated from outside the Play Store, " +
                "whichever folder or app the update comes from. Find it in Protection, under New apps.",
        ),
    )

    /** The steps for the screen as it is: with the guard off, only how to turn it on. */
    fun stepsFor(enabled: Boolean): List<TourStep> =
        if (enabled) steps else listOf(steps.first().let { it.copy(text = it.text + " Once it's on, tap ? at the top for the rest.") })

    val steps: List<TourStep> = listOf(
        step(
            "installs.enable", "Turn it on",
            "Switch on \"Block apps from outside the Play Store\". Shield then stops the apps you pick from being " +
                "installed or updated from outside the Play Store. Play Store installs and updates aren't affected.",
        ),
        step(
            "installs.mode", "Block some, or allow some",
            "Off: only the apps you pick are blocked. On: only the apps you pick can come from outside the Play Store, and every " +
                "other app is blocked, updates included. Shield and system apps are never blocked.",
        ),
        step(
            "installs.search", "Find the app",
            "Search by name or package, or sort the list. These are the apps on your child's phone.",
        ),
        step(
            "installs.app", "Block its updates",
            "Tick an app to block it. A new version of it opened from a file manager, WhatsApp or Bluetooth is " +
                "closed at Android's install screen, and a copy saved in Downloads is held back.",
        ),
        step(
            "installs.addByName", "Not on their phone yet?",
            "Type its package name, like com.android.chrome, and tap \"Block this package\". New installs are " +
                "caught from Downloads only.",
        ),
        step(
            "installs.note", "What your child sees",
            "\"Install blocked\", with \"Ask to install\" or \"Ask to allow it\". Their ask arrives in the bell; " +
                "approve it and the app can install. Shield needs All-files access and Accessibility on their phone.",
        ),
    )
}
