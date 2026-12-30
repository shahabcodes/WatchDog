package com.shahaabapps.watchdog.feature.guide

import com.shahaabapps.core.ui.tour.TourStep

/**
 * The on-screen walk-through: every control, one at a time, over the real
 * screens. Copy follows [AppGuideContent] (the chapter guide stays as the
 * long-form reference). Screens are ParentShell's tour keys; scenes are opened
 * by the screens themselves via TourScene. Steps whose control isn't showing
 * (no data yet, a card that only appears sometimes) are skipped automatically.
 */
object Walkthrough {

    // Screen keys understood by ParentShell's TourNavigator.
    private const val FAMILY = "home"
    private const val HOME = "overview"
    private const val RULES = "rules"
    private const val MAP = "map"
    private const val ACTIVITY = "screentime"
    private const val ALERTS = "alerts"
    private const val MANAGE = "manage"
    private const val SETTINGS = "settings"
    private const val DIAGNOSTICS = "diagnostics"

    private fun step(screen: String, target: String, title: String, text: String, scene: String? = null) =
        GuideWords.of(TourStep(id = target, screen = screen, target = target, title = title, text = text, scene = scene))

    val steps: List<TourStep> = listOf(
        // ---- Home: the whole family ----
        step(FAMILY, "fam.map", "Everyone on the map", "Each child's face sits where their phone last was. Tap a face to open that " +
            "child's page, or pull down on Home for fresh locations."),
        step(FAMILY, "fam.cards", "Your children", "A card for each child: where they are and the time they have left today. Tap a card " +
            "to open that child's page."),
        step(
            FAMILY, "fam.notice", "What needs you",
            "An ask from a child shows here with \"Allow\" and \"No\": the answer is given right on the card, and \"Undo\" " +
                "takes it back for about ten seconds. Tap the words to open the ask on its own page. Something switched " +
                "off on a phone shows here too.",
        ),
        step(
            FAMILY, "fam.actions", "Give time, Ring, Close apps, See screen",
            "Give time adds minutes to an app today without changing its rule. Ring a phone loudly, even " +
                "on silent, close every app for a while, or ask for a picture of a child's screen. With " +
                "several children you pick who.",
        ),
        step(FAMILY, "fam.today", "Today", "The latest arrivals, answered asks and closed apps across the family. \"See all\" opens " +
            "the Inbox."),
        step(
            FAMILY, "nav.bar", "Getting around",
            "\"Menu\" opens Home, Apps, Rules, the Inbox, the Map, Family and Settings. Apps, Rules and Map each have a " +
                "row at the top to pick the child; the Inbox is one list for the whole family.",
        ),

        // ---- A child's page ----
        step(HOME, "home.switcher", "Another child", "The pill beside Back goes to your other child, or lists them when you have more."),
        step(
            HOME, "home.bell", "Inbox",
            "The bell opens the Inbox: every child's asks and alerts in one list. A dot means an ask is waiting for " +
                "you.",
        ),
        step(HOME, "home.status", "Where they are", "The place they're at or near, whether the phone is online, and its battery."),
        step(HOME, "home.screentime", "Time left today", "What is left across the apps with a daily limit. The tiles under it are those " +
            "apps; tap one for its rule, or the number for every app."),
        step(HOME, "home.ring", "Ring", "Type a message if you like, then tap \"Ring now\". Their phone plays a loud alarm, even on " +
            "silent, and shows your message."),
        step(HOME, "home.locate", "Places", "Opens the Map for this child, with their saved places and where they went today."),
        step(HOME, "home.focus", "Bedtime", "Edits the Bedtime and School schedules, the hours when apps pause."),

        // ---- Focus sheet ----
        step(HOME, "focus.zone", "Time zone", "Schedules follow your child's home time zone. Tap to pick \"Use the phone's zone\" or " +
            "search for a city; it saves straight away.", scene = "home.focus"),
        step(HOME, "focus.bedtime", "Bedtime", "Switch it on, pull the end of the bars to set the hours " +
            "(or use \"Custom\" for \"From\" and \"Until\"), and tap the day letters under \"Days\". " +
            "\"Allowed apps\" stay usable.", scene = "home.focus"),
        step(HOME, "focus.school", "School", "Works like Bedtime: apps are closed during these hours, but phone calls still " +
            "work.", scene = "home.focus"),
        step(HOME, "focus.save", "Save", "Sends the schedule to your child's phone.", scene = "home.focus"),

        // ---- The rest of a child's page ----
        step(HOME, "home.verify", "Finish securing", "Tap \"Verify\", then scan the code from Okiddo " +
            "Kids → Me → Settings → \"Secure code\" on your child's phone. The banner names the phone " +
            "and goes once it's verified."),
        step(HOME, "home.protectionIncomplete", "Protection incomplete", "Appears when something is off " +
            "on your child's phone, like app blocking or a fake-location app. Most fixes are in Okiddo " +
            "Kids → Me → Setup."),
        step(HOME, "home.phone", "Their phone", "Battery, temperature, location health, tracking mode and Okiddo Kids' permissions. Tap " +
            "it " +
            "for the details; anything wrong with location also shows on the child's page."),
        step(HOME, "home.pendingApps", "New apps to review", "New apps are closed or open with " +
            "screenshots (your choice under \"New apps\" in Rules) until you decide. Tap \"Keep " +
            "screenshots on\", \"Allow\" or \"Block\"."),
        step(HOME, "shot.capture", "See their screen", "Tap \"Capture\" for a snapshot of what's on their screen now. It needs the phone " +
            "online and Accessibility on for Okiddo Kids."),
        step(HOME, "shot.gallery", "Your screenshots", "Tap one to open it full screen. \"Save all\" copies them to Pictures/WatchDog; " +
            "they're kept on this phone for 14 days."),
        step(HOME, "home.week", "This week", "A 7-day screen-time chart with the daily average."),
        step("phone", "home.permRequest", "Request", "On the Phone screen: sends your child an \"Action needed\" notification that opens " +
            "the right setting."),
        step(HOME, "home.bedtime", "Next focus window", "When Bedtime or School next starts, and when apps unpause."),

        // ---- Rules ----
        step(RULES, "home.focusCard", "Bedtime and School", "Your Bedtime and School schedules at a glance. Tap " +
            "either one to open its page."),
        step(RULES, "home.protection", "Keep the app on their phone", "Set a PIN so Okiddo Kids can't be removed, " +
            "and lock the phone's settings. Under \"Apps and alerts\", choose what happens to new apps " +
            "and downloaded files, and pick your safety alerts."),

        // ---- Map ----
        step(MAP, "map.mode", "Live and Today", "\"Live\" shows where your child is now. \"Today\" replays where they went."),
        step(MAP, "map.fresh", "How fresh", "How old the last location is. The dot dims once it's over 5 minutes old."),
        step(MAP, "map.recenter", "Back to your child", "Flies the map back to your child's current location."),
        step(MAP, "map.add", "Add a place", "Tap \"Add\" and pick a type, then tap the spot on the map. " +
            "Name it, set the size and choose arrival or leaving alerts."),
        step(MAP, "add.categories", "Pick a type", "Choose what you're adding, such as \"Home\" or \"School\". Then tap the spot on the " +
            "map, or search for the address.", scene = "map.add"),
        step(MAP, "add.area", "Draw an area", "Tap \"Draw an area instead\", then at least 3 points " +
            "around the edge and \"Finish\". \"Undo\" takes the last point back.", scene = "map.add"),
        step(MAP, "map.places", "Your places", "Opens the list, with every place and the latest arrivals and departures."),
        step(MAP, "places.list", "Places", "Tap a place to fly to it, or ⋮ for \"Edit\" or \"Delete\".", scene = "map.places"),
        step(MAP, "places.recent", "Latest arrivals", "The latest arrivals and departures. Arrival alerts wait 3 minutes inside; leaving " +
            "alerts wait 2 minutes outside.", scene = "map.places"),
        step(MAP, "today.pickers", "Pick a day", "Tap the date to choose a day, and the From and To times to look at part of " +
            "it.", scene = "map.today"),
        step(MAP, "today.sheet", "Stops and distance", "A stop is anywhere your child stayed for more than 15 minutes. Tap here for the " +
            "timeline: when they arrived, left and how long they stayed.", scene = "map.today"),
        step(MAP, "today.play", "Play it back", "Tap Play to watch the day, and drag the strip to jump to a moment.", scene = "map.today"),
        step(MAP, "today.speed", "Speed and stops", "Choose \"1×\", \"2×\" or \"4×\", or skip to the previous or next " +
            "stop.", scene = "map.today"),
        step(MAP, "today.fit", "Fit and recenter", "Fit the whole day on screen, or fly back to your child.", scene = "map.today"),

        // ---- Activity ----
        step(ACTIVITY, "activity.total", "Screen time today", "Today's total for the child picked in the row above, updated as " +
            "Okiddo Kids reports usage."),
        step(ACTIVITY, "activity.search", "Find an app", "Type in \"Search apps\" to find one by name."),
        step(ACTIVITY, "activity.sort", "Sort the list", "Tap \"Sort\" for \"Time used today\", \"Name\" " +
            "or \"Newest first\", which also shows each app's install date."),
        step(ACTIVITY, "activity.app", "Apps and rules", "Each row shows today's time and what is left. The switch blocks an app or " +
            "opens it again; tap the row for its limit, hours and more."),
        step(ACTIVITY, "activity.waiting", "Waiting for apps", "Open Okiddo Kids on your child's phone so it sends its list of apps."),
        step(ACTIVITY, "rule.block", "Open, or not", "Open follows the limit and hours. With screenshots also sends you " +
            "screenshots at random moments while it's open. Switch Open off and the app can't be opened.", scene = "activity.rule"),
        step(ACTIVITY, "rule.limit", "Time a day", "The most time per day, from \"15m\" to \"3h\", or \"No limit\".",
            scene = "activity.rule"),
        step(ACTIVITY, "rule.hours", "Hours", "Slide over the bars under \"Half hours\" to open or close hours, " +
            "or tap \"Custom\" then \"Add a time\" for exact minutes and days.", scene = "activity.rule"),
        step(ACTIVITY, "rule.save", "Saved as you tap", "Each change goes to your child's phone at once, " +
            "with Undo. Limits and hours follow your child's time zone, set in Rules.", scene = "activity.rule"),

        // ---- Inbox ----
        step(
            ALERTS, "alerts.title", "Inbox",
            "Asks, closed apps and place alerts for every child, in one list. What needs a look on a phone shows " +
                "under the asks.",
        ),
        step(
            ALERTS, "alerts.request", "An ask",
            "Your child's ask, with the app and when it came in. Answer \"Not now\" right here, or tap the ask to open " +
                "it on its own page: the minutes go up and down in fives, then \"Give …\" or \"Not now\", with \"Undo\" for " +
                "about ten seconds.",
        ),
        step(
            ALERTS, "alerts.history", "History",
            "Today by time of day, then \"Before today\", for the whole family: answered asks with what you decided, " +
                "closed apps a child tried to open, and arrivals and departures. Each row says which child.",
        ),
        step(
            ALERTS, "alerts.clear", "Clear the list",
            "Clears the list at once, for every child. \"Undo\" brings it back for about ten seconds; after that this " +
                "history is deleted for every parent.",
        ),

        // ---- Your children sheet ----
        step(HOME, "sheet.child", "Your children", "Tap a child to switch the whole app to them. The tick marks who you're " +
            "viewing.", scene = "home.sheet"),
        step(HOME, "sheet.add", "Add child", "Pair another phone by scanning its Okiddo Kids code.", scene = "home.sheet"),
        step(HOME, "sheet.manage", "Manage children", "Parents, restoring a reinstalled phone, and removing a " +
            "child.", scene = "home.sheet"),
        step(HOME, "sheet.guide", "App guide", "Opens the readable guide. Each chapter has \"Show me\" to walk you through that screen, " +
            "and the full walk-through is offered there too.", scene = "home.sheet"),
        step(HOME, "sheet.settings", "Settings", "Look, map style, language, your account and signing " +
            "out. Also the gear at the top of Home.", scene = "home.sheet"),

        // ---- Manage children ----
        step(MANAGE, "manage.card", "Each child", "Shows whether their phone is online (checked in within 5 minutes) or offline. Tap " +
            "a child for their picture, name, parents, restoring a reinstalled phone, and removing them."),
        step(MANAGE, "menu.parents", "Parents", "Every parent account for this child; yours is marked \"(you)\". Removing a parent needs " +
            "approval on your child's phone.", scene = "manage.menu"),
        step(MANAGE, "menu.restoreScan", "Bring rules back", "Okiddo Kids reinstalled? Don't add a new child: scan its code here and " +
            "they " +
            "keep their places, rules and history.", scene = "manage.menu"),
        step(MANAGE, "menu.restoreGallery", "From a screenshot", "The same restore, from a screenshot of Okiddo Kids' " +
            "code.", scene = "manage.menu"),
        step(MANAGE, "menu.remove", "Remove", "Unlinks only your account. If you were the last parent, Okiddo Kids' restrictions turn " +
            "off on " +
            "that phone.", scene = "manage.menu"),
        step(MANAGE, "manage.restoreWaiting", "Restore waiting", "With another parent, a restore waits 30 minutes. Any parent can tap " +
            "here to cancel it.", scene = "manage.menu"),
        step(MANAGE, "manage.add", "Add a child", "Pairs a new child's phone."),

        // ---- Settings ----
        step(SETTINGS, "settings.appearance", "Look", "Pick \"Auto\", \"Light\" or \"Dark\". It " +
            "applies right away."),
        step(SETTINGS, "settings.mapStyle", "Map style", "Every map in Okiddo uses your choice. \"Auto\" turns dark " +
            "at night, and every map is dark while the app is."),
        step(SETTINGS, "settings.twoFactor", "Two-step sign-in", "A second lock on your account, with an authenticator app " +
            "and backup codes."),
        step(SETTINGS, "settings.password", "Change password", "Enter your current password and the new one twice, plus a code if " +
            "two-factor is on."),
        step(SETTINGS, "settings.reset", "Reset password by email", "Emails you a link for setting a new password."),
        step(SETTINGS, "settings.signout", "Sign out", "Asks first, then signs you out. This phone stops getting alerts until you sign " +
            "in again."),
        step(SETTINGS, "settings.guide", "Show me how it works", "Starts this walk-through again."),
        step(SETTINGS, "settings.readGuide", "Guide", "Every screen explained in short chapters, with tips."),
        step(SETTINGS, "settings.diagnostics", "Help report", "A log of errors and actions to help fix problems."),
        step(SETTINGS, "settings.about", "About", "Your version number and what's new."),

        // ---- Diagnostics ----
        step(DIAGNOSTICS, "diag.collect", "Collect a log", "On by default. It records errors, warnings and actions, never " +
            "locations or content."),
        step(DIAGNOSTICS, "diag.sources", "Choose a log", "\"This phone\", \"My account (all my phones)\" or one of your children's " +
            "phones."),
        step(DIAGNOSTICS, "diag.refresh", "Refresh", "Reloads the log. Newest events come first: errors red, warnings amber."),
        step(DIAGNOSTICS, "diag.copy", "Copy", "Copies the log so you can paste it to support."),
        step(DIAGNOSTICS, "diag.share", "Share", "Sends the log straight to another app. That's the tour: tap \"Done\", or read the full " +
            "guide."),
    )
}
