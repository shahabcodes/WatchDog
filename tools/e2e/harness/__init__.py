"""Watch Dog / Shield end-to-end test harness (stdlib only).

Modules:
  config     - settings from CLI flags, environment and tools/e2e/.env
  adb        - thin, logged wrapper around adb for one serial
  uitree     - uiautomator dump parsing and node selectors (pure, unit-tested)
  device     - a phone: dump/find/wait/tap/type/launch/screenshot/crash checks
  firestore  - Firestore emulator REST client + typed-value conversion
  paths      - Firestore document paths, derived from the app code
  seed       - seeding helpers that register their own cleanup
  apps       - app-level navigation (Watch Dog and Shield screens)
  runner     - test registry, runner and markdown report
"""
