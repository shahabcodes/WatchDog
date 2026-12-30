package com.shahaabapps.watchdog.feature.guide

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.GetApp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VerifiedUser

private fun step(title: String, body: String) = GuideStep(title, body)

/** The App guide's chapters from "Rules" on (rules, family and account, the child's side, help), in reading order. */
internal val rulesChapters: List<GuideChapter> = listOf(
    GuideChapter(
        id = "app_rules",
        title = "App rules and limits",
        icon = Icons.Filled.Timer,
        tagline = "Close an app, get screenshots of it, cap it, or set its hours.",
        whereToFind = "Apps → tap an app",
        steps = listOf(
            step("Open or not", "With \"Open\" on, the app follows the limit and hours below. Turn it off and the app can't be opened at " +
                "all; its limit and hours are kept for when you open it again."),
            step("With screenshots", "Turn on \"With screenshots\" and the app stays open, and you get a screenshot about once a " +
                "minute while it's open (you can pick every 5 minutes, or 2 or 4 a minute, instead). Your child sees a short notice " +
                "when such an app opens. Apps that hide their screen, such as banking apps, show \"This app hides its screen\" " +
                "instead."),
            step("See the screenshots", "These apps are marked with an eye. Tap \"Apps with screenshots\" at the top of Apps, or " +
                "\"Screenshots of this app\" in an app's rule, to see them by visit. They stay on the server for 3 days and on your " +
                "phone for 14."),
            step("Time a day", "Tap \"15m\", \"30m\", \"1h\", \"2h\" or \"3h\" as the most time per day, \"No limit\", or \"Other…\" " +
                "for any other time."),
            step("Hours", "Tap \"Hours\". Under \"Half hours\" the day is a row of bars: slide over them to open " +
                "hours, and over open hours to close them, or tap a ready-made time such as \"All day\". Under " +
                "\"Custom\" tap \"Add a time\" for exact minutes and days: tap \"From\" or \"To\" to turn its " +
                "wheels, pick its days, or X to remove it. The app works only in the open hours. Each change is " +
                "saved at once."),
            step("No floating player", "Turn this on to stop the app playing in a small window over other apps " +
                "(picture-in-picture). Okiddo Kids closes that window; the app itself still opens full screen."),
            step("Check pictures", "Turn this on for apps where your child can come across pictures, such as a browser. " +
                "While the app is open, the phone itself checks the screen and closes the app when it sees an " +
                "explicit picture; you get an alert. No picture leaves the phone. It can miss things and can be wrong, and it " +
                "can't see apps that hide their screen, such as Netflix or private browser tabs."),
            step("Private browsing", "On a browser's page, tap \"Private browsing\" so it " +
                "reads \"Not allowed\". A browser hides its screen for a private (incognito) tab, so " +
                "nothing there can be checked or captured; with this set, Okiddo Kids closes the app " +
                "when that happens and tells you. Leave it \"Allowed\" for other apps: video and banking " +
                "apps hide their screens too and would keep closing."),
            step("Saved as you tap", "Each change goes to your child's phone as soon as you tap it, and " +
                "\"Undo\" takes the last one back. To clear a rule, tap \"Remove rule\", then \"Remove\"."),
        ),
        tip = "An app's page has no Save button: changes save as you tap. Limits and hours follow your " +
            "child's time zone, set under \"Time zone\" in Rules. Changing a rule cancels any extra time " +
            "you approved earlier for that app.",
    ),
    GuideChapter(
        id = "requests",
        title = "Requests and notifications",
        icon = Icons.Filled.QuestionAnswer,
        tagline = "Answer your child's asks.",
        whereToFind = "Menu → Inbox",
        steps = listOf(
            step("Your child asks", "Your child can ask for more time, to unlock an app, to stay up " +
                "later, to use an app during school, or to use a closed app with screenshots. Asks still " +
                "waiting for you sit at the top of the Inbox."),
            step(
                "Approve",
                "On Home, an ask comes with \"Allow\" and \"No\", and the answer is given right on the card. In the Inbox, " +
                    "one tap gives what your child asked for, or 30 minutes. Tap the ask itself to open it on its own page: " +
                    "the minutes go up and down in fives, then \"Give …\" or \"Not now\". \"Until a time, always, or with " +
                    "screenshots\" lists the other ways to say yes; with screenshots stays on until you change it in Apps.",
            ),
            step(
                "Not now",
                "\"Not now\" turns the ask down; it doesn't snooze it. \"Undo\" stays up for about ten seconds to take the " +
                    "answer back, and your child hears nothing until then. Your child is told kindly and can ask again later.",
            ),
            step(
                "From a notification",
                "\"Approve\" on the notification opens the ask on its own page in Okiddo. \"Not now\" answers straight away, " +
                    "with Undo. Under \"Earlier\", the Inbox keeps the whole family's answered asks and closed apps as " +
                    "\"Morning\", \"Afternoon\" and \"Evening\" for today, then \"Before today\"; each row says which child. The " +
                    "chips \"All\", \"Asks\", \"Closed apps\" and \"Arrivals\" filter the list.",
            ),
            step(
                "Place history",
                "Today's parts and \"Before today\" also list arrivals and departures. \"Clear the list\" at the bottom " +
                    "clears it at once, for every child. \"Undo\" brings it back for about ten seconds; after that this history " +
                    "is deleted for every parent.",
            ),
        ),
        tip = "Safety alerts, such as protection being turned off or fake GPS, arrive only as phone notifications. They don't appear on " +
            "this screen.",
    ),
    GuideChapter(
        id = "focus_modes",
        title = "Bedtime and School",
        icon = Icons.Filled.Bedtime,
        tagline = "Set the hours when apps pause.",
        whereToFind = "Menu → Rules → Bedtime · School",
        steps = listOf(
            step("Time zone", "Schedules follow your child's home time zone. In Rules, tap \"Time " +
                "zone\", then choose \"Use the phone's zone\" or search for a city. Your choice saves as " +
                "soon as you pick it."),
            step("Turn a mode on", "In Rules, tap \"Bedtime\" or \"School\" to open its page, then tap " +
                "the tile that says \"Tap to switch it on\". Apps are closed during these hours, but " +
                "phone calls still work."),
            step(
                "Set times and days",
                "Pull the end of the bars to change the hours, or switch to \"Custom\" and tap \"From\" " +
                    "or \"Until\" to pick a time. A window can run past midnight. Under \"Days\", tap " +
                    "the day letters to choose the days.",
            ),
            step("Allowed apps", "Under \"Allowed apps\", tap the row, tick the apps that stay usable, " +
                "then tap \"Done\". \"None — everything is closed\" means no apps are allowed."),
            step("Done", "Each change on the page is sent to your child's phone as you make it. Switching a " +
                "window off asks first. \"Done\" at the bottom closes the page. The child's page then shows " +
                "a banner such as \"Bedtime at 9:00 PM\"."),
        ),
        tip = "\"Bedtime\" on a child's page opens both schedules together in one sheet. There, tap " +
            "\"Save\"; leaving the sheet with unsaved changes asks before dropping them. If " +
            "your child's phone stays on another time zone for 2 hours, you get the \"The phone is " +
            "travelling\" alert.",
    ),
    GuideChapter(
        id = "protection",
        title = "Protection",
        icon = Icons.Filled.Lock,
        tagline = "Keep Okiddo Kids on, and new apps in check.",
        whereToFind = "Menu → Rules → Keep the app on their phone",
        steps = listOf(
            step("Needs a PIN to remove", "In Rules, tap \"Needs a PIN to remove\" under \"Keep the app on " +
                "their phone\". Switch it on, type a PIN of 15 to 20 digits, and tap \"Save\". Write the " +
                "PIN down: Okiddo can never show it again, only reset it."),
            step("Finish on their phone", "On your child's phone, open Okiddo Kids → Me → \"Setup\", tap " +
                "\"Turn on\" for \"Uninstall protection\", then \"Activate this device admin app\". " +
                "Until then, the row in Rules says \"Not active yet\", and the \"Protection incomplete\" " +
                "card on the child's page offers \"Ask {child}'s phone to turn it on\"."),
            step("Lock the phone settings", "In the same sheet, \"Lock the phone settings\" keeps " +
                "your child out of the Settings pages that could switch Okiddo Kids off. Your PIN " +
                "unlocks them on the phone."),
            step("New apps", "Tap \"New apps\" and choose \"Wait for you\" (closed until you decide), " +
                "\"Open with screenshots\" (they work, and you get a screenshot a minute) or \"Open " +
                "right away\", then tap \"Save\". Apps that wait appear on the child's page under \"New " +
                "apps to review\", where you tap \"Keep screenshots on\", \"Allow\" or \"Block\"."),
            step("Pop-ups and split screen", "Tap \"Pop-ups, split screen\" and choose " +
                "\"Always closed\", \"Closed at rest times\" (during Bedtime and School) or \"Allowed\", " +
                "then tap \"Save\". When closed, an app your child opens in a pop-up window, split " +
                "screen or picture-in-picture is covered and closed, so closed apps can't hide there."),
            step("Tell me when", "Tap \"Tell me when\" and turn each alert on or off: \"Something " +
                "is switched off\", \"The date or time is changed\", \"A fake location is used\", \"The " +
                "phone is travelling\", \"The phone goes quiet\" and \"A closed app is tried\". Then tap " +
                "\"Save\". \"Something is switched off\" also covers USB debugging being turned on and a " +
                "parent's phone waiting for approval on your child's phone."),
        ),
        tip = "Each sheet applies only when you tap \"Save\", and closing one with changes asks before " +
            "dropping them. \"Change the PIN\" sets a new PIN, and switching \"Needs a PIN to remove\" " +
            "off keeps the old one. Choosing \"Allow\" for a new app also removes any limit or hours you " +
            "set for it.",
    ),
    GuideChapter(
        id = "app_installs",
        title = "App installs",
        icon = Icons.Filled.GetApp,
        tagline = "Control apps from outside the Play Store.",
        whereToFind = "Menu → Rules → Downloaded files",
        steps = listOf(
            step("Switch it on", "Turn on \"Check them first\": installs and updates from anywhere but " +
                "the Play Store are blocked."),
            step("Pick a mode", "Turn on \"Only the ones I pick\" to block everything you haven't " +
                "picked. Leave it off to block only the apps you pick."),
            step("Choose apps", "Flip the switch next to each app. You can search by name or package, and sort with \"Selected first\", " +
                "\"Name A–Z\", \"Name Z–A\" or \"Package\"."),
            step("Add by package name", "For an app that isn't on the phone yet, tap \"Add by package name\", type its package name " +
                "(for example com.android.chrome), then tap \"Add\"."),
            step("What Okiddo Kids needs", "Only Accessibility on your child's phone, which Okiddo Kids' setup already turns on. " +
                "It needs no access to files."),
        ),
        tip = "Every change saves straight away, so there's no Save button. Installs from a computer over USB can't be stopped, but you " +
            "are notified about them.",
    ),
    GuideChapter(
        id = "alerts",
        title = "Alerts you'll get",
        icon = Icons.Filled.NotificationsActive,
        tagline = "What pings your phone, and why.",
        whereToFind = "Android notification shade → Okiddo",
        steps = listOf(
            step("Allow notifications", "When Okiddo first opens, it asks to send notifications. Tap \"Allow\", or alerts can't reach " +
                "you."),
            step("Places", "You get \"{child} arrived at …\" and \"{child} left …\" for places that have alerts on. The place name is " +
                "decrypted on your phone, so the server never sees it."),
            step("Requests and new apps", "Requests from your child come with \"Approve\" and \"Not now\" buttons. \"New app on " +
                "{child}'s phone\" means Okiddo Kids blocked an app that was just installed."),
            step("Closed apps", "\"{child} tried to open …\" says which closed app and why, such as \"Bedtime\" or \"Daily limit " +
                "reached\". You get at most one per app every 10 minutes, with \"tried 4 times\" when your child kept trying. Tap it to " +
                "see that app's rules. The app's name is decrypted on your phone, so the server never sees it."),
            step("Protection changes", "\"Okiddo Kids protection changed on {child}'s phone\" means something was weakened, such as app " +
                "blocking, the clock, fake GPS or USB debugging. It also comes when a parent's phone (yours or someone else's) is " +
                "waiting for \"Is this your parent's new phone?\" on your child's phone; tapping \"Yes, approve\" in " +
                "Okiddo Kids clears it. If that " +
                "wasn't you, someone may have your Okiddo login. While something stays off, \"{child}'s phone isn't fully protected\" " +
                "reminds you once a day."),
            step("Check-ins and travel", "\"No contact with {child}'s phone\" means Okiddo Kids hasn't checked in for 3 hours, and " +
                "\"{child}'s phone is back\" follows when it does. A time-zone alert suggests switching Focus when your child travels."),
            step("Family changes", "You're told when a parent is added or removed, and when a reinstalled phone is restored. These " +
                "alerts can't be turned off."),
            step("Tune them", "Turn safety alerts on or off for each child in Rules → \"Tell me when\". " +
                "In Android settings, Okiddo's notifications are grouped as \"Place alerts\", \"Child " +
                "requests\" and \"Closed apps\"."),
        ),
        tip = "Muting \"Place alerts\" in Android also mutes safety and family alerts. Signing out stops all alerts on this phone.",
    ),
    GuideChapter(
        id = "manage_children",
        title = "Children and co-parents",
        icon = Icons.Filled.People,
        tagline = "Parents, restores and removals.",
        whereToFind = "Menu → Family",
        steps = listOf(
            step("See every child", "Each card shows \"Online\" or \"Offline\". Tap a child for their picture, name, parents, the " +
                "restore options and \"Remove\"."),
            step("Parents of a child", "Tap a child, then \"Parents\" to see every parent account. Yours is marked \"(you)\"."),
            step("Remove another parent", "Tap \"Remove\" next to a parent, then \"Ask to remove\". Nothing changes until it's approved " +
                "on your child's phone, and every parent is told."),
            step("Reinstalled Okiddo Kids?", "Don't add the phone as a new child. On that phone, open Okiddo Kids and tap " +
                "\"This phone was here before\" to show its QR code."),
            step("Restore it", "In Okiddo, open Family, tap the child, then \"Bring rules back\", and scan that code (or tap \"Pick a " +
                "screenshot of the code\"). Your child keeps their places, rules and history, and Okiddo Kids restarts once."),
            step("Restore waiting", "If another parent also looks after this child, the restore waits 30 minutes. During that time, any " +
                "parent can open the child in Family and tap \"Restore waiting\" to stop it."),
            step("Remove a child", "Tap a child, then \"Remove {child}\" at the bottom, and \"Remove\" " +
                "again to confirm. This unlinks only your account. If you were the last parent, Okiddo " +
                "Kids' restrictions turn off on that phone."),
        ),
        tip = "A restore only works once Okiddo Kids has stopped checking in from the original install, so wait 10 minutes after " +
            "reinstalling. A request to remove a parent expires after 24 hours.",
    ),
    GuideChapter(
        id = "settings",
        title = "Settings",
        icon = Icons.Filled.Settings,
        tagline = "Look, maps, language and your account.",
        whereToFind = "Menu → Settings",
        steps = listOf(
            step("Look", "Under \"Look\", pick \"Auto\", \"Light\" or \"Dark\". \"Auto\" follows " +
                "the phone's light or dark setting. The change applies right away."),
            step("Map style", "Pick \"3D\", \"Standard\", \"Bright\", \"Muted\", \"Dark\" or \"Auto\" (dark at night). Every map in " +
                "Okiddo uses your choice."),
            step("Reset password by email", "Tap \"Reset password by email\", then \"Send link\", to email " +
                "yourself a link for setting a new password."),
            step("Sign out", "\"Sign out\", near the bottom, asks first (\"Stay signed in\" cancels), " +
                "then signs you out. This phone stops getting alerts, and your children's phones stop " +
                "sharing data with it. Signing back in on the same phone doesn't need a new approval on " +
                "your child's phone."),
            step("Help", "\"Show me how it works\" shows every control on the real screens, \"Guide\" " +
                "opens these chapters, and \"Help report\" keeps a log that helps fix problems."),
            step("About", "Scroll down to see your version number and \"What's new\"."),
        ),
        tip = "Look, text size and map style are saved on this phone only.",
    ),
    GuideChapter(
        id = "security",
        title = "Two-step sign-in and password",
        icon = Icons.Filled.VerifiedUser,
        tagline = "A second lock on your account.",
        whereToFind = "Menu → Settings → Two-step sign-in",
        steps = listOf(
            step("Turn on", "Tap \"Turn it on\". If asked, tap \"Send verification email\", tap the link " +
                "in the email, then \"I've verified it\". Re-enter your password and tap \"Continue\"."),
            step("Link your authenticator", "Scan the QR code with Google Authenticator or a similar " +
                "app, or tap \"Copy the key\" to copy the setup key. Tap \"I added it\", then enter the " +
                "6-digit code."),
            step("Save your backup codes", "You get 10 backup codes, shown only this once. Use \"Copy all\" or \"Share / save\" to keep " +
                "them somewhere safe, then tap \"I've saved them\"."),
            step("Manage backup codes", "Once it is on, the page shows how many backup codes you have " +
                "left. \"Get new backup codes\" gives you a new set, and the old codes stop working."),
            step("Turn it off", "Tap \"Turn it off\" and confirm with your password and a code."),
            step("Change password", "In Settings, tap \"Change password\". Enter your current password and the new one twice, then tap " +
                "\"Change password\". If two-factor is on, you also enter a code."),
        ),
        tip = "If you sign in with a backup code, two-step sign-in turns off and a \"Two-factor is off\" " +
            "notice offers \"Set up now\". The two-step sign-in screens can't be screenshotted, which " +
            "keeps your codes safe.",
    ),
    GuideChapter(
        id = "diagnostics",
        title = "Help report",
        icon = Icons.Filled.BugReport,
        tagline = "A log to help fix problems.",
        whereToFind = "Menu → Settings → Help report",
        steps = listOf(
            step("Collect a log", "\"Collect a log\" is on by default. It records errors, warnings " +
                "and actions with their date and time. It never records locations or content."),
            step("Choose a log", "Pick \"This phone\", \"My account (all my phones)\" or one of your children's phones. The log loads " +
                "straight away; tap \"Refresh\" to reload it."),
            step("Read the events", "The newest events come first. Errors are red, warnings amber, and everything else grey."),
            step("Send it", "Tap \"Copy\", or the share icon at the top, to send the log to support."),
        ),
        tip = "If \"My account\" shows \"alert NOT sent (no phone registered)\", no phone was signed in to get that alert.",
    ),
    GuideChapter(
        id = "child_view",
        title = "What your child sees",
        icon = Icons.Filled.ChildCare,
        tagline = "Okiddo Kids, from their side.",
        whereToFind = "Child's phone → Okiddo Kids → Home · My time · My apps · Me",
        steps = listOf(
            step("My apps", "Okiddo Kids' \"My apps\" tab shows your child which apps are \"Open now\" " +
                "and which are \"Closed\"; an eye marks apps that send you screenshots. Tapping an app " +
                "says why. From a closed app, \"Ask to use it with screenshots\" asks you to let them " +
                "use it while you get screenshots."),
            step("You're protected", "Okiddo Kids' Home tab shows how long your child can still play, " +
                "and \"You're protected\". \"My time\" shows today's and the week's screen time, and " +
                "\"Bedtime and school\"."),
            step("Block screens", "When a limit, bedtime or school time starts, your child sees a block screen with a button to ask you. " +
                "If you approve, the app opens again by itself."),
            step("Asking you", "\"Ask for more time\" lets your child pick 15 minutes, 30 minutes or 1 " +
                "hour, and the app, and sends you the ask (shown when an app has a daily limit; while " +
                "waiting, your child can cancel the ask). Block screens offer asks such as \"Ask for 15 " +
                "more minutes\", \"Ask to allow it\" or, for a closed app, \"Ask to use it with " +
                "screenshots\". Your child then sees \"Sent to your parent. Waiting…\"."),
            step("What you can see", "Their Me tab shows \"What they can see\": where the phone is, " +
                "which apps and for how long, their screen when you ask, apps with screenshots, and " +
                "battery. It also says \"Not your messages\" and \"Not your photos\", and that a " +
                "screenshot shows whatever is on the screen."),
            step("Locked settings", "With \"Lock the phone settings\" on, opening those pages sends them " +
                "back to the home screen with \"Okiddo Kids settings are locked. Ask a parent to unlock " +
                "them.\""),
        ),
        tip = "To remove Okiddo Kids, open Me → Settings → \"Take Okiddo Kids off this phone\" (or " +
            "\"Allow removal\" on the \"Uninstall protection\" row of Setup), and enter your PIN. This " +
            "gives a 2-minute window and switches off uninstall protection; if Okiddo Kids isn't " +
            "removed, tap \"Turn on\" on \"Uninstall protection\" again.",
    ),
    GuideChapter(
        id = "troubleshooting",
        title = "Troubleshooting",
        icon = Icons.Filled.Build,
        tagline = "Quick fixes for common problems.",
        whereToFind = "A child's page → Phone → Location",
        steps = listOf(
            step("Location unknown", "Check \"Location\" on the child's Phone page and fix what it says " +
                "on your child's phone. Then swipe down on Home."),
            step("Location or history stuck", "This often happens after reinstalling Okiddo. On your " +
                "child's phone, open Okiddo Kids → Me → Settings → \"Share the keys again\". If the " +
                "Verify banner shows on the child's page, \"Connect again\" on its screen does the same " +
                "from your phone."),
            step("A new phone for you", "If you signed in on a new phone, or reinstalled Okiddo (or cleared its data), open Okiddo Kids " +
                "on " +
                "your child's phone and tap \"Yes, approve\" on \"Is this your parent's new phone?\". Until then, your " +
                "new phone can't see their " +
                "data. Signing out and back in on the same phone doesn't need a new approval. If Okiddo Kids asks anyway, update both " +
                "phones " +
                "to the latest version."),
            step("You're offline", "You can keep making changes. The pill says \"Waiting to sync\" while you're offline, then " +
                "\"Syncing…\" and \"Synced\" once you're back online."),
            step("Pairing won't work", "Scan the newest code from Okiddo Kids. If the camera doesn't react, use \"Pick a screenshot " +
                "of the code\", or leave the screen and open it again."),
            step("No alerts arriving", "Allow notifications for Okiddo in Android settings. Then check " +
                "Settings → \"Help report\" → \"My account\" to see whether each alert was sent."),
        ),
        tip = "If Okiddo Kids was reinstalled on your child's phone, restore it from Family rather than adding a new child.",
    ),
)
