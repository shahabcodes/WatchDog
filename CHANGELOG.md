# Changelog

All notable changes to Watch Dog (parent) and Shield (child) are recorded here.
Versions are `0.1.<build>`, where `<build>` is the CI build number. Each CI build
on `main` publishes the APKs to a single rolling `latest` release and prunes
older releases to save storage; this file and the git log are the version history.

## Unreleased

- Okiddo Kids for Windows can be built hidden (`OKIDDO_HIDDEN`): no tray icon, no Start-menu shortcut, and kept out of the list of installed apps. It is in plain sight unless a build asks to hide it.
- The Windows service is locked so an administrator cannot stop, reconfigure or delete it through Windows' own tools; only the gated uninstall (once no parent looks after the PC) takes it off. A determined administrator with safe mode or the disk can still remove it, as Okiddo already warns.
- Windows updates can be signed and checked with a free key (`tools/sign-update.sh`, `tools/update-key.public.txt`, and the `verify_update` example); the app installs an update only when it is newer and its signature and hash match.
- Okiddo knows a third kind of device, "Computer": its own mark and words on Home, a child's page, Rules, Find anything and in every alert, in English and Arabic. What a computer has none of is left out: the map, battery, downloaded files, pop-ups, the picture check and the PIN to remove it. Okiddo says so when the child's Windows account is an administrator, because Okiddo Kids can then be removed.
- Server: alerts about a computer say "computer". One that said it was being switched off is reported after three days of silence instead of three hours; one that just stops answering is still reported after three hours. Nothing changes for phones.
- Fixed: a tip about downloaded files pointed at a place that had moved, so for new parents Okiddo opened at the bottom of a child's page, every time. It points at Rules now, once.
- Fixed in Arabic: "See screen" and "Ring" buttons had an English "'s" after the child's name.
- Okiddo Kids for Windows, a first version that only works with a local test server: pairing, time limits, closed apps, set hours, Bedtime and School, extra time, asks, messages, Ring, See screen, watched apps, the child's own rules, in English and Arabic. Not released.
- Samsung devices go by the name people know ("Galaxy S25 Ultra") instead of a factory code ("SM-S938B"), and one that has not said it is a phone or a tablet is told apart by that code.
- The quick actions (Give time, Ring, Close apps, See screen) lift only when held, on Home and on a child's page. They had jumped up at any touch, a tap or a scroll too.
- "Find anything" opens with the keyboard up, ready to type: it had needed a second tap. Scrolling the suggestions puts the keyboard away.
- Settings has "Lock Okiddo": it asks for the fingerprint, the face or the phone's own PIN when Okiddo opens and after 30 seconds away. Off until it is turned on.
- The "Syncing" note is gone: with internet, changes are sent quietly. When the connection to the server is stuck for 5 seconds the app connects again instead of waiting up to a minute, and logs what was slow. "See screen" says "Still sending…" while the ask has not left the parent's phone. Without internet the note "Saved. It reaches … when you're back online" stays; it had not always noticed that the internet was gone, and on a child's page it no longer lies over the time left.
- Home and a child's page say whether the child's phone is online and when it was last used, or when it was last seen. "Last used" needs this version of Okiddo Kids on the child's phone; until then the line only says "Online" or "Offline". Okiddo Kids tells the child that a parent can see it.
- Neither app uses the phone's advertising ID any more; the analytics library had added it. There are no adverts in either app.
- The map on Home can be moved and zoomed; a round button brings the children back. A child's page has the map at its top, behind the name, the place and since when.
- "Every screenshot" is a row on a child's page, under Places, Bedtime and This week.
- Family: a child with several devices opens on the same page as a child with one (picture, name, date of birth, parents), with every device listed on it.
- The "?" tour goes from step to step at once: its card stays on the screen, and a step that is not on the page is passed over without a wait.
- Okiddo Kids: "Message home" sends one of five ready messages, and "I need help" rings the parents' phones and shows where the child is. Without internet they say so and can be pressed again.
- Every parent page follows the recorded prototype more closely: Rules, Bedtime and School, Apps and an app's page, Map and History, Family, the guide, Settings and getting in.
- Time left counts extra time while it runs, on Home, on a child's page and on Okiddo Kids; time given without being asked now shows on Okiddo Kids too. Giving time from Home can be undone.
- The face or "Name and picture" on a child's page opens their page in Family, and Back returns.
- Sign-in: the keyboard's own key goes to the next field and then signs in; the clock is white on the blue pages.
- Changing the language brings you back to Settings.
- Fixed: History could fill the phone's memory and stay on "Loading map..." when a child had been in one spot all day. The names under the map's round buttons can be tapped.
- Okiddo Kids: "All my rules" and "Make my own rule" are redrawn. A closed page for Bedtime, School or a quiet time says when apps open again.
- Two-step code: when the sixth number lands the tiles lift and circle the mark while the code is checked; a right code pulls them in, a wrong one sends them back to shake and drop their numbers.
- Menu: press, slide to a page and let go. Close apps can be undone for 10 seconds, and so can Rules changes where going back takes no protection away. A place row opens that day on the map at that minute. On the map the pin itself can be dragged along the day. A child with no limits gets "Set up in one minute". Hours play "Show me how" once. Places can be Family or Sport. A notification stays quiet while its card shows in Okiddo, except a call for help.
- Okiddo Kids: a notice for a yes or time given, for minutes taken back, and when a parent closes the apps or opens them again; a note for a new picture; plainer words in "Make my own rule" and "All my rules"; the menu opens on press.
- "Stop ringing" on the ringing sheet stops the device and closes its ring screen; the sheet says when the child stopped it. The card that slides down also comes for a message home, a call for help, a place reached or left and a new protection notice. On Home a pin pulses while the child is moving, and a dropped action glides into the card.
- Okiddo Kids: when a parent says yes while a closed page is up, the page says "+30 min, Chrome is open again" for a moment before it opens the app; closed pages and tiles have the design's small motions; "Supervised by" shows each parent with a picture beside the email.
- Hold a quick action on Home and drop it on a child: the same sheet opens, already on that child. A card slides down when an ask or a closed-app try arrives while Okiddo is open; tap it to answer.
- The Inbox's "Earlier" is one list for the whole family. On the map, tap the day's title to pick another day, and drag the child's face along the day. A pin pulses only while the child is moving.
- Code boxes pop, breathe, shake on a wrong code and turn green on a right one; the pairing code is typed in boxes. The mark on sign-in blinks and sways. "Whose device is this?" is a page. The tour and guide describe the new ask page.
- An ask opens on its own page: the child, the app, minutes up and down in fives, "Not now" and "Give 20 min", with Undo. The Inbox lists every child's waiting asks together; "Clear the list" clears at once with Undo.
- After Ring the sheet stays as "Ringing Emma's phone" and can send a message too. A new app opens four one-tap answers. A second child gets the "connected" page and a joined device its own page. On the map a numbered stop jumps the day to it, the day is picked from a short sheet, and deleting a place offers Undo.
- Allow and No on a Home notice answer there, with Undo for 10 seconds; a child's page shows that child's waiting asks. Give time opens on the child who is asking. "Close apps" says who and for how long.
- Rules say when a change is saved or did not go through, with Undo after a Bedtime or School change. Reopening a closed app brings back its screenshots. Find opens the first result on Enter and goes straight to Bedtime and School; Menu "History" opens the day replay; a saved place on the map opens when tapped.
- Okiddo Kids: "Sent to your parents", "Ask cancelled", or that an ask did not go through; a time-up app on My apps opens the ask for more time.
- Motion from the design: pages slide in over the one before, titles rise letter by letter, fields shake on a mistake, the sign-in button turns into a spinner, code tiles flip, the menu and its tiles spring, the day's bars grow, and a new screenshot "prints" in. All of it stays off when the phone's animations are off.
- "See screen" now opens the picture by itself when it arrives, with a note at the foot of the page while the device is asked.
- Notes such as "Emma has 15 more minutes of Chrome" are Okiddo's own bar above the Menu button, not the phone's grey one. Ring and "Locate now" say that they asked.
- Fixed: Okiddo closed when signing in to an account with two-step sign-in, as soon as the code page opened.
- Okiddo Kids: a home-screen card "This phone is supervised", "What's new" in Settings, and the asking parent's face on approval prompts. The small-window cover offers "Open full screen" and "Go to home screen"; a set-hours page says "Ask to open it now".
- Okiddo Kids Home shows the day Home during an hour a parent gave, and at a rest time each app says why it is closed.
- Fixed: Save, Share and Delete were off the bottom of the screenshot viewer; a new ask could open hidden above the top of the Inbox; a parent's location refresh could be answered with an old rough position and show nothing; "Supervised by" could stay on "Checking...".
- A tablet is called a tablet everywhere; Bedtime and School save as you touch and ask before turning off; "Close apps" for both children can open both again; a date of birth can be cleared.

- Okiddo Kids: a quiet time you set has its own page; after "Not now" you can ask again in an hour; closed pages say the hours an app is open and the time you used.
- A child's character and colour are the same in both apps (after the next server update), and a parent can set a child's date of birth.
- At bedtime a parent can open the apps for one more hour; "- 15 min" takes time back from an app that was given extra (after the next server update).
- A device's page says whether Okiddo Kids starts with the phone, and a tablet is shown as a tablet.
- Rules can be set for every child at once: pick "Both" or "Everyone"; a setting that differs between children says so.
- Ten characters to choose from, and "Match a photo" picks the closest one on the phone. Parents are drawn as characters; a child's age shows beside their name.
- An app's Hours are set on half-hour bars or with From and To wheels.
- A child with two devices has a chip for each; today's places have a colour per place; the Inbox shows alerts with "How to fix".
- Okiddo Kids: "My colour", evenings in a row at bedtime, and the child's own face after a ring.
- Find anything can do things: "Give 15 more minutes", "Close all apps now", "Ring the phone" and "See the screen now" open for the child you pick.
- A child's page shows today's places with "Replay".
- Quick setup lists what a child gets when copying a sibling's rules; "Show me how" on Bedtime and School plays a finger over the hours.
- Arabic: commas, plurals, times and the Okiddo Kids time left read correctly.
- Every screen's controls and alignment now follow the Okiddo prototype: confirmations open as sheets from the bottom, Rules switches save at once (turning a protection off asks first), the two-step code and the Okiddo Kids PIN are typed on a keypad, Places and the day's history are full pages, and the Menu button no longer covers the last control on a page.
- Okiddo Kids: Home's app tiles open the app or ask for it, bedtime offers "Ask to stay up 15 minutes", and Me has a text size control.
- Every screen of the Okiddo prototype was compared with both apps and the differences fixed: buttons, switches, fields, rows and headers use the design's sizes and colours; Home, Give time, a child's page, Apps, Map, Inbox, Rules, Family, Settings and sign-in follow its layout. Bedtime and School are pages of their own with hour bars coloured by time of day. Okiddo Kids' Home, My time, My apps, Me, pairing and closed screens follow the design; a closed screen shows the closed app's icon.
- Okiddo Kids: the Menu, My apps and Setup no longer keep the old language after it is changed.
- Bedtime and school hours are drawn as four rows of bars from 6 AM; tap a bar or pull an end. If a child's saved times can't be opened on this phone yet, the editor says so and saves nothing, so the real times are never replaced.
- After connecting a child, "Set the first rules" opens Quick setup.
- Alerts and error messages that came from the server in English are now said in the app's language (after the next server update).
- Okiddo Kids: changing the language also changes the font and the notification channel names at once.
- Bedtime and school times can be set by pulling across a row of bars, one for each half hour; the exact times are under Custom. Changing Weekend also moves a school time that is switched off, and a school time never set takes the new school days when it is switched on.
- Okiddo Kids: Setup is a page of its own with a Done button, opened from Me and from Home's "Finish setup" card; an unfinished step shows in red at the top of Me. The covers over closed apps read right to left in Arabic. In both apps, notification channel names follow the language.
- Arabic now has its own typeface, Noto Sans Arabic, in the same weights as the rest of the app (Android 10 and newer). A child's own rules, the picture-check levels and the end of the "a picture closed this app" message are in Arabic too.
- Map: a place can be deleted from its edit sheet, which also shows a small still map; the day sheet has the date in its button row and the child's face on the strip. Find anything lists an app once for each device that has it. On an app's page, No floating player and Private browsing are switches.
- More of the Okiddo design, second pass (on `okiddo-closed-screens`, not released): one app's page has a slider for the time a day, and Times, Check pictures and Screenshots fold open in place instead of opening a dialog. The bedtime and school editor has From and Until with minus and plus, day chips and a button that says the result ("Rest from 9:00 PM to 7:00 AM"). Adding a place shows the types as tiles, and a place has Size, Icon and the two alerts in one sheet. A screenshot opens on a dark page with "1 of 4" and arrows. The Map's day sheet shows the day as a strip with the stops as blocks. Find anything also finds apps by name. Changing Weekend in Settings offers to move school times already saved.
- Okiddo Kids: setup is one list that says how many steps are left, with a light and a Turn on button for each and a Why for the ones that are on. No step was added, dropped or changed. Settings has a Language choice (Auto, English, العربية).
- Arabic, third pass: Okiddo Kids' closed screens, My rules, Make my own rule and install blocking are in Arabic. Counted words take the right Arabic form (one, two, a few, many), and short times, AM/PM, km and the theme names follow the language. The words inside the guide's pictures are translated.
- More of the Okiddo design (on `okiddo-closed-screens`, not released): the Menu has "Find anything", a search over the things parents do; the Inbox groups today into Morning, Afternoon and Evening; Family lists the parents; Settings has Text size (Normal, Large) and Weekend (Auto, Fri and Sat, Sat and Sun), which sets the days of a new school time; the Map has one rail with Style and Places, a card saying where the child is with Find, and larger pins and place labels. The dog animations are gone: empty pages show a plain icon.
- I need help now opens that child's Map when a parent taps the alert, and Okiddo Kids sends a fresh location straight after the call for help (still switched off with Message home until the server side is deployed).
- Arabic, second pass: the App guide and the tour are in Arabic, day names and AM/PM follow the language, about 230 more sentences moved out of the code, and the Okiddo Kids setup cards are translated.
- Redesign, part 1 (on the `okiddo-redesign` branch, not released): Watch Dog and the shared parts take the new look: Figtree type, a cool white and navy palette with a blue main button, rounder cards and buttons, the new line icons, and a colour for each child. Shield's blocking, rules and install screens are untouched.
- Redesign, part 2: Watch Dog opens on a new Home that shows every child at once. A still map with each child's face (children at one place share a pin), a card for each child with where they are and their screen time today (one wide card, two tall, three slim, four or more two to a row), the first ask waiting with No and Allow, or the first protection that is off, and Ring and Locate for the whole family. The bottom bar is replaced by one Menu button: Home, Apps, Inbox, Map, Family and Settings, with a row to choose the child when there are several. A child's own page opens from their card.
- Redesign, part 3 (in progress): Home now follows the prototype closely: each child is shown as a character (or their photo), cards say the time left today, and Home has See screen beside Ring and a Today list. A child's page opens with a cover in their colour (name, where they are, whether the phone is online) over a sheet with the time left today, the apps that time is spread over, Ring, See screen, Phone, and tiles for Places, Bedtime and This week; everything the page had before follows underneath. Back returns Home, the pill beside it switches child, and a tap on the picture picks one of eight characters (kept on the parent's phone only). Apps opens with a row to pick the child, today's total with a bar sliced by app, and a switch on every app that blocks or opens it (with Undo); each row says what its rule is doing and the time left. An app's page opens with a cover in the child's colour that says the rule in words and today's use. Give time and Close apps are not there yet: they need changes to watched files. The Inbox (was Notifications) is titled by what waits ("2 things need you", "All caught up"), has the same row to pick the child, filters over its history (All, Asks, Blocked apps, Arrivals), and keeps the Menu pill. The Map has the row to pick the child too, and the child's pin is their face (photo or character) on their colour. With Apps, Inbox and Map each picking the child themselves, the Menu no longer has its own child picker. A new Rules page (in the Menu) gathers a child's bedtime, school time and protection in one place; the same cards stay on the child's page for now. Fixed on the way: Home's Today list would have crashed on Android 11 and older. The walk-through follows the new Home, child page and Rules. Bedtime and protection are on Rules only. The Map shows every child and the Inbox shows asks waiting for the others. Family has a card for each child and a page for one child. Settings and the App guide have the new look, and the guide describes the new screens. Signing in has the new blue look and mark. Widgets use the new colours and show each child's character; the asks widget is titled "Asks". Shield's Home is rebuilt the same way: the child's character on their colour under a greeting, how long they can still play today (a dash until today's numbers load, and the focus time's name instead of a number while one is on), Ask for more time, and four of their apps with the time left on each. The child can pick their own character (kept on their phone; a photo a parent set still shows instead). Shield's bottom bar is replaced by a Menu button for Home, My time, My apps and Me, and those pages use the new colours. Nothing about what Shield blocks or reports changed. An app's page now has one Open switch, with a With screenshots switch under it while the app is open, and the daily limit as chips on the page (15m to 3h, No limit, or Other for any time); the three-way Allowed / Supervised / Blocked choice and the Daily limit box are gone, and what is saved is the same. Home's Today also lists apps a child tried to open while they were blocked. Both apps now say Closed where they said Blocked, and With screenshots where they said Supervised, in lists, rule sentences, asks, notifications, widgets and the guides. Blocking installs from outside the Play Store keeps its wording. Watch Dog is now called Okiddo, with a new icon (a white smile on blue); its package name, sign-in and data are unchanged. Shield is now called Okiddo Kids, with its own lighter-blue icon; the name changes in both apps' text and in the server's notifications (those change once the functions are deployed). Its package name, pairing and data are unchanged, and its Settings lock reads the app's name from the phone, so it follows the new name. Home has two new quick actions. Give time adds 15, 30 or 60 minutes of one app for today without being asked (only apps that have a time a day). Close apps closes every app on a child's phone for 30 minutes, an hour, two hours or until morning, and can open them again; calls and the home screen keep working and the child can still ask for an app. Close apps needs the new Okiddo Kids on the child's phone, and Give time needs the new database rule deployed. Okiddo Kids' closed screens now show "Still open for you": up to four apps the child can open instead, each with its time left.
- One child with several devices is one child everywhere. Home's card shows the time left on each of two devices (or the least, on a small card), and a protection that is off on any device shows there with the device named. Give time asks "On which device?" with All first, Ring and See screen let you choose the device, and Close apps covers every device and says so. The device pills above the Menu are gone: the child's page, Apps and the Map have a switch at the top with each device's name and the time left on it. Family shows one card per child; a child with several devices lists them with online state and battery, and "Add another device". The "Whose device is this?" and "Do both belong to Leo?" sheets replace the old dialogs. The app no longer says time adds up across devices: each device counts its own.
- Rows of faces, apps and Family cards are always full, long names such as Abdulrahman are no longer cut, Give time and Close apps have "Choose more than one", and Give time has Everyone.
- The launcher icons are the chosen ones: blue with a grown-up and a child for Okiddo, orange with one blue head for Okiddo Kids.
- Message home and I need help, built but not switched on yet. On Okiddo Kids the child picks one of five ready messages, or taps I need help; parents get it at once, the Inbox keeps it, and a call for help rings like a phone call. There is no free text. The two tiles appear once the new server rule and function are live.
- Arabic. The words of both apps now live in `strings.xml` with an Arabic copy, Settings has a Language choice (Auto, English, العربية), and pages run right to left in Arabic. The App guide, the tour and Okiddo Kids' closed screens are still English. The Arabic has not been read by a native speaker.
- The inner pages have the new look: a plain back arrow with the title in the middle, blue pages for adding a child, checking the connection and the paywall, labelled fields with Show, and the Okiddo mark in the guide where the lighthouse was. On Okiddo Kids: "Who is this phone for?", "Let a parent scan this", full-page questions when a parent wants to connect, and a blue ring page.
- Quick setup on Rules for a child with no rules yet: four answers picked by age (bedtime, a time a day for video and game apps, ask before new apps, school), or the same rules as a brother or sister. It only adds rules; it never removes or loosens one.
- Redesign, part 4 (in progress): closer to the prototype screen by screen. Switches are green when on, the chosen chip is navy, cards have no outline, section headings are written as sentences, the Apps list is one card with a Sort button, Rules shows the day as a strip, the Menu has Settings as a small button, Ring offers four ready-made messages, and a child's page has Close apps and "+ 15 min" / "+ 30 min" for the picked app.
- Fixed "Syncing…" staying up for a long time, during which a screenshot request or any other change didn't go out. Watch Dog fetched watched-app screenshots through the phone's local database, which stored every shot again and at times read all of them before answering, holding up everything else. It now asks the server directly: a light list of what is new, then each shot on its own, checked every 3 seconds while the screen is open.
- The sync message is a small light chip instead of a dark pill with a static "no connection" cloud. While sending, two arcs chase each other round, the dots after "Syncing" rise and fall in turn and a soft band of colour crosses the chip; when it is sent a green tick draws itself and the outline turns green. "Synced" shows for a shorter time, and everything stands still when the phone asks for reduced motion. Diagnostics record how long each change took to send.
- Shield no longer names the wrong app when an install is stopped. Its check of Android's install screen could run just after that screen closed and read app names from whatever was then in front (the home screen's icons), so updating one app could show "Doha Bank is off for now". It now reads names only from the install screen itself.
- Fixed the Apps tab sometimes taking 13 seconds to a minute to show rules, limits and screen time. Fetching watched-app screenshots used a query that changed after every new shot, which made the phone's local database read every stored screenshot while everything else waited behind it. The query is now fixed, and the fetch starts after the tab has its own data.
- Both apps ship a startup profile: a list of the code used at launch and on the main screens, so Android can compile it at install or update instead of on first use (`tools/profile/make_profiles.py` records it).
- Shield shows the child's picture too: the one a parent sets in Watch Dog appears on Shield's Home and Me screens, and goes back to the initial when it is deleted.
- Opening a screen feels like moving to it again: Settings, Notifications, Manage children and an app's rule slide in and slide back out; tabs cross-fade.
- Light mode polish: warning orange and blocked red are darker for clearer text, and switched-off tiles are easier to read.
- Dark mode polish: cards have a fine outline, buttons a deeper blue for clearer white text, and switched-off tiles, "Off" chips and Shield's screen-time ring are easier to see.
- A child can have a profile picture: choose it in Manage children (⋮ → Set picture), move and zoom it under a circle, and delete it again from the same menu (it is deleted from the server too). It shows on the Dashboard, the map pin, the home-screen widgets, the child switcher, the Apps header and requests, and is stored end-to-end encrypted, so the server only ever holds ciphertext.
- **The Dashboard says what the child is near.** Away from every saved place it used to say
  "Outside known areas"; it now names the nearest place or street the phone can find ("Near
  Lafayette Park", "Near 12 Ortega Avenue"), and falls back to "Outside known areas" when it
  can't. Stops in the Map's Today view are named the same way.
- **A better dark mode in both apps.** Near-black pages with lighter cards and no outlines; a
  stronger blue with white text for buttons, switches and selections; a deep navy sentence card
  on the app page; the warning card is an ordinary card with a red edge; the bottom bar is a
  raised grey.
- **Latitude and longitude on the Dashboard and the Map.** The child's exact position shows as
  a small pill ("37.77493, -122.41942"): on the Dashboard's map picture under the battery line,
  and on the Map tab's Live view beside the Places button. A tap opens the point in Google Maps;
  holding it copies the numbers.
- **Hours a child adds to an app in Shield now show on that app in Watch Dog.** "Block at set
  hours" and "Allow only at set hours" added on the phone used to show only in the Dashboard's
  "Added on the phone" list: the app's own page said "Any time", and approving the child's
  "remove the set hours" ask left them on. The app's page now shows them ("Hours added on the
  phone") with "Remove these hours"; approving the ask, from the page or the bell, removes them
  too; so does Remove rule. The app also counts under "Has limits".
- **Both apps follow the phone's light or dark setting** until you pick one in Settings (they
  used to start Light). An install that never chose a theme changes with the phone from now on.
- **Watch Dog's maps are dark while the app is dark**, whichever map style is chosen; the style
  applies as before in the light theme. "Auto" still goes dark at night.
- **An app's rule is a page of small tiles, not a long sheet.** Tapping an app in Watch Dog
  opens one screen: a sentence saying what the rule is, Allowed / Supervised / Blocked, and six
  tiles (Daily limit, Times, Check pictures, No floating player, Private browsing, Remove rule).
  Each tile shows its value and opens a small box or flips in one tap; the long explanations are
  behind "?". Changes save as you tap, with Undo. The page waits for the rules to load before it
  can be edited, so a rule can't be replaced by "Allowed" from a page opened too early.
- **A failed or slow read is never shown, or enforced, as "nothing set".** When a read of the
  rules, focus times, places, new apps to review, App installs or protection failed, both apps
  took it as an empty answer: Watch Dog showed everything off, and Shield stopped enforcing the
  parent's rules, focus times and place alerts until it restarted. The listener is now attached
  again (after 1 s, 2 s … up to 30 s) and the last real answer is kept meanwhile.
- **Watch Dog's Protection and Focus times sheets wait for the real settings.** Opened before
  the settings had been read they showed everything off, and Save wrote that over the real
  settings (turning uninstall protection, the settings lock or Bedtime and School off). They now
  show a loader until the settings are read, and the dashboard cards say "Checking…" not "Off".
- **Watch Dog no longer shows "nothing here" before it has looked.** The bell said "All quiet",
  Added on the phone said nothing had been added, and the Map said "Places (0)" until their
  lists arrived.
- **Adding a second child no longer shows the first-child "connected" screen.**
- **Shield no longer shows empty answers while loading.** Home and My time showed 0m, My apps
  said "No apps are blocked", the Rules screen showed everything off and Add a restriction said
  "Link a parent first" on a linked phone, until the data arrived (and for good after one failed
  read). They show a loading state and try again.
- **"Granted", "Blocked" and "Protection incomplete" are easier to read.** The green and red
  status colours are darker in light mode (contrast now at least 4.6:1; it was 3.5–4.4:1).
- **Watch Dog's Apps list opens at the top.** It opened in name order before the screen time
  arrived, then followed its old first row down when the most-used apps moved to the top, so it
  always showed "Not used" apps until scrolled up.
- **Shield tells the child when a parent changes the rules.** A notification says which app was
  blocked or unblocked, got a daily limit or had its rule changed or removed, when the focus
  times changed, and when a parent removed a restriction the child had added. Changes made
  while Shield wasn't running are told when it next reads the rules.
- **Watch Dog's dashboard opens on what it last showed.** After the app was closed it started
  on "Finding …" and "Loading …'s phone" until the key, the phone's copy and the server had all
  answered. It now keeps its last values on the phone (sealed with the phone's own key, cleared
  on sign-out), shows them at once with their age, and updates live.
- The dashboard no longer says "Outside known areas" before the saved places have loaded.
- **The Map opens on the child, not on the first saved place.** When the places loaded before
  the child's location, the map settled on the first place (Home) and stayed there with the
  child off screen. A place is now only shown until the location arrives.
- **Shield no longer asks for "All files access".** The install guard used it to hold back a
  blocked app's installer file in Downloads. That is replaced by rules that need no file access:
  a blocked app sideloaded while the guard is on stays closed, and the child and the parent are
  told when it is installed, not only when it is opened. This now also covers "only listed apps
  may be sideloaded": any other app sideloaded after that was switched on stays closed (apps
  already on the phone keep working). Before, that mode only watched Downloads. What changes for
  the worse: the installer file itself is no longer renamed, so a blocked app can be installed;
  it just can't be opened. Updates of blocked apps are still closed at Android's install screen.
  Watch Dog no longer shows or requests the "Install control (file access)" permission.
- **Ready for Play Store builds.** Both apps target Android 16 (API 36), the picture model's
  library supports 16 KB memory pages, CI also builds shrunk release bundles, and notifications
  are only posted when the user allows them.
- Tests: the install guard's new rules, and the picture-check test works again.
- **Server libraries updated.** The 17 reported vulnerabilities (all in libraries the server
  functions and the rules tests pull in) are fixed by pinning the patched versions.
- Server functions can require App Check (`ENFORCE_APP_CHECK=true`); off until the apps are on Play.
- **Delete account.** Watch Dog: Settings, Delete account (password, and 2FA code if on, then
  type DELETE). The account and everything kept for it are deleted; a child only that parent
  supervises is deleted too, and one with another parent stays with them. A supervised Shield
  phone can't delete itself.
- **"This phone is supervised".** Shield's lasting notification now says so, says what a parent
  can see, and opens Shield.
- **Shield says what it collects before asking.** Accessibility, usage access and location each
  show what is collected and why, with Agree or Not now, before Android's own screen opens.
  Location is no longer asked for automatically when setup is first shown.
- Draft privacy policy, terms and account-deletion pages in `docs/legal/` (not published).
- **Subscription (Play Store build only).** Watch Dog built for the Play Store asks for a
  subscription through Google Play; without one, a subscribe screen replaces the tabs (subscribe,
  restore, manage in Google Play, sign out, delete account). Shield is never affected: the rules
  already set keep applying. The APKs from GitHub have no subscription and never lock.
- Shield's manifest declares it a child-monitoring tool (`isMonitoringTool`), as Google Play asks.
- Tests: set hours added on the phone, the phone offline, updating from the last release, and
  one child with two phones sharing a rule.
  Draft Play listing and declaration answers in `docs/play/`.

## 0.1.409

- **A rule added on the phone and the parent's rule are one.** In Watch Dog, an app's screen now
  shows a restriction added on the phone in Shield (block, daily limit, supervise, floating
  player, picture check, private browsing) as that switch being on. Saving or removing the app's
  rule removes the phone's copies, so a switch the parent turns off is off on the phone. Set
  hours added on the phone stay in "Added on the phone". Only Watch Dog can remove; Shield still
  can only add.

## 0.1.408

- **Watch Dog is told when Shield changes.** Shield reports its version and the key it is signed
  with. Parents get an alert when Shield is updated (saying whether the update changes how
  restrictions are applied or removed), when it goes back to an older version, and when it is
  signed with a different key. These use the "Protection turned off" alert switch.
- **Releases say whether they touch restrictions.** Each build is compared with the last release;
  the release notes start with "does not change how restrictions work" or "CHANGES how
  restrictions are applied or removed" and the files that changed.
- **Signing moved to its own approval-gated step.** The apps are signed and published by a
  separate `release` job that can be set to wait for the supervisor's approval and a waiting
  period. Builds from other branches are never signed with the release key.
  `docs/supervisor-handover.md` has the steps to hand the repository, the key and the server to
  the supervisor.
- The build pins the Firebase tools to version 15 (version 16 needs Java 25).

## 0.1.401

- **Turn off private browsing, per app.** New switch "Close when the screen is hidden" in an app's
  rules (and "Turn off private browsing in an app" in Shield). A browser hides its screen for a
  private (incognito) tab, where pictures can't be checked or supervised; with this on, Shield
  closes the app when that happens and alerts the parents. Use it for browsers only: video and
  banking apps hide their screens too and would keep closing.
- **Check pictures reacts faster.** Shield now looks at the screen every half second (it was every
  1.5 seconds), and again straight away while the screen is moving. The first suspicious look puts a
  plain cover over the app at once; Shield then takes a second look and either closes the app or
  takes the cover off. A picture it is sure about closes the app on the first look. A screen that
  has not changed is not scored again, which saves battery on a still page.
- Each look does less work: it stops as soon as one part of the screen is over the limit, and the
  model uses up to four processor cores. Shield also reports how long its looks take on the phone
  (no app is named), so the check can be tuned with real numbers.

## 0.1.400

- **One row per restriction.** A restriction added twice on the phone for the same app (for
  example "Check pictures" at two levels) showed as two rows. Shield and Watch Dog now show one row
  with what applies: the stricter. Removing it in Watch Dog removes all of them.
- Shield no longer adds a restriction the phone already has, the same or stricter: it says
  "Already on".

## 0.1.399

- **Check pictures sees more.** Shield now looks at the middle of the screen as well as the top and
  bottom, and takes a closer look around anything doubtful, so a picture that fills only part of the
  screen is no longer missed.
- **Three levels.** Under "Check pictures" you now choose what closes the app: "Explicit only",
  "Suggestive too" (also people in revealing clothes) or "Strictest" (anything doubtful). The
  stricter levels close the app on ordinary pictures more often.
- **How long the app stays closed** after a picture is now a choice per app: 1, 5, 15, 30 or 60
  minutes. The block screen says how long is left.
- Both choices are also offered when the restriction is added in Shield.

## 0.1.398

### Added
- "No floating player", per app. In Watch Dog, open an app's rules and turn it on:
  the app keeps working full screen, and Shield closes the small video window it
  leaves over other apps (picture-in-picture). It can also be turned on from the
  child's phone, in Shield under "Add a restriction"; like the other restrictions
  added there, only a parent can remove it. Adding it from Shield needs the updated
  Firestore rules deployed (`firebase/firestore.rules`).

- "Check pictures", per app and off by default. While such an app is open, Shield
  looks at the screen about every 1.5 seconds with a model that runs on the phone
  (Marqo nsfw-image-detection-384, Apache 2.0) and, when it sees an explicit
  picture, closes the app for a minute and alerts the parents ("<child>: explicit
  picture in <app>"). The screenshots are scored and dropped: none is stored or
  sent. Needs Android 11. It can't see apps that hide their screen (Netflix,
  private tabs). Turn it on in an app's rules in Watch Dog, or on the child's phone
  under "Add a restriction". Shield's APK grows by about 50 MB (the model and its
  runtime).

## 0.1.397

### Fixed
- Going back to the Dashboard could load it from scratch ("Connecting…", "Finding
  <child>…"). Watch Dog read any hiccup in the profile listener, or the phone's cache
  not holding the profile yet, as "no profile", which threw away every tab and built
  them again. It now waits for the server's answer, and a Dashboard built again
  shows what it last had and updates live.
- "Syncing…" stayed up after a change had reached the server while other, later
  background writes were still going. Each change now has its own wait, covering it
  and what was queued before it.

### Added
- Diagnostics log when the app leaves its tabs (sign-out, profile setup) and when a
  Dashboard is built, with whether it had a remembered state.

## 0.1.395

### Fixed
- Watch Dog's "Syncing…" note showed on every switch in and out of the app. It
  counted the app's own housekeeping (uploading diagnostics when leaving the
  screen, deleting a viewed screenshot, refreshing keys and push tokens). It now
  shows only when a change you made (a rule, a ring, a reply) hasn't reached the
  server yet.
- The Apps tab sat on "Loading apps…" after Watch Dog was swiped away, waiting for
  the slowest of six things (usage, apps, rules, apps to review, protection,
  screenshots). The list now shows as soon as the apps arrive, and limits, blocked
  marks, review badges and usage fill in as they come.
- Watch Dog keeps the child's app list on the phone, sealed with this phone's own
  Keystore-protected key and deleted on sign-out, so after a cold start the Apps tab
  shows it at once and then updates.
- The app list is decrypted off the main thread, so it no longer stalls drawing.
- The Apps tab no longer shows "0m" and "Not used" before today's usage has loaded;
  it shows "–" until it arrives.

### Added
- Diagnostics: when each part of the Apps tab first answers, and whether the app
  list came from the phone's copy, Firebase's saved copy or the server, with its
  decrypt time.

## 0.1.393

### Fixed
- Watch Dog's home-screen widgets could show "No children linked yet" (with an
  empty map and "All caught up") for a parent with children. A background refresh
  that couldn't reach Firebase, or read the phone's empty saved copy before syncing,
  was taken as "no children" and saved over the widget. A refresh with no answer
  now keeps what the widgets showed, and a child's apps and asks are kept when they
  can't be read.
- The children list no longer reports a failed read as "no children" (which could
  also have shown "Add a child" to a parent with children); only the server can
  say a parent has none.

### Added
- Diagnostics for each widget refresh: children, located, apps, asks and time taken,
  or that it got no answer.

## 0.1.392

### Fixed
- Watch Dog on a slow connection: the Dashboard showed a made-up child called
  "Child", "Offline", "Location unknown", a "device looks offline" warning and 0m of
  screen time while the real data was still loading. It now shows the child's name,
  "Connecting…", "Finding <name>…" and a loading indicator until the data is in.
- Watch Dog: screens waited for each child's encryption keys from the server
  (with no time limit) before showing anything, so "Loading apps…" and the
  Dashboard could take 20+ seconds on a weak signal. Keys now load from the phone
  first (the server copy follows), at most once per child at a time; screens wait
  at most 3 s for them, and fill in as soon as they arrive. Server key reads give up
  after 15 s.
- Watch Dog: the children list waited for every child's keys, one after another,
  before the app got past "Loading your family…". It now shows at once.
- Watch Dog sent the child's phone a "share your key again" request (and logged a
  warning) whenever a screen read data before the keys had loaded, which happened
  on most launches. Keys that are only loading are now just loaded.
- The sync note's start-up grace counts from when the app comes on screen, not
  from when Android started it in the background.

### Added
- End-to-end tests on a slow connection (1.5 s added to every packet): the
  Dashboard never shows placeholder data while loading, the location and apps fill
  in within seconds, and opening the app writes nothing.

## 0.1.391

### Fixed
- Shield: if the connection to the server hiccuped, Shield could stop hearing
  Watch Dog's "Refresh"/locate requests until the phone restarted it. It now
  listens again on its own (after 5 s, backing off to 2 min).

### Added
- Shield's diagnostics now record each locate request (answered or skipped, and
  how old it was) and when a fresh fix comes back empty or fails.

## 0.1.390

### Fixed
- Watch Dog showed "Syncing…" for long stretches with nothing of yours to send. Most
  of it was the app's own background writes:
  - Diagnostics logs went up one write per screen change; while the app is open they
    now go together every few minutes, when you leave the app, or at once for errors.
  - The encryption key and the notification token were rewritten at every start;
    now only when they change, or once a day.
  - A one-time cleanup kept retrying a screen-time rewrite the server always refuses.
    It no longer tries.
- The sync note now waits up to 10 seconds after the app opens, while the
  connection starts up, before it says "Syncing…". Saves made offline still show
  at once.

## 0.1.389

### Fixed
- Watch Dog, dark mode: the "You've been signed out" banner and the map's "may be out
  of date" note had white text on a light red or amber (1.7–2.4:1). Their text is now
  navy where that reads better.

### Added
- A visual audit in the end-to-end suite: every main screen of both apps, in light
  mode, large text and dark mode, checked from screenshots for text contrast, the tab
  pill's position, lists cut off by the tab bar, and small tap targets.

## 0.1.388

### Fixed
- Watch Dog: the selected tab's pill touched the top of the bottom bar and sat far
  from its end. It's now centred, with the same gap on every side.

## 0.1.387

### Fixed
- Watch Dog: lists on the Dashboard and Apps were cut off in a hard line above the
  floating tab bar, with a band of background around it. Dashboard, Apps and Map now
  run behind the bar, and the last item still scrolls clear of it.
- Watch Dog dashboard: "Online" and the place name were hard to read over a light,
  busy map, especially with large text. The dark fade now grows with the text, and
  the text has a soft shadow.

## 0.1.386

### Changed
A UI/UX review of both apps (54 of 56 findings fixed):
- Dark mode uses navy surfaces throughout, with readable text on accent colours and
  selected segments lighter than their track.
- Large text: rows, tiles, tabs and buttons wrap or shrink instead of cutting words.
- Shield: after asking, the block screen shows a waiting status with Cancel; "Ask for
  more time" lets the child pick 15, 30 or 60 minutes and the app; Back returns to Home.
- Watch Dog dashboard: clearer location card, This week bars and Protection problems,
  each with what to do; the Phone screen shows each problem once.
- Bell: Clear all asks first; a block attempt and its ask show as one row.
- Apps: the rules sheet asks before discarding changes and only offers Save when
  something changed.
- Map: loading and offline notes; "Save as place" names the stop by its address.
- Widgets: previews load, the map widget shows the child's picture, and renaming a
  child updates them at once.
- Live guides skip steps whose control isn't on screen, so the step count has no gaps.
- Focus times: sensible default hours, a warning above 16 hours, and a prompt before
  discarding changes.

### Fixed
- App icons could show another app's icon after scrolling (both apps).

## 0.1.385

### Fixed
- After switching from Apps back to the Dashboard, the child's location could show as
  crossed out. A failed decryption dropped the cached keys before fetching new ones, and
  anything read in between couldn't be opened until the child's phone wrote it again.
  The keys now stay until the new ones arrive, and a location that can't be opened yet
  is retried instead of cleared.
- At Watch Dog start, encrypted data (location, places, app rules, screen time) could
  stay empty when the first key read failed; it now retries for a few seconds.

## 0.1.382

### Added
- Watch Dog: a live "Show me how" guide for each feature.
- Screenshots: asks before deleting one from the viewer.
- An end-to-end test suite that drives both apps on two phones (tools/e2e), with a
  local dashboard to run it and watch each step and both screens live.

### Changed
- Supervised screenshots load newest first, without the wait.
- Code quality: long files split up, detekt and lint fail on any finding (no baselines),
  screen tests without a phone, and CI runs unit, Cloud Functions and security-rules tests.

### Fixed
- A blocked app opened over the closing home screen could stay usable for up to
  20 seconds before Shield blocked it. It's now blocked as soon as the opening animation ends.
- A parent blocking an app the child is using now applies at once, not at the next check.
- Re-blocking an app within a minute of approving it didn't stick: the block screen
  took the old approval as new and kept closing. An approval now only counts if it's
  newer than the app's last rule change.
- When a short approved time ended, the block screen could close itself again because
  the approval was recent. An approval now only counts while its time lasts.
- Opening a locked Settings page again right after Shield closed it could stay up for
  about 2 seconds before Shield pressed Home. Each new visit is now closed at once.
- An app off during set hours showed "Time's up" instead of the hours message.
- The block screen could miss a parent's approval when the child's phone clock ran slightly ahead.
- Watch Dog no longer asks for the camera on launch when a parent already has children.
- The shared encryption key no longer overrides an older parent phone's key.
- The "Remove times" button had no width on some screens.

## 0.1.378

### Fixed
- A second screenshot taken within 10 seconds of the first got nothing and timed out
  ("Couldn't reach the device"). Requests now share a capture only when 3 seconds
  apart or less, and Watch Dog spaces its own quick repeats past that.

## 0.1.377

### Added
- Asks clear from the notification, the bell and the Requests widget together, wherever they're answered.
- One-tap Approve, "Not now" with Undo, and a bell history of answered asks and blocked apps.
- A Phone screen for battery, temperature, location health, tracking mode and permissions.
- Rename a child; per-child ask counts in the child switcher.
- "Allowed until" on apps approved for now; reports when a blocked app is updated from a computer.

### Changed
- Screen time is sent live (about once a minute) and counted the same way on every screen.
- Dashboard, Apps, Map, bell, widgets and Shield reworked after a UI/UX review (63 issues).
- Shield follows dark mode; plain, kind wording for children; "Focus times" in both apps.

### Fixed
- Blocked apps are covered the moment they're caught (no usable second before the block screen).
- Permissions a parent requests can be granted while "Lock Shield's settings" is on.
- Watch Dog reopens on the child last viewed; says when you've been signed out.
- Security rules: a parent's phones are visible only to family; diagnostics always expire.

## Unreleased / latest

### Added
- **Google-Maps-style category pills** on the Places map (Home, Mosque, School,
  Gym, Hospital, Restaurant, Shop, Park, Airport, Metro) — pick one, tap the map.
- **Nationality themes**: Qatar, India, Pakistan, Canada, Australia, Ireland,
  New Zealand (Settings → Appearance → Country themes).
- More place icons (mosque, airport, metro) and an **Edit** option for places.
- **Travel history**: Shield records places the child stays at for 5+ minutes;
  Watch Dog shows them as a timeline (via the live-location card's ⋯ menu).
- **Live child location** on Watch Dog — a Family-Link-style map card on the
  child's page plus a live marker on the full map.
- Loading indicators across the app (dashboard, child apps list, screen time,
  travel history).
- iOS-style three-dot overflow menus on the live-location card and saved places.
- **Ring the child's device**: a full-screen alarm over the lock screen with an
  optional message. The child stops it with the on-screen button, the **volume**
  keys, or the **power** button.
- Guided setup now **requests every permission it needs** (notifications,
  full-screen alarm, location) and asks on app start when something is missing.
- **About** section in both apps' Settings showing the installed version and an
  in-app release history.
- Confirmation dialogs before deleting a place or removing an app rule.
- Undo (with a snackbar) while drawing a geofence.

### Changed
- Redesigned the map's Pin/Area control as a modern iOS segmented control with
  a sliding thumb.
- Warmer, more colorful UI: tinted icon badges, online status dots, refreshed
  cards, consistent spacing.
- The schedule editor supports **multiple allowed-hours windows** per app.
- Ring now lives beside the live-location card, not inside the full map.

## 0.2 (earlier)
- Custom map markers and polygon geofence areas.
- Screen-time usage reports and a geofence activity feed.
- Modern map editor and UI polish pass.

## 0.1 (initial)
- QR-code pairing and family profiles (name, photo, DOB).
- App time limits, total daily limits, blocking and schedules.
- Location geofences with enter/leave alerts.
- Firebase backend (Auth + Firestore); dark/light themes and accent palettes.
