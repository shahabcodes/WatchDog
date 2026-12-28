package com.shahaabapps.watchdog.feature.usage

import com.shahaabapps.core.model.PictureCheck

/**
 * The longer explanation of each part of an app's rule, shown from its "?" (or by
 * holding its tile). The page itself keeps to one short line per option.
 */
internal enum class RuleHelp(val title: String) {
    ACCESS("Open"),
    SCREENSHOTS("Screenshots"),
    LIMIT("Time a day"),
    TIMES("Times"),
    FLOATING("No floating player"),
    PRIVATE("Private browsing"),
    PICTURES("Check pictures"),
    REMOVE("Remove rule"),
}

/** The one short line under a box's title. */
internal fun ruleHelpLine(help: RuleHelp, appLabel: String): String {
    val app = appLabel.ifBlank { "this app" }
    return when (help) {
        RuleHelp.ACCESS -> "Whether $app can be opened."
        RuleHelp.SCREENSHOTS -> "Taken only while the app is on screen. How often:"
        RuleHelp.LIMIT -> "How long $app can be used each day."
        RuleHelp.TIMES -> "When $app can be used."
        RuleHelp.FLOATING -> "Closes the app's small floating video window."
        RuleHelp.PRIVATE -> "Turns off private (incognito) browsing."
        RuleHelp.PICTURES -> "Closes the app if an explicit picture shows."
        RuleHelp.REMOVE -> "Back to no rules."
    }
}

/** The full explanation, in paragraphs ([watchEverySeconds]: the screenshot rate picked). */
internal fun ruleHelpText(help: RuleHelp, watchEverySeconds: Int = DEFAULT_WATCH_SECONDS): List<String> = when (help) {
    RuleHelp.ACCESS -> listOf(
        "Open: can be used, within any daily limit or times you set.",
        "With screenshots: ${supervisedDescription(watchEverySeconds)}",
        "Not open: can't be opened at all. Its daily limit and times are kept for when you open it again.",
    )
    RuleHelp.SCREENSHOTS -> listOf(
        supervisedDescription(watchEverySeconds),
        "Screenshots are taken only while the app is on screen.",
    )
    RuleHelp.LIMIT -> listOf(
        "The most time the app can be used in a day. When it's used up, the app is off until the next day.",
        "Pick \"No limit\" to take the limit away, or \"Custom…\" for any time from 5 minutes to 10 hours.",
    )
    RuleHelp.TIMES -> listOf(
        "Only allow during: usable only during these times. Leave empty to allow all day.",
        "Block during: off during these times, usable the rest of the day.",
        "Times can cross midnight, and apply every day.",
    )
    RuleHelp.FLOATING -> listOf(
        "Closes the small video window this app can leave over other apps. It still opens full screen.",
    )
    RuleHelp.PRIVATE -> listOf(
        "Close when the screen is hidden.",
        "Turns off private (incognito) browsing. A browser hides its screen for a private tab; with this " +
            "on, Okiddo Kids closes the app when that happens and tells you.",
        "Use it for browsers only. Video and banking apps hide their screens too, so with this on they would keep closing.",
    )
    RuleHelp.PICTURES -> listOf(
        "While this app is open, the phone itself checks the screen and closes the app when it sees an " +
            "explicit picture. You get an alert; no picture leaves the phone.",
        "It can miss things, and it can't see apps that hide their screen, such as Netflix or private tabs.",
    ) + PictureCheck.LEVELS.map { (_, text) -> "${text.first}: ${text.second}" }
    RuleHelp.REMOVE -> listOf(
        "Clears everything set for this app: its access, daily limit, times and the switches. " +
            "A restriction added on the phone that shows here as part of the rule is removed with it.",
    )
}
