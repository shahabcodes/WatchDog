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

## Left to build

- [ ] Arabic, the rest
  - [ ] The App guide and the tour (about 700 texts) are still English only
  - [ ] Okiddo Kids: the closed screens, the setup list, "My rules" and install blocking are in watched folders and were not touched; they stay English
  - [ ] Text put together from pieces is still English in places: "Both are out", "15m left", "0 saved", "Emma's phone"
  - [ ] Push texts written on the server (older app versions) and the changelog are English
  - [ ] No Arabic font is bundled: the phone's own Arabic font is used. The handoff's font is a web font with no licence file, so it was not added
  - [ ] Counted words ("3 devices", "2 screenshots") use one form; Arabic needs several
  - [ ] Okiddo Kids has no language choice of its own: it follows the phone's language
- [ ] Okiddo Kids setup list in the prototype's shape ("1 left to turn on", Why and Fix): it lives in a watched folder
- [ ] The screenshot viewer, bedtime editor, history sheet and place editors got the new sheet colours and shapes only, not a new layout
- [ ] The old dog animations (Inbox empty state, loading paw) are still there
- [ ] I need help opens Okiddo on Home (the map with every child), not straight on that child
- [ ] After I need help, the child's phone does not send a fresh location at once; parents see the last one
- [ ] Map: header text, one tool rail with Style, the bottom sheet, larger markers and place labels
- [ ] Inbox: history grouped by morning and afternoon
- [ ] Settings: Text size and Weekend do not exist yet
- [ ] Menu: "Find anything"
- [ ] Family: a Parents section
- [ ] One app's page: the time slider and fold-out rows (the page must still fit one small screen)

## Left to check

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
