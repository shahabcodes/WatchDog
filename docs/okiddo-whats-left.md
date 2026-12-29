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
