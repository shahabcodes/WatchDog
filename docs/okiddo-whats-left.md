# Okiddo redesign: what is done and what is left

Kept up to date as the work goes on. Branches: `okiddo-redesign` (looks only) and
`okiddo-closed-screens` (on top of it; holds every change to a watched file).
Nothing is merged to `main`, deployed or released.

## Done

- [x] Theme, type, icons and shared parts
- [x] Home with every child, the Menu, the child's page, Apps and one app's page
- [x] Rules, Inbox, Map (looks), Family, Settings, sign-in, guide, widgets
- [x] Okiddo Kids: home, my time, my apps, me, setup, and the closed screens
- [x] Give time and Close apps (Home and the child's page)
- [x] The names Okiddo and Okiddo Kids, and the chosen launcher icons
- [x] One child with several devices (Part 1)
- [x] Full rows, long names, "Choose more than one", Everyone on Give time (Part 3)
- [x] Quick setup for a new child: by age, or the same as a brother or sister (Part 4a)
- [x] Part 4b, inner pages in the new look: the page header, places list, Phone, Protection sheet, app installs title, Screenshots, change password, delete account, two-factor, paywall, add child, connected, verify, profile, guide pictures (the lighthouse is gone)
- [x] Part 4b, Okiddo Kids: "Who is this phone for?", pairing ("Let a parent scan this"), the three "can a parent…" questions as full blue pages, the ring page, loading and error pages, setup row buttons
- [x] Part 4c, Arabic: about 1,440 texts moved to `strings.xml` in both apps and the shared parts, `values-ar` for all of them, a Language choice in Settings (Auto, English, العربية), right-to-left with Back and Next turned round. `app_name` is the same in every language
- [x] Part 4d, Message home and I need help: built in both apps, the server rule and the push function written and tested locally. The two tiles stay hidden on the child's phone until the rule and function are deployed (see "Needs a yes")

- [x] "What's left", first pass: Inbox by morning, afternoon and evening; the dog animations replaced by plain icons and a spinner; "Find anything" in the Menu; a Parents section on Family; Text size and Weekend in Settings; I need help opens that child's Map and asks the child's phone for a fresh location; the Map's tool rail with Style, the "where" card, larger pins and place labels
- [x] Arabic, second pass: about 230 more texts moved out of the code (sentences are whole, not glued from pieces), day names and AM/PM follow the language, the App guide and the tour are in Arabic (`res/raw/guide_ar.json`, 551 texts), and the Okiddo Kids setup cards are in Arabic (watched folder, words only)
- [x] "What's left", second pass: one app's page has a time-a-day slider and fold-out rows (Times, Check pictures, Screenshots open in place); the bedtime and school editor, the place editors, the screenshot viewer and the Map's day sheet are rebuilt in the prototype's layout; Find anything also finds apps by name; changing Weekend offers to move school times already saved; Okiddo Kids has a Language choice and its setup is one list ("2 left to turn on", a light per step, Turn on, Why)
- [x] Arabic, third pass: Okiddo Kids' closed screens, "My rules", "Make my own rule" and install blocking (watched folders, words only); counted words take the right form ("جهازان", "3 أجهزة", "11 جهازاً"); short times ("15 د"), AM/PM, km and the System, Light, Dark labels follow the language; the words inside the guide's pictures are translated
- [x] "What's left", third pass: Noto Sans Arabic is bundled (licence in `docs/legal/fonts`) and stacked behind Figtree when the app is in Arabic; a child's own rules, picture-check levels and the end of the picture-block message are translated in both apps; the edit-place sheet has Delete beside Save and a still map on top; the day sheet has the date chip and the child's face on the strip; Find lists an app once per device; "No floating player" and "Private browsing" are switches
- [x] "What's left", fourth pass: Okiddo Kids' Setup is a page of its own with Done, opened from a row on Me and from Home's "Finish setup" card; the bedtime and school editor has the pull-the-bars hour picker ("Half hours"), with the exact times under "Custom"; Weekend also moves a switched-off school time when it was really saved, and a school time never set takes the new school days when switched on; notification channel names follow the language on phones that already have the app; Okiddo Kids' covers follow the chosen language's reading direction
- [x] "What's left", fifth pass: the Focus times editor does not open, and nothing saves, when a child's saved times cannot be opened on this phone (Quick setup, Weekend and merging phones hold back the same way); hour bars in the prototype's four rows from 6 AM, with tap and a time bubble; the connected page offers "Set the first rules" (Quick setup); pushes and errors written by the server can be said by the apps in their own language (the server adds ids beside its English words; not deployed); Okiddo Kids takes the Arabic font and channel names at once, and its Appearance labels and greeting comma are translated

## Sixth pass: every prototype screen compared

All 19 prototype sheets (about 183 screens) were compared with the app, one by one: against a screenshot from the test
phones where the screen could be reached, against the code where it could not (sign-in, pairing, families of other sizes,
two-step pages, which block screenshots). About 480 differences were fixed. The shared look (buttons, switches, fields,
list rows, page headers, headings, sheets) now uses the prototype's own values, so every screen inherits them.

Shown by the prototype but **not built** (the control is left out, as the rules say):

- Home and Give time: opening apps for one more hour at bedtime; the night look of Home in the light theme; "Every app
  with a time limit gets it" for several children; an age in Quick setup.
- A child's page: "- 15 min"; today's places ribbon with Replay; "15 minutes now" on an app's page; different times on
  different days; the half-hour bars on an app's own hours; "Do it now" tiles in Find anything.
- Map and Inbox: the child's status as the map's headline ("Leo is home"); Refresh beside Find; an Alerts chip in Inbox.
- Rules: switches that save from the Rules page itself; a "Both" chip; a Places row; the finger demo under the bars;
  the app grid inside Bedtime; time wheels in Custom; typing the PIN twice.
- Family and account: pictures of the parents; ten characters; match a photo; the in-app scan page for bringing rules
  back; battery per device row; the on-screen keypad in Settings' two-step pages; Widgets and What's new pages;
  a Subscription row.
- Getting in: Terms and Privacy as links; the parent's own picture before one is chosen.
- Okiddo Kids: the parent's face and name on the approval and ring pages (the phone only knows an email); "Quiet time"
  page; "Open ... full screen" on the small-window cover; "Enter the PIN" on the settings cover; PIN dots and keypad;
  the banner over an app with screenshots; stars; "My colour"; calling a parent; Text size; What's new.

Changed in how it behaves, not only how it looks (worth a look before release):

- Two-step code at sign-in has no Verify button: the sixth digit sends it. It uses an on-screen keypad and Paste.
- Sign-up is three steps over the same form; "Check your inbox" has an "Open email" button.
- Bedtime and School are pages of their own, opened from Rules; each protection row opens its own sheet.
- Remove child, separate phone, remove parent, sign out and reset password confirm in a bottom sheet, not a dialog.
- Okiddo Kids' closed screens are light in dark mode too (only Bedtime is dark), and show the closed app's own icon.
- Okiddo Kids' pairing QR is smaller (132 dp, was 200) and the code is drawn as two rows of four. Needs a real scan test.
- Okiddo Kids' Settings has "Take Okiddo Kids off this phone" while removal is locked; it opens the same grown-up PIN page.
- Okiddo Kids kept old words after a language change (Menu, My apps, Setup's Why, Supervised by): fixed.
  Still open: the "This phone is supervised" notification keeps the old language until the location service restarts.

The walk-through still names six tour targets that no longer exist on any screen (`rule.hours`, `menu.rename`,
`menu.parents`, `menu.restoreScan`, `menu.restoreGallery`, `home.settings`); those steps need new targets.

Not seen on a phone after the change: sign-in, sign-up and pairing screens (the test phones stay signed in and paired),
families of 1 and 3 to 6 children, two-step pages, Arabic on the restyled screens.

## Left to build

- [ ] The changelog is English
- [ ] On Android 9 the phone's own Arabic font is used (two typefaces cannot be stacked there)
- [ ] Hour bars: no spring animation, no keyboard arrows; in Arabic each row runs from the right (the prototype keeps it left to right)
- [ ] `tools/e2e`: three bottom-bar checks in the visual audit need a Menu version; `upgrade` and the `Refresh`/`Locate` steps are marked TODO

## Differs from the prototype on purpose

- A place saved without a name keeps the default name in the language the app had then (the name is stored, and the child's phone and alerts use it)
- The new-pin sheet has no still map: it is half height and the live map with the pin shows above it
- One app's page: the slider goes to 3 hours, as in the prototype; longer times are under "Other"

## Left to check

- [ ] Fourth pass, seen on the parent test phone: the edit-place sheet with its still map and Delete (a test place was made and deleted), and the hour bars (pulling the From end from 4 PM to 9 PM). Not seen: the Weekend question, the bars in Arabic or dark, anything on Okiddo Kids (the Setup page, covers' direction, channel names)

- [ ] Third pass, seen on the parent test phone in dark and Arabic: Home, one app's page with the two new switches, the bedtime editor, all in the bundled Arabic font. Not seen: the edit-place sheet with Delete and its still map, the day strip with a face (no trip in the test data), the screenshot viewer, Find with a two-device child

- [ ] Second pass, seen on the parent test phone: one app's page with the slider and Times folded open, the bedtime editor, Add a place and New place, Find finding Chrome for both children, and Home, Family, an app's page and Settings in Arabic. Not seen: the screenshot viewer, the day strip with a real trip (the test data has none), the Weekend question, the area editor, anything in dark
- [ ] Second pass on Okiddo Kids: nothing was run (no child test phone): the setup list, the Language choice, and every Arabic closed screen

- [ ] Quick setup on a phone running Okiddo Kids: that new apps really stay closed, and the time a day counts
- [ ] Quick setup is offered only on Rules; the "connected" screen after pairing does not open it yet (that screen is in Part 4b)
- [ ] Quick setup only knows a fixed list of video and game apps; other games get no time a day

- [ ] On a phone running Okiddo Kids: closed screens, Close apps, Give time, the settings lock after the rename (handoff section 10)
- [ ] Updating from the old Shield version without uninstalling
- [ ] Long names (Abdulrahman) and 5 and 6 children, on a phone
- [ ] One child alone with two devices, and a child with three devices, on a phone
- [ ] Give, Ring, See screen and Close with a device chosen, pressed on a phone
- [ ] Nothing in Part 4b, 4c or 4d was seen on a phone running Okiddo Kids: there is no child test phone. Pairing, the blue question pages, the ring page, the profile page and the two message tiles are untested there
- [ ] Message home end to end (child sends, push arrives, phone rings for help): only the server rule, the function's loading and the parent's Inbox were tested
- [ ] The second Arabic pass on a phone: only Home, Family, Find, the guide index, one chapter and the first tour step were looked at
- [ ] I need help opening the child's Map, and the fresh location after it: not run (no child test phone)
- [ ] The new Map tools, Find, Family and Settings chips in dark: Family, Find, Menu and Settings were looked at; the Map was not
- [ ] Arabic on every page: only Home, a child's page, the Menu and Settings were looked at. Two-factor cannot be captured
- [ ] Dark mode on the Part 4b pages (only Home, child page, Give time and Family were looked at in dark)
- [ ] Verify, Connected and the Paywall were restyled but not opened
- [ ] `tools/e2e`: the harness still expects the old tabs; `two_phones` has a new check that was not run
- [ ] A small phone with the largest text
- [ ] The on-device test suite

## Needs a yes before it happens

- [ ] Deploying the Firestore rule that lets a parent give time (Give time does nothing on the live server until then)
- [ ] Deploying the Firestore rule for `children/{id}/messages` and the function `notifyChildMessage`, then setting `LIVE = true` in `child-app/.../feature/message/MessageHome.kt` in the release that follows. Until then the child sees no Message home or I need help tile
- [ ] Pull requests, merging to `main`, and any release (the release also waits for the reviewer)
- [ ] A legal check of the name Okiddo (see handoff section 9)
- [ ] A native speaker reading the Arabic

## Seventh pass: controls and alignment taken from the prototype

After the sixth pass the instruction was to match every screen's controls and alignment to the prototype and not keep the older layout. Each area was gone through again with the prototype as the rule. The limits that stayed: the engine (blocking, location, encryption, Firebase, sign-in, package names) is unchanged, no button is shown for something that is not built, nothing is shown that is not true, and Okiddo Kids gains no way to weaken a restriction.

### What behaves differently now

- Confirmations and small dialogs open as sheets from the bottom, in both apps.
- Rules: the switches save at once. Turning off "Needs a PIN to remove" or "Lock the phone settings" asks first.
- Sign-in: "Forgot password?" is on the sign-in page; the two-step code is typed on a keypad.
- Adding a child: the scan page has two buttons and the code is typed on its own page; the connected page has two buttons.
- Family: a child's picture, two-step sign-in, "Bring rules back" and What's new are pages of their own.
- Map: Places, a new place and the day's history are full pages with a back arrow; children standing together are drawn side by side.
- Okiddo Kids Home: the app tiles open the app, or ask when it is closed; at bedtime the button asks to stay up 15 minutes; Me has a text size control.
- Okiddo Kids closed screens: new wording ("Ask to open it", "Sent to your parents"), the settings cover and the PIN page are redrawn. The PIN page now has dots and a keypad; the check, the limits and the lock-out are the same code as before.
- The Menu button no longer covers the last control on a page.

### In the prototype, not built


**Round two: pages about one child (parent app)**

- Hours: the app's form (from / to, days) stays under the row; the prototype's "Half hours | Custom" bars and per-day hours:
- "− 15 min", "Open the apps for one more hour" at bedtime: , no call exists Device chips: feature\kids
- Not changed this round. "Starting with the phone":

**Family and account (parent app), round two**

- parents as 3D characters (2: a parent has no picture); child ages (2: no age in the app).
- ten characters (2: the app has eight); the third preview "widget" (2: no widget-shaped avatar renderer to reuse).
- whole cell (2: nothing in the app matches a character to a photo).
- the "eyes closed" character (2: no such asset; the brand mark stands there).
- (3: a drawn sample of another app's screen with a made-up code).

**Getting in (parent app), round two: the prototype wins**

- "Sample: 000000 is a wrong code..." is the prototype's own hint.
- "They tapped Approve" (the app moves on by itself).

**Home, its sheets, the Menu and the shell: round two**

- "Open apps" during bedtime ("It is bedtime. They open for one more hour"): no call opens apps for an hour inside

**Round two — Okiddo Kids: the closed screens**

- stops it), ``.
- Second button "Ask to use it with screenshots" on a used-up limit (a condition in `secondAskFor`: forbidden).
- The prototype puts the not-now card in place of the ask buttons for an hour -> the app keeps the buttons under the
- No second button in the prototype -> the app offers "Ask to use it with screenshots" (which buttons exist).
- A page of its own (mint paper, headphones, "Quiet time", no ask). The app shows the Bedtime page: the reason is
- The full block page with "Open YouTube full screen" and "Go to home screen" (a new button on a cover: forbidden).
- "Enter the PIN" (a new button on a cover: forbidden).
- Overlays over a supervised app (new behaviour).
- The ringing parent's face (no sender in the ring) -> a bell.
- The child's own face -> a green tick (the picture is loaded outside the composable).
- Back arrow in the header (a new button).

**Okiddo Kids, everyday pages: round two**

- ``, `[still]` still different with the limit (1 engine, 2 no existing call, 3 truth, 4 restrictions stay visible, 5 not my file).
- r0c0 Phone home screen: "This phone is supervised" card on the launcher (limit 2: the launcher is not ours).
- the "evenings in a row" strip with stars (limit 2: no such data)
- "My colour" (limit 1: the colour is the parent app's)
- "What's new" (limit 3: the only change notes are written for parents); the version stays as a grey line

**Okiddo Kids, starting out: round two**

- The asking parent's own face in the circle: the phone only knows an e-mail. The "people" icon stays. Limit 3.
- Back arrow in the bar: nothing exists that takes the phone back to "Who is this phone for?" from here. Limit 2.

**Map and Inbox (parent app): round two**

- "On the way to football" (where the trip ends): limit 2, a trip has no destination until the stop exists.
- Alert rows ("USB debugging is on", "How to fix") and the "Alerts" chip: limit 1/5, the gaps are worked out in

**Rules (parent app), round two**

- [ ] "Both" chip and "Not the same for both" / "Leo 9 PM, Emma 8 PM".: every view model of Rules is bound to

### Seen on a phone afterwards

Dark mode and Arabic in both apps, the signed-out pages (Welcome, Sign in, forgot password, the three Create account steps), every closed-screen state and the settings cover were then looked at on the test phones, and the faults found were fixed.

Still not seen:

- The Okiddo Kids PIN page: its row shows only when Okiddo Kids is a device administrator, which the test phone is not.
- The two-step sign-in pages: the window is secure, so screenshots are black; only the words were read.
- Bring rules back and adding a device (they need a second phone).

On purpose: the Okiddo Kids closed screen is light paper whether the phone is light or dark, and night-blue only at bedtime, as in the prototype.

Still open:

- The e2e harness has had its labels updated but has not been run since.

### Built afterwards

- Find anything: "Do it now" tiles (Give 15 more minutes, Close all apps now, Ring the phone, See the screen now, Replay the day) open Home's own sheets for the chosen child. The Quick setup tile still opens the child's page; the child chips are hidden with one child.
- A child's page: "Today's places", the day's stays from 6 AM to 11 PM with "Replay". Stays are drawn in the child's colour, not one colour per place.
- Quick setup, "Same as <sibling>": the lines under "What <child> gets" say what is copied. "The same rules for new apps" is left out because the copy does not write them; a School line is added when school time is copied.
- Bedtime and School: "Show me how" plays a finger over the hour bars; nothing is changed.
- What's new shows older entries under the current names; the guide's pictures are drawn from the current controls; battery and temperature times follow the app's language; "Tell me when" is found under Rules; Back from "Draw an area" goes back one step.


### Round three, phase 1 (no supervised file changed)

Built and seen on the test phones:

- Family: ten characters and "Match a photo" (worked out on the phone, nothing uploaded), parents drawn as characters, the child's age beside their name when the child gave a birth date, the eyes-closed mark on password pages.
- Rules: "Both" / "Everyone" beside the children. A setting that differs says "Not the same for both"; a change is saved child by child with the existing saves, and turning a protection off asks once, naming every phone.
- One app's page: the prototype's Hours control (half-hour bars in four rows, "Half hours" / "Custom" with wheels under From and To). Words no longer run under the clock when the page is scrolled.
- A child's page: device chips, one colour per saved place in Today's places.
- Find's Quick setup tile opens Quick setup; replay says "On the way to ..."; the Inbox has alert rows with "How to fix" and an "Alerts" chip.
- Okiddo Kids: ten characters, "My colour", evenings in a row (shown when Bedtime is on), a back arrow on "Welcome back" before pairing, the child's own face on the ring page once they say they are okay.

Not seen on a phone: the Parents sheet's characters (the list does not load against the local server), the eyes-closed mark (secure window), place colours and Inbox alert rows with real data, a successful "Match a photo", the evenings strip.

Left as they are: Setup's "Why" buttons and order (they do something). "Supervised by" on Me stays at "Checking..." on the test phone.

### Round three, phase 2 (each needs a supervised file; one commit each)

- "- 15 min"; "Open the apps for one more hour" / "Open apps" at bedtime: server rules and the request call.
- "Starting with the phone" and phone / tablet kind: a new field reported by the child's phone.
- A parent choosing the child's character or editing the birth date; the picture shared between the two apps.
- The asking parent's face on pairing and ringing: no parent picture is stored.
- Okiddo Kids "What's new": needs notes written for children.
- The launcher card: the manifest.
- Closed-screen items in the enforcement folder, one by one, only those that weaken nothing.
- Not built until the supervisor approves it through the release approval: "Enter the PIN" on the locked-settings cover.

### Round three, phase 2: built so far

- "Starting with the phone" on a device's page, and phone / tablet on the device chips. The child's phone reports two more facts (will Android start Okiddo Kids after a restart; phone or tablet). Nothing enforced reads them. Seen on the test phone. Supervised files: `core/model/.../ChildLink.kt`, `core/firebase/.../child/ChildDeviceStatus.kt`, `ChildDocumentReader.kt`.
- "Open the apps for one more hour" at bedtime (Give time, Close apps, a child's page) and Home's "Open apps" when every child is closed. A parent may now create an already-approved "stay up" for at most 60 minutes; before, a parent could only answer one the child asked for. As with any approved "stay up", school time and quiet times starting inside that hour are lifted too; "Close apps" is not. The child's account cannot create it. Supervised file: `firebase/firestore.rules` (not deployed). Not seen on a phone.
- "- 15 min" on a child's page: takes 15 minutes off extra time an app has running. It can only shorten. No rules change was needed. It is not a minus on the day's allowance. Not seen on a phone.

Still different: the cards keep saying "Bedtime" during a given hour; the device kind is not yet used on Family's device row, Home's per-device icons or in phrases such as "Ring the tablet".

- Okiddo Kids closed screens (supervised folder `child-app/.../shield/enforcement`; words, looks and stricter only):
  - the Grown-up PIN page has a back arrow that does what Cancel does;
  - a quiet time the child set has its own page ("Quiet time", mint, headphones) with no ask button. Before, it showed the Bedtime page with "Ask to stay up";
  - after a parent's "Not now" the ask buttons are away for an hour, by trusted time ("You can ask again later.");
  - titles and words: "<App> is closed right now" with "Open 4 PM to 8 PM.", "<App> is new here", "<App> closed itself", "<App> stays closed", "You used your 1 h", "1 min ago." on the sent card.
  Not seen on a phone. The ask on the small-window cover is not held for the hour.
- One stored character and colour for a child, drawn by both apps, chosen by the parent (picture page) or the child (My picture); a parent can set a child's date of birth. Supervised files: `core/model/.../UserProfile.kt`, `core/firebase/.../child/*`, `firebase/firestore.rules` (a linked parent may change only profile.character, profile.colour and profile.dateOfBirthMillis; not deployed). The date of birth decides nothing: it is only shown. The "Date of birth" row was seen on the test phone; a shared pick was not.

Waiting for a decision or approval:

- "Enter the PIN" on the locked-settings cover: the supervisor's approval.
- "Open <app> full screen" on the small-window cover and the chip over an app with screenshots: new touchable parts on blocking covers.
- Which ask buttons each closed screen offers: what a yes to "with screenshots" opens for a used-up limit or set hours has to be decided first.
- "Ask for 15 more minutes" during a parent's Close apps: it changes which ask is sent.
- Okiddo Kids "What's new" (needs notes for children), the parent's face on pairing and ringing (no parent picture is stored), the launcher card (manifest), notices "Leo picked a new colour" (functions).

### Round three, phase 2: third batch

Built:

- Small-window and floating-video covers say the prototype's words and have two buttons: "Open <App> full screen" (the app is checked again first; a closed app does not open) and "Go to home screen". A new app that waits for a parent has one ask, not two. Supervised folder `child-app/.../shield/enforcement`.
- The home-screen card "This phone is supervised" for Okiddo Kids. Supervised file: the manifest (one receiver, not exported).
- Okiddo Kids: Settings has "What's new".
- The asking parent's character shows on the approval prompt in Okiddo Kids.
- Tablet words everywhere a device is named ("Ring the tablet", Family's device row, Home's device icons).
- The cards no longer say "Bedtime" during an hour a parent gave.
- A child's date of birth can be cleared.
- A Bedtime or School page saves each touch and closes with "Done"; turning Bedtime or School off asks first, on the page and on the Rules list (one child and "Both").
- Okiddo Kids Home during an hour a parent gave shows the day Home; at a rest time each app tile says "Bedtime", "School", "Closed" or "Quiet time".
- "Close apps" with "Both" chosen offers "Open the apps for both" when both are closed.
- The approval prompt fills the screen under the status bar.
- A set-hours closed page's button says "Ask to open it now"; the covers use the app's typeface. Supervised folder, words and looks only.

Seen on the test phones (light; some in dark and Arabic): bedtime hour, "- 15 min", Open / Close apps, Bedtime and School pages, picture page both ways, date of birth, "Starting with the phone", device chips, Family, Quick setup, Inbox, What's new, the home-screen card, every closed page, Quiet time, after "Not now", the small-window cover, the approval prompt.

Not seen: the Parents sheet (its server call hangs on the local emulator), "... ago" on the sent card, the "Both" Rules switch confirmation, the covers' typeface.

Held back, waiting for the supervisor's approval through the release approval:

- "Enter the PIN" on the locked-settings cover.
- The chip over an app with screenshots (it would sit inside every screenshot the parent gets). Written, then taken out.

Decided against, because they change what is enforced or who decides:

- "Ask for 15 more minutes" during a parent's Close apps; "with screenshots" asks on a used-up limit or set hours.
- Quick setup choosing rules from the stored date of birth (the child's phone can set it). The parent picks the age group.
- Skipping the small-window cover while Recents is open: the cover flashes full screen for a moment when Recents opens, and stays that way.

Not built:

- The ringing parent's face (a ring carries no sender); "picked a new colour" notices (server functions); the ask hold on the small-window cover; Inbox ask rows saying "on the tablet"; Home's Bedtime sheet still has Save; the family footer naming parents; plan and renewal details (no data); a minus on the day's allowance.
- Small: "Supervised by" on Me stays on "Checking�" when the call fails with nothing cached; both apps say "Good evening" between 12 and 1 AM; the remove row on a child's own rules page is cramped.

Server changes written and tested locally, not deployed: the two `firebase/firestore.rules` changes (a parent's approved stay-up of at most 60 minutes; a parent setting a child's character, colour and date of birth). Until they are deployed, "Open the apps for one more hour" and a parent's choice of picture or birth date fail on the live server.

### Round three, phase 2: phone tests afterwards

The phone tests (`tools/e2e`) were brought up to date with the new words and pages. They found four faults, all fixed:

- The screenshot viewer's Save, Share and Delete were drawn below the bottom of its window.
- The Inbox could open with a new ask's face and sentence above the top of the list, only its buttons showing.
- A parent's pull to refresh a child's location could be answered with the phone's old rough position, which Okiddo Kids then dropped, so nothing new showed. It now waits up to 30 seconds for a new position.
- "Supervised by" on Me could stay on "Checking..." when the check failed; it now says it couldn't check.

Last full run on the test phones: 53 passed, 2 failed, 13 skipped (skipped ones need a second phone, push messages, a subscription or a supplied picture).

Still failing, and why:

- `ui_audit_parent`, `ui_audit_child`: every finding is text under the fade behind the Menu button, or a chip cut off at the edge of a scrolling row, not faint text in the open. The audit cannot tell these apart yet.

Worth knowing:

- `settings_lock_app_info`, `settings_lock_usage_access` and `widget_data_has_pending_ask` pass on a freshly started emulator and missed their time limits on one that had been up for a day. The limits were not loosened. A run on a real phone would settle it.
- At large text, Home's "Close apps" and "See screen" labels run into each other, and a child's page shortens them to "Close" and "See".

## Eighth pass: motion and how taps behave

### Built

- A shared motion kit (`core/ui/.../OkMotion.kt`): rising lines, rising letters, shake on a mistake.
- Sign in, sign up, code entry, two-step setup and the opening page: the mark arrives, titles rise, fields shake, the button turns into a spinner, the envelope flies in, code tiles flip, keys sink, the QR card turns over, backup codes fall into place.
- Parent app: pages push in at full width over a dimmed page; the menu rises with a spring; day bars grow; switches fade; an app's icon bounces in; the first screenshot prints in; swipe an ask to answer it.
- Okiddo Kids: pages push and pop, the menu card rises, bars grow, buttons bounce on press.
- "See screen" opens the picture when it arrives.
- Okiddo's own note bar (`OkToast.kt`) in place of the phone's grey one, in the parent app.

Checked: style, lint, every unit test and both builds pass; the parent app was looked at on the test phone (See screen, a note, the menu). The kids-app motions were built and compiled but not looked at on a phone.

### Motion still missing

- Code entry: digits flying from the keys, tiles circling into a green tick on success, digits falling on a wrong code.
- The mark that blinks, looks along the email and nods; password dots dropping in; QR squares flying in.
- Ring: the ringing page with "Stop ringing" (stopping needs a new command to the device).
- Dragging an action onto a child; the time-left arc on a map pin; a pulse on a moving pin (no "moving" flag in the data).
- A banner at the top when something arrives while the app is open.
- Edge swipe back. Kids app: its own note bar.
- Kids closed-app page arriving, the "with screenshots" note, and press bounce on that page's buttons: these are supervised files and wait for their own commits.

### Taps that behave differently from the prototype (from two code comparisons)

Home, child page, Inbox, Map:

- Allow and No on a Home notice leave Home for the Inbox; the prototype answers in place with Undo.
- No Undo after give time, close apps or +15 min.
- "Open it for more" on an ask is a plain dialog with a clock dialog on top, not the answer page.
- A child's page cannot answer that child's ask.
- The Inbox is per child and its history rows do nothing when tapped.
- Home's Today rows all open the Inbox, not the day replay or the app's rule.
- Saved places and numbered stops on the map cannot be tapped; the face cannot be dragged through the day.
- Clearing the list and deleting a place ask first; the prototype does it and offers Undo.
- Give time does not open on the child who is asking; the Places tile says "N saved" and opens the live map.

Menu, Apps, Rules, Family:

- Bedtime, school, PIN, new apps and downloads save with no note, no Undo, and a failed save looks the same.
- Closing then reopening an app drops its screenshots setting.
- Menu "History" and the Rules "Places" row open the live map.
- A new app's "Look" opens the full rule page, not four one-tap answers.
- Find: Enter does nothing; several entries stop one level short; "New apps" opens the wrong page.
- Adding a second child or device ends on the camera page.
- A waiting parent removal shows only inside that child's Parents sheet, with no Cancel.

Okiddo Kids:

- Message home and I need help are off until the server side exists.
- A time-up or bedtime app on My apps has no ask button; open apps there open an info sheet.
- A yes that arrives while a closed-app page is up reopens the app silently.
- No notes after sending or cancelling an ask; a failed ask looks sent.
- Parents under Me are plain emails.

### Built after the comparisons

- Home: Allow and No answer in place, held 10 seconds so Undo is real; an install ask shows "Look"; Today rows about an app open its rule; Give time opens on the asking child; Close apps says who and how long.
- A child's page shows that child's waiting asks. The Inbox uses Okiddo's note bar, with a 10 second Undo for "Not now".
- Rules: a note after each save or failed save; Undo after Bedtime or School is switched off or its times change. Confirm dialogs are unchanged.
- Apps: reopening a closed app brings back its screenshots; Undo lasts 10 seconds; "Remove every rule" stays on the page.
- Find: Enter opens the first result; Bedtime, School time, New apps, Pop-ups, Time zone, Places and Downloaded files open the right place.
- Menu "History" opens the day replay; the Rules "Places" row opens the saved places; the Inbox tile counts every child; a saved place on the map opens when tapped; Refresh says it asked.
- Okiddo Kids: notes after an ask is sent, cancelled or fails; a time-up app on My apps opens the ask for more time.

Seen working on the test phones: No, Undo and Allow on Home; Find with Enter; Menu History; the kids notes. Not tried on a phone: the Rules notes and Undo, reopening an app with screenshots, tapping a saved place, the child-page ask cards.

Still open from the lists above: the ringing page, the full answer page for an ask, one Inbox for the whole family, tappable history rows, numbered stops and dragging on the map, Undo in place of the confirm for clearing the list and deleting a place, the four one-tap answers for a new app, the "connected" page for a second child or device, a waiting parent removal on Family, notes for "Rules for everyone", a day picker sheet, and the kids items other than notes and the My apps ask.

### Built in the second round

- The ask answer page (route `ask/{childId}/{requestId}`) in place of the dialog; rule-changing asks keep their confirm.
- One list of every child's waiting asks and alerts in the Inbox. "Earlier" is still one child at a time, with the child picker under that heading.
- History rows about an app open its rule. "Clear the list" clears at once and can be undone for 10 seconds.
- Ring: the sheet stays as "Ringing Leo's phone" with "Send a message too" and Done. No "Stop ringing": stopping is not built.
- New app: a page with four one-tap answers. No Undo there, because undoing "Keep closed" would leave the app open.
- "X is connected" for every new child; "Leo has two devices now" after joining a device; "Checking the code..." after a scan.
- Map: a numbered stop jumps the replay to it; a "Which day?" sheet; delete a place at once with Undo; "School saved".
- Rules for everyone says when a change is saved. The child page's Places tile opens the saved places.
- Family shows a waiting parent removal, without Cancel (the app has no way to cancel one).

Seen working on the test phone: the answer page (20 min given, Undo offered), the ringing sheet and "Message sent", the family Inbox list, Apps and Family opening. Not tried on a phone: the new-app page, the connected and joined pages, the stop tap and day sheet on the map, deleting a place, clearing the Inbox, the removal note.

Known gaps: turning the phone on the connected or joined page may return to the add page; the walk-through texts still describe the old ask dialog and a question before clearing; "Whose device is this?" is still a sheet.

Still open: "Stop ringing"; family-wide Earlier history; dragging the face along the day; the fancier code-entry motion and the living mark; a banner when something arrives while the app is open; dragging an action onto a child; the kids items (yes arriving on a closed-app page, parents under Me with pictures, Message home and I need help, the closed-page motions in supervised files).

### Built in the third round

- Inbox "Earlier" is one family list (no child picker); each row names the child. History moved to `InboxHistoryViewModel`.
- A banner slides down when an ask or a closed-app try arrives while the app is open (`ArrivalWatch`, `ShellBanners.kt`). Not for protection notices, arrivals at places or help messages.
- Map: the replay title opens "Which day?"; the face on the strip drags; the live pin pulses only when the child moved 50 m in the last 3 minutes (thresholds chosen here, not tried outdoors).
- Home: hold a quick action and drop it on a child; the usual sheet opens on that child (the design acts at once on drop; the app keeps the sheet and its confirms).
- Code boxes: pop, breathing edge, shake and red on wrong, green wave on right (holds the page about half a second). Pairing code typed in eight boxes. The sign-in mark blinks and sways.
- "Whose device is this?" is a page inside the add flow. "X has two devices now" survives rotation.
- Tour and guide words describe the ask page, Undo, and the family Inbox (English in Kotlin, Arabic in `res/raw/guide_ar.json`).

Seen working on the test phone: drag Ring onto Leo, family Earlier list, day sheet from the title, dragging the face, the arrival banner on the Apps page, sign out and sign in. Not tried on a phone: code box motion (the test account has no two-step sign-in), pairing boxes, "Whose device" page, rotation, the pulse while moving, tour words, Arabic.

Changed on the way: Delete after a wrong full code clears the whole code; the delete-account button is off while its code step shows an error.

Still open: "Stop ringing" (needs a new device command); dragging the pin on the map itself; pulse on the Home map; banner for protection notices; kids items (yes arriving on a closed-app page, parents under Me with pictures - needs a server change, Message home and I need help, closed-page motions in supervised files).

### Built in the fourth round

- "Stop ringing": no new device command was needed. The parent sets the ring inactive (`DeviceRepository.clearRing`, already allowed by the rules), the device stops, and its ring screen closes (`RingController.endedElsewhere`). The parent's own "stopped the ring" notice is dropped for 30 s (`OwnRingStops`).
- Banner kinds added: message home, asked for help (stays 12 s), place reached or left, new protection notice.
- Home map: a single child's pin pulses while moving (fixes seen while Home is open). The dragged chip glides back or into the card.
- Kids, ordinary files: "Supervised by" rows with the grown-up picture chosen from the account id; press bounce on tiles.
- Kids, supervised files (own commit): the closed page shows a parent's yes for 1.5 s before it opens the app exactly as before; entrance motion on the closed page. The check that decides is unchanged.

Seen working on the test phones: Stop ringing (ring screen opened and closed), "+30 min / Chrome is open again / They said yes" on a closed page after Allow. Not tried: the new banner kinds, the Home pulse, the chip landing, tile bounce, "Supervised by" pictures (the local functions server did not answer, the card stayed on "Checking").

Known: the other parent's push still says the child stopped the ring when a parent did (server text). The yes says "They said yes", not who. No "Call" under a parent on Me.

Still open: dragging the pin on the map itself; Message home and I need help are built but switched off in release builds (`MessageHome.LIVE`) until it is confirmed the messages rule is live; items held for approval (PIN on the settings cover, screenshots chip).

### Built in the fifth round (after an audit of every features.md row)

- Code tiles circle the mark while a two-step code is checked (`OkCodeRing.kt`); right code spirals in (page holds 1.1 s), wrong code flies back, shakes, drops its numbers.
- Map: the replay pin drags on the map (`PinDrag.kt`); a place row in the Inbox or Home's Today opens that day at that minute.
- Menu opens on press; slide and release opens a page (both apps).
- Undo: Close apps (both ways); Rules changes only where Undo cannot take protection away.
- A child with no limits: "Used today", "no time limits yet", "Set up in one minute". Hours demo plays once by itself; an app's hours has "Show me how". Place kinds Family and Sport.
- Old names in parent texts fixed (Setup, Secure code, Share the keys again, Family, Rules). The server's own English still says the old names.
- A push stays silent in the shade while its card shows in the app; help always rings. Help card says "At School" / "Near ..." when Home knows it.
- Kids, ordinary files: notification for a yes / time given / minutes taken back; note for a new picture; plain words (36 `kx_` strings); menu on press.
- Kids, supervised files (own commit): the rule-change notifier also tells "Apps are closed for now ... Calls still work" and "Screen time is back". Notices only.

Seen working on the test phones: menu press-slide-release (parent), Close apps + Undo, both kids notices for Close apps, "Emma sent a message" card, kids rule words, pairing boxes. Not seen: the circling tiles (the local sign-in emulator cannot enrol an authenticator app), pin drag on the map, place row to minute, Rules Undo, hours demo, yes / less-time notifications, new-picture note, silent push.

From the audit, not built:
- Needs a server change: "Leo snoozed the ringing"; a push when a child makes a rule of their own; "Send Leo a reminder" for USB debugging / clock / fake location (new request key); the other parent's "stopped the ring" wording; server texts with old page names.
- Needs a decision: telling the child when a parent takes a screenshot (today it is silent on purpose).
- Ordinary, still open: Undo after Give time; card for a newly installed app and for a child's own rule while the app is open; "You are signed out. This phone gets no alerts" on sign-in; Undo for deleting screenshots / a picture; Terms and Privacy links (no pages exist); "No signal for 6 min" on a leg; kids quiet-time names Homework and Reading (model change).

## Ninth pass: the whole prototype recorded (246 clips), the apps matched to it

### Built
- [x] Every parent area and the kids rules pages gone over against the recordings.
- [x] History's map no longer runs out of memory after a day in one spot (zoom is capped).
- [x] Solid buttons keep the same blue in dark; only edges and chosen pills are paler, as in the prototype.
- [x] Time left counts running extra time, on both phones, by the rule the child's phone blocks by.
- [x] Undo after giving time from Home; keyboard keys move on and sign in; white clock on blue pages.

### Seen on the test phones
- [x] Home, child page, Give time, Close apps, See screen, Family with a two-device child, Map, History, Places, Rules, Bedtime for both, Apps, Inbox, Settings, Guide, What's new, Widgets, sign-out and sign-in. Main pages in dark, Home and child page in Arabic.
- [x] An ask from the child's phone, answered on the parent's, and the time showing on both.
- [x] tools/e2e on both phones: blocking, limits, set hours, Bedtime, School, asks, settings lock, ring, the child's own rules. Skipped: two phones (needs a second child phone) and pushes.

### Decisions left open
- [ ] Extra time runs by the clock from when it is given: 15 more minutes while 15 are left adds nothing. Adding it on top changes the blocking engine (supervised).
- [x] Changing the language brings you back to Settings.
- [ ] Playback speed (about 100x, prototype 1200x) and a new place's size (150 m, prototype 120 m).
- [ ] Terms and Privacy links: only drafts exist.
- [ ] The edge-swipe Back that follows the finger.

### Not seen on a phone
- [ ] Two-step code pages (the local sign-in server cannot enrol an authenticator), Quick setup, the new-app card, the closed page's new "opens again" times.

### Message home and I need help are on
- [x] The server rule and notifyChildMessage are live (30 December 2026); the two tiles show in every build. Sending fails after 10 seconds without internet instead of waiting without end.
- [ ] The push that rings a real parent phone was not tried: the test phones get no pushes.

### Waiting for the supervisor before anything is built
- [ ] "Enter the PIN" on the locked-settings cover.
- [ ] The chip that says screenshots are on over a watched app, and telling the child when a parent takes one.
- [ ] Extra time added on top of the time left.

## Tenth pass: live maps, one Family page, a faster tour

- [x] Home: the map can be moved and zoomed, and a round button brings the children back. A child's page has the same map behind the name, place and "since"
- [x] "Every screenshot": a row on a child's page, under Places, Bedtime and This week
- [x] The "?" tour: most steps take under a tenth of a second; the card stays up between steps
- [x] Family: a child with several devices opens on the same page as a child with one; a device's own page holds what is done to that device
- [ ] Memory of the live map on a real phone: on the emulator it grows a little with each page change, mostly in the emulator's own graphics driver
- [ ] Waiting for the supervisor's yes: the PIN page, the screenshots label and notice, extra time stacked on time left
