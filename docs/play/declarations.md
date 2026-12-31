# Play Console declarations (draft answers)

**DRAFT. These are the forms Play asks for with this kind of app, with the answer I would give
for each. Check each against what the Console actually asks when you fill it in.**

## Both apps

- **Target audience:** 18 and over (the account holder is the parent). Not "designed for
  children". Okiddo Kids runs on a child's phone but is installed and configured by the parent.
- **Stalkerware policy:** Play allows monitoring apps only for parental (and enterprise) use,
  marketed as such, never hidden, with a lasting notification. Okiddo Kids: listed as parental
  control, launcher icon always visible, lasting "This phone is supervised" notification, and
  linking needs approval on the supervised phone. Play refuses any use between adults (a partner,
  for example) even when both agree, so no text, picture or video for Play may show or offer it. Okiddo Kids' manifest carries the
  `isMonitoringTool` flag (`child_monitoring`).
- **Account deletion:** in the app (Okiddo, Settings, Delete account) and by web link
  ([DELETE-ACCOUNT PAGE URL], from `docs/legal/delete-account.md`).
- **Privacy policy URL:** [PRIVACY POLICY URL], from `docs/legal/privacy-policy.md`. It must be a
  public web page (not a PDF, not limited to some countries), name the app or the company in the
  listing, and be linked inside both apps too.
- **Making the pages:** fill in `docs/legal/details.json`, then `python tools/legal/build.py`.
  The pages come out in `build/legal`; it refuses while a detail is missing.
- **Ads:** none. **Advertising ID:** not used (its permission is removed from both apps).

## Okiddo Kids: Accessibility service (permission declaration + video)

- **Core purpose:** parental control. The service sees which app or settings screen is in
  front so Okiddo Kids can close apps the parent blocked or that are over their limit, stop the
  screens that would switch Okiddo Kids off, and stop a blocked app being updated from a file.
- **Why no alternative:** Android gives no other way for an app to close another app at the
  moment it opens.
- **Data:** which blocked app was opened (sent encrypted to the parent). Typed text is never
  recorded.
- **Disclosure:** shown in the app before Android's Accessibility settings open, with Agree.
- **Stopping removal:** Play lets a parental-control app authorised by a parent stop itself being
  disabled or uninstalled. Say that this is what the settings lock and device admin are for.
- **Video needed:** a short screen recording showing the whole disclosure, agreeing, declining
  ("Not now"), turning the service on, and a blocked app being closed.

## Okiddo Kids: Background location (permission declaration + video)

- **Core feature:** the parent sees where the child's phone is and is alerted when it arrives
  at or leaves places they set (home, school). This has to work when Okiddo Kids is closed.
- **Disclosure:** shown before the permission is asked for, with the words "even when the app
  is closed or not in use".
- **Video needed:** the disclosure, granting "Allow all the time", and the location showing
  in Okiddo.

## Okiddo Kids: other sensitive permissions

- **Usage access (PACKAGE_USAGE_STATS):** screen time and daily limits.
- **Installed apps:** Okiddo Kids lists launchable apps through manifest `<queries>`, without the
  broad QUERY_ALL_PACKAGES permission, so the parent can pick apps to limit.
- **Device admin:** so Okiddo Kids can't be uninstalled without the parent. Must be disclosed in
  the listing and removable by the parent.
- **Foreground service (location):** for the background location above.
- **Display over other apps:** to cover a blocked app that keeps a small window open.
- **REQUEST_IGNORE_BATTERY_OPTIMIZATIONS:** parental control is an accepted use.
- **Full-screen intent:** the "ring the phone" feature shows a full-screen alarm.

## Data safety form

| Data | Collected | Shared | Purpose | Notes |
|---|---|---|---|---|
| Email address | Yes (Okiddo) | No | Account | |
| Name, photo | Optional | No | Account | The child's name is needed |
| Date of birth (other info) | Optional | No | App functionality | The child's, if a parent enters it |
| Other in-app messages | Yes (Okiddo Kids) | No | App functionality | Ready-made messages only |
| Precise location | Yes (Okiddo Kids) | No | App functionality | Background; sent to the linked parent |
| Installed apps | Yes (Okiddo Kids) | No | App functionality | |
| App activity (usage) | Yes (Okiddo Kids) | No | App functionality | |
| Photos (screen pictures) | Yes (Okiddo Kids) | No | App functionality | End-to-end encrypted |
| App interactions | Yes (both) | No | Analytics | Google Analytics for Firebase |
| Crash logs, diagnostics | Yes (both) | No | Analytics, fixing faults | |
| Device or other IDs | Yes (both) | No | Notifications (FCM token) | |

- Data is encrypted in transit: yes. Users can request deletion: yes.
- "Shared" is No because the linked parent is the same family account's user and Google
  (Firebase) acts as a service provider.

## Closed test before going public

A new personal developer account must run a closed test with at least 12 testers for 14 days
in a row before it can apply for production. Testers install both apps from the Play test
link. Plan for it: it is usually the longest wait.
