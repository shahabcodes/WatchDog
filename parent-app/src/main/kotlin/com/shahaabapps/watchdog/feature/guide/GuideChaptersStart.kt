package com.shahaabapps.watchdog.feature.guide

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Screenshot
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.TouchApp

private fun step(title: String, body: String) = GuideStep(title, body)

/** The App guide's "Getting started" and "Every day" chapters, in reading order. */
internal val startChapters: List<GuideChapter> = listOf(
    GuideChapter(
        id = "welcome",
        title = "Welcome to Okiddo",
        icon = Icons.Filled.FamilyRestroom,
        tagline = "Time, apps and places, in one calm place.",
        whereToFind = "Menu → Home · Apps · Rules · Inbox · Map · Family",
        steps = listOf(
            step("Two apps, one family", "Okiddo is your app. Your child's phone runs a separate app called Okiddo Kids. Okiddo Kids " +
                "reports " +
                "location and screen time, and applies the rules you set here."),
            step("Private by design", "Place names and locations, routes, app lists, rules and focus schedules are end-to-end encrypted. " +
                "Only Okiddo and Okiddo Kids on your family's phones can read them, not the server."),
            step("Their phone has the final say", "Nothing links until someone holding your child's " +
                "phone taps \"Yes, approve\" in Okiddo Kids. The same applies when a parent is added or " +
                "removed, or when you sign in on a new phone or reinstall Okiddo. Signing out and back " +
                "in on the same phone doesn't need a new approval."),
            step("Getting around", "Tap \"Menu\" at the bottom. \"Home\" shows the whole family, \"Apps\" screen time and app rules, " +
                "\"Rules\" bedtime and protection, \"Inbox\" asks and alerts, and \"Map\" places and live location. A row at " +
                "the top of each picks the child."),
            step("Works offline too", "Changes you make without internet are saved on your phone. A pill at the bottom says \"Saved – " +
                "will reach {child}'s phone when you're back online\", then \"Waiting to sync\". Back online, it shows \"Syncing…\" and " +
                "then \"Synced\"."),
        ),
        tip = "Your child doesn't need an account. Only parents sign in to Okiddo.",
    ),
    GuideChapter(
        id = "account",
        title = "Your parent account",
        icon = Icons.Filled.AccountCircle,
        tagline = "Create it once, keep it safe.",
        whereToFind = "Signed out → Welcome → Create an account / I already have an account",
        steps = listOf(
            step("Create an account", "Tap \"Create an account\". It takes three short steps. Enter your " +
                "email and tap \"Next\". Under \"Make a password\", pick at least 10 characters with a " +
                "small letter and a number (each chip turns green as you meet it), type it again in " +
                "\"Password again\" and tap \"Next\". Under \"Sign here\", tap the line to sign that " +
                "you're the parent or guardian, then tap \"Create account\"."),
            step("Set up your profile", "\"Your profile\" opens next. Only your name is required. \"Tap to add a photo\" and " +
                "\"Date of birth\" are optional, then tap \"Continue\"."),
            step("Sign in", "Tap \"I already have an account\", enter your email and password, then tap " +
                "\"Sign in\". \"Show\" and \"Hide\" at the end of the password field show or hide your " +
                "password."),
            step("Two-step sign-in", "If two-step sign-in is on, \"Enter your 6-digit code\" opens " +
                "next. Type the code from your authenticator app, or tap \"Paste\": the sixth digit " +
                "signs you in, so there is no button to tap. Lost your authenticator? Tap \"Use a backup " +
                "code\", type one of your ten codes and tap \"Sign in\". This turns two-step sign-in off " +
                "so you can set it up again."),
            step("Forgot your password?", "On Sign in, type your email and tap \"Forgot password?\". " +
                "\"Check your inbox\" confirms the email was sent, with \"Open email\" and " +
                "\"Send it again\"."),
        ),
        tip = "No verification email is sent at sign-up. The first time you pair a child, Okiddo asks you to verify your email and " +
            "sends the link then. Tap it, then scan the code again.",
    ),
    GuideChapter(
        id = "add_child",
        title = "Add your child",
        icon = Icons.Filled.QrCodeScanner,
        tagline = "Scan Okiddo Kids' code, then approve on their phone.",
        whereToFind = "Menu → Family → Add a child",
        steps = listOf(
            step("Start on your child's phone", "Install Okiddo Kids on your child's phone and open it. On \"Who is this phone " +
                "for?\", enter their name and tap \"Continue\". Okiddo Kids then shows a pairing QR code."),
            step("Scan the code", "The first time, \"Add a child\" opens by itself after your profile. Hold Okiddo Kids' " +
                "code " +
                "inside the frame. If the camera is blocked, tap \"Enable camera\"."),
            step("Or use a screenshot or the code", "Tap \"Pick a screenshot of the code\" and pick a picture of " +
                "Okiddo Kids' code, for example a screenshot your child sent you. Can't scan at all? " +
                "Type the 8-character code shown under the QR code and tap \"Connect with the code\"."),
            step("Approve on their phone", "\"Now tap Approve on their phone\" means Okiddo Kids is " +
                "asking to connect your account. On your child's phone, tap \"Yes, approve\" on \"Can a " +
                "parent look after this phone?\" within 15 minutes."),
            step(
                "All set",
                "Once their phone approves, you see that your child is connected. Tap \"Set the first rules\" to answer four " +
                    "questions, or \"Later, go home\".",
            ),
            step("If it fails", "Red text explains what went wrong, for example an expired code or \"Verify your email first\". Each " +
                "code lasts 10 minutes and works once, so scan the newest one."),
        ),
        tip = "If you typed the code instead of scanning it, Okiddo asks you to scan it once later, to " +
            "check the connection. Until a child is linked, this pairing screen is all Okiddo shows.",
    ),
    GuideChapter(
        id = "child_phone",
        title = "Set up your child's phone",
        icon = Icons.Filled.PhoneAndroid,
        tagline = "Give Okiddo Kids what it needs to work.",
        whereToFind = "Child's phone → Okiddo Kids → Me → Setup",
        steps = listOf(
            step("Finish setup", "The list is for grown-ups: a green light means on, a red one is still " +
                "to do. Tap \"Turn on\" for \"Screen time\" (usage access) and for \"Closing apps\" " +
                "(accessibility). These turn on screen time, app blocking and screen capture."),
            step("Enable places", "Tap \"Turn on\" for \"Location access\" and for \"Location, all the " +
                "time\", and choose \"Allow all the time\" when Android asks, so places and live " +
                "location work."),
            step("Keep Okiddo Kids running", "Tap \"Turn on\" for \"Run in the background\". On some " +
                "phones, also tap \"Open\" for \"Start when the phone turns on\"."),
            step("Enable alerts", "Tap \"Turn on\" for \"Notifications\". Turn on the optional " +
                "\"Full-screen ring alarm\" too, so a ring fills the screen."),
            step("Uninstall protection", "After you turn on \"Needs a PIN to remove\" in Okiddo, tap " +
                "\"Turn on\" for \"Uninstall protection\", then \"Activate this device admin app\"."),
            step("Answer approval requests", "\"Can a parent look after this phone?\", \"Is this your parent's new phone?\" " +
                "and the question about removing a parent only appear while Okiddo Kids is open. Nothing changes until " +
                "someone taps there."),
        ),
        tip = "\"Setup\" on Okiddo Kids' Me tab opens this list and says how many steps are left. After " +
            "a restore, go through this list again.",
    ),
    GuideChapter(
        id = "home",
        title = "Home and each child",
        icon = Icons.Filled.GridView,
        tagline = "The family at a glance, and a page for each child.",
        whereToFind = "Menu → Home, then tap a child",
        steps = listOf(
            step("The live map", "Home shows every child's face on the map and a card for each: where they are (for example " +
                "\"At Home\", or the street or place they are near) and the time they have left today. " +
                "Tap a card to open that child's page."),
            step("Switch children", "On a child's page, the pill beside Back goes to your other child, or lists them when you have " +
                "more. Adding and removing children is in \"Family\"."),
            step(
                "Inbox",
                "Tap the bell at the top right of a child's page to open the Inbox: every child's asks and alerts in one " +
                    "list.",
            ),
            step("Pull to refresh", "Swipe down from the top of Home to ask your children's phones for a fresh location."),
            step("Finish securing this connection", "If you see this banner, tap \"Verify\". On your " +
                "child's phone, open Okiddo Kids → Me → Settings → \"Secure code\", then scan that code. " +
                "The banner goes away once the connection is verified."),
            step("Protection incomplete", "This red card appears when something is wrong on your child's " +
                "phone, such as app blocking switched off or a fake-location app in use. Missing " +
                "permissions (app blocking, screen-time tracking, uninstall protection) are fixed in " +
                "Okiddo Kids → Me → Setup on their phone. For the others, use the phone's own Settings: " +
                "set the date and time to automatic, uninstall the fake-location app, or turn off " +
                "Developer options → USB debugging."),
        ),
        tip = "Scroll down a child's page for more cards; the next chapters cover them. A dot on the bell means an ask is waiting " +
            "for you.",
    ),
    GuideChapter(
        id = "quick_actions",
        title = "Quick actions",
        icon = Icons.Filled.TouchApp,
        tagline = "Ring, Places, Refresh and Bedtime.",
        whereToFind = "Home, or a child's page → Ring",
        steps = listOf(
            step("Ring", "Tap \"Ring\", pick a ready message or write your own if you like, then tap " +
                "\"Ring {child}\". Their phone plays a loud alarm, even on silent, and shows your " +
                "message."),
            step("What they see", "Your child sees \"Your family is ringing you\" with \"I'm okay, stop ringing\" and \"Snooze 5 " +
                "minutes\". The volume or power button also stops it."),
            step("Places", "On a child's page, tap \"Places\" to open the Map for them. It doesn't ask the phone for a new location."),
            step("Refresh", "Swipe down on Home to ask for a fresh, precise location. The spinner stops after about a " +
                "second, and the new location may arrive a little later."),
            step("Bedtime", "On a child's page, tap \"Bedtime\" to edit the Bedtime and School " +
                "schedules."),
        ),
        tip = "Ring and Refresh only work while your child's phone is online and Okiddo Kids is running. " +
            "Okiddo doesn't show whether a ring was delivered. For a full-screen ring, \"Full-screen " +
            "ring\" must be on under \"What Okiddo Kids may do on it\" on the Phone page.",
    ),
    GuideChapter(
        id = "phone_health",
        title = "Phone health and permissions",
        icon = Icons.Filled.BatteryStd,
        tagline = "See why location is fresh or stale.",
        whereToFind = "A child's page → Phone",
        steps = listOf(
            step("Location", "Under \"Location\", a green tick means location is updating " +
                "normally. An orange icon explains the problem, such as missing location permission or " +
                "battery saver, and how to fix it on your child's phone. A problem also shows on the " +
                "child's page."),
            step("Battery", "Shows the current level, a status such as \"Charging\" or how fast it " +
                "drains, and when the phone was last charged. Tap the tile for \"Battery, hour by " +
                "hour\". \"Battery today\" under the tiles charts the day."),
            step("Temperature", "Shows \"Normal\", \"Warm\" or \"Running hot\" and the highest reading " +
                "today. Tap the tile for \"Temperature, hour by hour\"."),
            step("Location tracking", "Pick \"Exact\", \"Balanced\" or \"Saver\". \"Balanced\" is " +
                "recommended: precise while moving and light on battery when still. Your choice saves " +
                "straight away."),
            step("What Okiddo Kids may do", "Under \"What Okiddo Kids may do on it\", each row has a " +
                "green or red dot. Tap \"Request\" on one that is off. Your child gets an \"Action " +
                "needed\" notification that opens the right setting. \"Things that could switch it off\" " +
                "lists the date and time, fake-location apps and USB debugging, with \"How to fix\"."),
        ),
        tip = "\"Online\" means the phone checked in within the last 5 minutes; otherwise the child's page says when it was last seen. " +
            "Okiddo Kids checks in about every 2 minutes.",
    ),
    GuideChapter(
        id = "screen_capture",
        title = "See their screen",
        icon = Icons.Filled.Screenshot,
        tagline = "A snapshot of what's on screen right now.",
        whereToFind = "Home, or a child's page → See screen",
        steps = listOf(
            step("Capture", "Tap \"Capture\". You'll see \"Waking the device…\", then \"Capturing the screen…\" and \"Receiving…\", and " +
                "then the new picture appears."),
            step("If nothing arrives", "A red message explains why, for example \"Couldn't reach the device. Make sure it's online and " +
                "Okiddo Kids is running.\" Tap \"Tap to try again\"."),
            step("Browse", "Swipe the strip of thumbnails, which starts with the newest. Tap one to open it full screen. Pinch or " +
                "double-tap to zoom, and swipe to move between pictures."),
            step("Save, share or delete", "In the full-screen view, use the download, share or bin icon. Under the thumbnails, \"Save " +
                "all\" copies every picture to Pictures/WatchDog, and \"Delete all\" removes them all after you confirm."),
            step("Where they're kept", "Screenshots are kept only on this phone and are deleted after 14 days. Uninstalling Okiddo or " +
                "clearing its data loses them. Copies you saved to the Gallery stay there."),
        ),
        tip = "Capture only works when Accessibility is on for Okiddo Kids and your child's phone runs Android 11 or newer. Your child " +
            "isn't " +
            "notified when you capture. The bin icon in the full-screen view deletes without asking first.",
    ),
    GuideChapter(
        id = "map_places",
        title = "Map and places",
        icon = Icons.Filled.Map,
        tagline = "Live location, saved places and arrival alerts.",
        whereToFind = "Menu → Map",
        steps = listOf(
            step("Live view", "The map centres on your child every time you open it. A pill shows how " +
                "fresh the location is, for example \"Updated 3 min ago\", and the dot dims once it's " +
                "over 5 minutes old. Tap \"Find {child}\" under the map to fly back to your child."),
            step("Add a place", "Tap \"Add\" and pick a type, such as \"Home\" or \"School\". Then tap " +
                "the spot on the map, or search for an address in the bar at the top. Tap the X on the " +
                "bar to stop. Taps on the map do nothing else, so you can look around freely."),
            step("Name it and set alerts", "In \"New place\", type a name, drag the \"Size\" slider (50 " +
                "to 1000 m) and pick an icon. Turn on \"Tell me when {child} arrives\" and \"Tell me " +
                "when {child} leaves\", then tap \"Save place\"."),
            step("Draw an area", "Tap \"Add\" → \"Draw an area instead\", then tap at least 3 points " +
                "around the edge. \"Undo\" takes the last point back. Tap \"Finish\", name the area, and " +
                "tap \"Save\"."),
            step("Manage places", "Tap the \"Places\" button to open the list. Tap a place to fly to it, " +
                "or tap ⋮ for \"Edit\" or \"Delete\". \"Latest arrivals\" lists the latest arrivals and " +
                "departures."),
            step("When alerts fire", "An arrival alert waits until your child has been inside for 3 minutes. A leaving alert waits until " +
                "they've been more than 100 m outside the edge for 2 minutes."),
        ),
        tip = "You can't change the shape of a drawn area; delete it and draw it again. A place with both alerts off stays on the map " +
            "but sends no alerts, and Home won't show \"At <place>\" for it. Use two fingers to rotate or tilt the map.",
    ),
    GuideChapter(
        id = "today_history",
        title = "Replay the day",
        icon = Icons.Filled.Timeline,
        tagline = "Where they went, and how long they stayed.",
        whereToFind = "Map → Today",
        steps = listOf(
            step("Pick a day and time", "Tap the date pill to choose a day. Tap the From and To times to look at part of the day."),
            step("Read the route", "The path is drawn as a line with numbered stops. Dashed grey lines mark gaps of more than 5 minutes " +
                "without a location, for example in a tunnel or while the phone was off."),
            step("Play it back", "Tap Play to watch the day, and choose \"1×\", \"2×\" or \"4×\" for " +
                "speed. Drag the strip to jump to a moment, or skip to the previous or next stop."),
            step("See every stop", "A stop is anywhere your child stayed for more than 15 minutes. Tap the panel header, which shows the " +
                "number of places and distance travelled, to open the timeline. Each stop shows when your child arrived and left, and " +
                "how long they stayed. Tap a stop to fly to it on the map."),
            step("Save a stop as a place", "If a stop isn't one of your places yet, tap \"Save place\". \"New place\" opens named " +
                "\"Home\", so rename it if needed and tap \"Save place\"."),
        ),
        tip = "Use \"Fit\" and \"Find\" at the side to fit the whole day on screen or to go back to your " +
            "child. Tapping the map doesn't add a place in Today view; tap \"Add\" to switch back to " +
            "Live first. The switch still reads \"Today\" when you pick another day.",
    ),
    GuideChapter(
        id = "activity",
        title = "Apps and screen time",
        icon = Icons.Filled.BarChart,
        tagline = "How long they used each app today.",
        whereToFind = "Menu → Apps",
        steps = listOf(
            step("Today's total", "The top of the screen shows today's screen time for the child picked in the row above. It " +
                "updates as Okiddo Kids reports usage."),
            step("Filter", "Show \"All\", or only \"With limits\" (a daily limit or hours), \"Closed\" or \"With screenshots\" apps."),
            step("Find an app", "Type in \"Search apps\", or tap \"Sort\" and choose \"Time used " +
                "today\", \"Name\" or \"Newest first\". \"Newest first\" also shows each app's install " +
                "date."),
            step("Read the rows", "Each row shows today's time and what is left. The switch blocks an app or opens it again, and an eye " +
                "marks an app that sends you screenshots. Tap a row for its limit, hours and more."),
            step("On the child's page too", "A child's page shows \"Time left today\" and the apps with " +
                "a limit. \"This week\" shows a 7-day chart with the daily average."),
            step("Empty list?", "If you see \"Waiting for app list\", open Okiddo Kids on your child's phone so it sends its list of " +
                "apps."),
        ),
        tip = "Tap any app to give it a rule. The next chapter shows how.",
    ),
)
