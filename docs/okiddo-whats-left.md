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

## Left to build

- [ ] Part 4b: inner pages that still have the old layout
  - [ ] Map: places list and history
  - [ ] Phone, battery and temperature
  - [ ] Bedtime editor
  - [ ] Protection
  - [ ] App installs
  - [ ] Screenshot viewers
  - [ ] Change password, delete account, two-factor
  - [ ] Paywall
  - [ ] Add child, connected, verify
  - [ ] Guide pictures (the lighthouse)
  - [ ] Okiddo Kids: setup, pairing and ring screens
- [ ] Part 4c: Arabic (text to `strings.xml`, `values-ar`, right-to-left; `app_name` the same in every language)
- [ ] Part 4d: Message home and I need help
- [ ] Map: header text, one tool rail with Style, the bottom sheet, larger markers and place labels
- [ ] Inbox: history grouped by morning and afternoon
- [ ] Settings: Language, Text size and Weekend do not exist yet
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
- [ ] `tools/e2e`: the harness still expects the old tabs; `two_phones` has a new check that was not run
- [ ] A small phone with the largest text
- [ ] The on-device test suite

## Needs a yes before it happens

- [ ] Deploying the Firestore rule that lets a parent give time (Give time does nothing on the live server until then)
- [ ] Pull requests, merging to `main`, and any release (the release also waits for the reviewer)
- [ ] A legal check of the name Okiddo (see handoff section 9)
- [ ] A native speaker reading the Arabic
