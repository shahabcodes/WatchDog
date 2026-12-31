# End-to-end tests: Watch Dog + Shield

An adb + uiautomator suite that drives both apps on emulators against the local
Firebase emulators. Python 3.11, standard library only.

The tests seed state straight into the Firestore emulator (rules, focus times,
grants, places) and check results there (requests, block attempts, child locks,
screenshot status, location). The UI is driven only where that is the point of the
test, so runs stay fast and steady.

The apps are called Okiddo (parent, package `com.shahaabapps.watchdog`) and Okiddo
Kids (child, package `com.shahaabapps.shield`); this file and some test names still
say Watch Dog and Shield.

## How the tests get around the apps

Neither app has bottom tabs any more. All navigation is in `harness/apps.py`:

- **Okiddo** opens on Home, with every child as a card. `open_parent` goes there.
  `open_child_page` / `select_child` tap a child's card, which opens that child's own
  page (what the Dashboard tab was). `parent_tab(ctx, "Apps")` taps the floating
  "Menu" pill, then the page's tile: Home, Apps, Rules, Inbox, Map or Family. Apps,
  Rules, Inbox and Map open for the child whose page was shown last, so tests call
  `select_child` first. `open_bell` opens the Inbox (it has no Back arrow: leave it
  with the phone's Back key); `open_parent_settings` uses Home's round button.
- **Okiddo Kids** has the same kind of "Menu" pill. `child_tab(ctx, "Me")` taps it,
  then the page: Home, My time, My apps or Me. `open_child_rules`,
  `open_add_restriction` and `open_child_setup` go on from Me.

Labels are the apps' string resources (`res/values/strings.xml` of parent-app,
child-app and core/ui). When a label changes, fix it there in the harness once, or
in the scenario that reads it.

## Test environment

| What | Where |
|---|---|
| Firebase emulators | auth 9099, firestore 8080, functions 5001, storage 9199 (`firebase.emulators.json`) |
| Parent phone | `emulator-5556`, Watch Dog, signed in as `HpGJRLrQ6qzpFh23dxmdeqaRHfvV` |
| Child phone | `emulator-5560`, Shield, child "Leo", uid `a5CpKKmrInQABmIr88kIqcAygVSz` |
| Second child (optional, unused today) | `emulator-5562`, "Emma", uid `JsLG31lKBSb02JG0cjOc4XKsgUlC` |

Apps built with `-PfirebaseEmulator=true` connect to the emulators at `10.0.2.2`, the
Android emulator's address for the host
(`core/firebase/src/main/kotlin/com/shahaabapps/core/firebase/FirebaseEmulators.kt`).

Every setting can be overridden with an environment variable or in
`tools/e2e/.env` (git-ignored). Copy `.env.example` to make one. CLI flags win.

## Prerequisites

1. Python 3.11 or newer. No pip packages are needed.
2. The Android SDK. adb is found through `$ADB`, then
   `%LOCALAPPDATA%/Android/Sdk/platform-tools/adb.exe`, then `PATH`.
3. Node + the Firebase CLI, with the functions dependencies installed (`cd functions && npm ci`).
4. Both phones set up once by hand:
   - Watch Dog is signed in.
   - Shield is paired, with its accessibility service and Usage access on.
   - Screen lock is None or Swipe.

## 1. Start the Firebase emulators

From the repo root:

```
firebase emulators:start --config firebase.emulators.json --project watch-dog-13d09
```

To check it is up, run this; it should print `{}` or a document:

```
curl -H "Authorization: Bearer owner" http://127.0.0.1:8080/v1/projects/watch-dog-13d09/databases/(default)/documents/children/a5CpKKmrInQABmIr88kIqcAygVSz
```

The `Bearer owner` token is the emulator's admin credential, so the suite's REST
calls bypass the security rules.

## 2. Build and install the debug apps

```
gradle :parent-app:assembleDebug :child-app:assembleDebug -PfirebaseEmulator=true
adb -s emulator-5556 install -r parent-app/build/outputs/apk/debug/parent-app-debug.apk
adb -s emulator-5560 install -r child-app/build/outputs/apk/debug/child-app-debug.apk
```

The floating-player test needs the small Floater test app on the child phone
(skipped without it); it has its own Gradle build:

```
cd tools/e2e/fixtures/floater && gradle assembleDebug
adb -s emulator-5560 install -r build/outputs/apk/debug/floater-debug.apk
```

The APK names may differ; check `*/build/outputs/apk/debug/`. The widget test reads
Watch Dog's files with `run-as`, so it needs a debug build.

## 3. Run

```
python tools/e2e/run.py                 # everything, in order
python tools/e2e/run.py --list          # list tests (no devices needed)
python tools/e2e/run.py -k smoke        # names containing "smoke"
python tools/e2e/run.py -k "settings_lock_*" --child emulator-5560
python tools/e2e/run.py --push          # also the FCM push tests (= E2E_PUSH=1)
python tools/e2e/selftest.py            # harness self-test, no devices
```

- **Pre-flight:** before running, the suite checks that Firestore is reachable,
  that each needed phone is online, and that each app is installed. If not, it
  exits with code 2.
- **Exit codes:** 0 when everything passed or was skipped, 1 when any test failed.
- **Output:** each run writes to `tools/e2e/out/<yyyymmdd-hhmmss>/`:
  - `report.md`: the summary table, failure details and measurements.
  - For every failed test and each phone it used:
    - `<test>__<role>.png`: screenshot
    - `<test>__<role>.xml`: UI dump
    - `<test>__<role>.logcat.txt`: logcat tail
  - `<test>__<role>.crash.txt`: written if the app crashed (from `logcat -b crash`). A crash fails the test.

**Cleanup:**
- Every test undoes what it seeded, even when it fails.
- A doc the test overwrote is restored byte-for-byte.
- A doc the test created, or that the apps created during the test, is deleted.
  This covers requests, child locks, events and watch shots.

**Things to know:**
- **Block attempts:** Shield records at most one block attempt per app per 10 minutes.
  `block_attempt_reaches_parent` remembers when it last ran (`out/.state.json`). If
  you re-run within 10 minutes, it is skipped with a clear reason.
- **Midnight:** schedules use windows that hold all day except 00:00–00:01. That
  works whatever the child's home time zone is, but avoid starting a run at midnight.
- **Shield is never force-stopped:** that would unbind its accessibility service.
  Watch Dog is restarted when a test needs a cold start.

## Dashboard

```
python tools/e2e/dashboard.py           # opens http://127.0.0.1:8765/ in the browser
python tools/e2e/dashboard.py --port 9000 --no-open
```

A local web page (it only listens on 127.0.0.1) to run the suite and watch it:

- **Tests:** tick tests or whole areas, then **Run selected**, **Run all**, or
  **Rerun failed** (the failures of the run on screen). The ticks are remembered.
  "FCM push tests" and "Ignore pre-flight" are `--push` and `--keep-going`.
- **Now:** the running test and every step as it happens: what each phone is asked
  to do (open, tap, wait for, scroll to, press Back) and each Firestore write.
- **Results:** each test's status and time. Click one for the failure, notes,
  screenshots, UI dumps and logcat.
- **Phones:** both screens, refreshed every 1.5 s (untick **Live** to pause).
- **Stop after this test** lets the current test finish and clean up. **Kill now**
  ends the run at once, so that test's cleanup doesn't run: check what it seeded.
- **History:** the run picker lists earlier runs; "Follow the latest run" shows the
  running one. Runs started with `run.py` from a terminal show up too.

Each run writes its events to `out/<run>/progress.jsonl` (run_start, test_start,
step, note, test_end, run_end); a `STOP` file in that folder ends the run after
the current test. Closing the dashboard doesn't stop a run it started.

## Visual audit

The other tests read each screen through the accessibility tree: the words, not
how they look. So a screen could pass with white text on a light map, a list cut
off above the tab bar, or an off-centre tab. `ui_audit_parent` and
`ui_audit_child` check the look. They open every main screen of each app three
times, in light mode, at 130% text and in dark mode, and run `harness/visual.py`
on a raw screenshot plus the layout:

**To do:** the two bar checks below look for the selected tab of a bottom bar. The
apps now have a floating "Menu" pill and no bar, so those two checks find nothing
to measure and don't run until they are rewritten for the pill.

| Check | Fails when | Warns when |
|---|---|---|
| Text contrast | under 3:1 against the pixels actually behind it | under 4.5:1 for body text (WCAG AA) |
| Tab pill | not centred in the bottom bar (more than 3 dp off), or an end tab further from the bar's end than from its top | |
| Floating bar | a list stops above the bar (a band cuts it off), or its last item can't scroll clear of the bar | |
| Tap targets | | a control under 40 dp (48 dp recommended) |
| Overlap | | text drawn over other text |

A screen with findings is saved as `ui_audit_*__<app>__<mode>__<screen>.png` in the
run folder, and each finding names the text, its bounds and the colours measured.
The display settings are put back afterwards. A new screen is one more
`run.screen(...)` line in `scenarios/ui_audit.py`; a new check goes in
`harness/visual.py`, with a drawn-image case in `selftest.py`.

What it still can't see: text cut off with "…" (the accessibility tree has the full
text), icons that are hard to see, and animation glitches. Look at the saved
screenshots for those.

## Slow network

`scenarios/real_world.py` runs Watch Dog on a slow connection, as on a weak mobile
signal. Everywhere else the Firebase emulators answer in milliseconds, so code that
waits on the server, or writes when it doesn't need to, never shows up. These tests
add 1.5 s to every packet the phone sends (`harness/network.py`, `tc netem` after
`adb root`, which Google APIs images allow; the emulator console's `network delay`
doesn't reach their Wi-Fi), and check:

- **slow_network_dashboard_and_apps_fill_in:** while it loads, Home never
  shows a made-up "Child" that's "Offline" with "Location unknown"; the location
  shows on the child's card within 8 s of Home opening; "Loading apps…" ends within 4 s.
- **parent_open_writes_nothing:** opening Okiddo and moving between its pages writes
  nothing: no re-share request to the child, no key or push-token rewrite, no
  note about a change waiting to be sent.

Without root the tests SKIP. The delay is removed in each test's cleanup.

## SKIPs by design

| Test | Why |
|---|---|
| `install_guard_blocks_update_in_installer` | Needs the system installer opened on a `content://` APK by a file manager with "Install unknown apps". `adb install` bypasses that UI. |
| `widget_on_home_screen_updates` | adb can't place an app widget, because binding one needs the launcher's UI. `widget_data_has_pending_ask` checks the widget data instead. |
| `verify_qr_scan_completes` | Scanning the child's QR needs the camera or the system photo picker. Both ends of the flow are checked separately. |
| `push_*` (without `E2E_PUSH=1`) | FCM delivery from the Functions emulator needs real credentials. |
| `install_guard_*` (without `E2E_APK`) | Needs a sideloadable APK and its package name. |
| `verify_phone_flow_starts` (verified phone) | The "Verify Leo's phone" banner only shows while the phone is unverified. |

## Layout

```
run.py              CLI runner
dashboard.py        local web dashboard (dashboard/index.html): run tests, live steps, phone screens
selftest.py         unit tests of the harness (sample dump, value conversion, runner, --list)
harness/
  config.py         settings (flags > env > .env > defaults)
  adb.py            adb wrapper for one serial
  uitree.py         uiautomator dump parsing + Sel selectors (pure)
  visual.py         visual audit: contrast, tab pill, floating bar, tap targets (pure)
  network.py        slow connection for a test (tc netem; needs adb root)
  device.py         Device: dump/find/wait_for/tap/type/launch/top activity/screenshot/crashes/notifications
  firestore.py      emulator REST client + typed-value conversion
  paths.py          Firestore paths, each citing the repository that defines it
  seed.py           seeding helpers that register their own cleanup
  apps.py           navigation in Watch Dog and Shield, block/open expectations
  runner.py         @test registry, Context, run loop, report
  waits.py          wait_until (no fixed sleeps)
  progress.py       live events for the dashboard (out/<run>/progress.jsonl)
scenarios/          the tests, one module per area, run in the order of scenarios/__init__.py
samples/            a saved uiautomator dump for selftest.py
```

## Adding a test

```python
# tools/e2e/scenarios/my_area.py
from harness.apps import expect_blocked, target_app
from harness.runner import Context, test
from harness.seed import seed_rule
from harness.uitree import Sel


@test("my_new_check", needs=("child",))
def my_new_check(ctx: Context) -> None:
    """One line: what the user-visible behaviour is."""
    pkg, label = target_app(ctx)
    seed_rule(ctx, pkg, label, blocked=True)          # restored automatically
    expect_blocked(ctx, pkg, Sel(text=f"{label} is off for now"))
```

Then list the module in `scenarios/__init__.py`.

- **Seeding:** seed through `harness.seed`. For anything else, register `ctx.cleanup(label, fn)`.
- **Screen texts:** take them from the Compose code, and cite the file in a comment.
- **Waiting:** use `dev.wait_for` / `wait_until`, never `time.sleep`.
- **Skipping:** when something can't be automated reliably, call `ctx.skip("precise reason")`. Don't write a flaky check.
- **Firestore:** new paths go in `harness/paths.py`, with the source file that defines them.
