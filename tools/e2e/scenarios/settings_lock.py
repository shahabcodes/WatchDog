"""Settings lock: Shield's own Settings pages are closed quickly while locked.

S/enforcement/SettingsGuard.kt presses Home at once (and every 2 s) and shows
the "Shield settings are locked" cover; pages: S/enforcement/SettingsPages.kt.
Each test measures how long the page stays in front.
"""
from __future__ import annotations

import time

from harness.config import CHILD_PACKAGE
from harness.runner import Context, test
from harness.seed import seed_protection
from harness.waits import WaitTimeout, wait_until

MAX_BOUNCE_S = 1.5
SHIELD_SERVICE = f"{CHILD_PACKAGE}/{CHILD_PACKAGE}.enforcement.EnforcementService"

PAGES = {
    "app_info": f"-a android.settings.APPLICATION_DETAILS_SETTINGS -d package:{CHILD_PACKAGE}",
    "accessibility": "-a android.settings.ACCESSIBILITY_SETTINGS",
    "usage_access": "-a android.settings.USAGE_ACCESS_SETTINGS",
    # Shield's own accessibility toggle (the "turn off" page), API 31+.
    "turn_off": f"-a android.settings.ACCESSIBILITY_DETAILS_SETTINGS --es android.intent.extra.COMPONENT_NAME {SHIELD_SERVICE}",
}


def _is_settings(pkg: str) -> bool:
    # S/enforcement/ProtectionLocalStore.kt:108-114 - what counts as Settings.
    return any(k in pkg for k in ("settings", "permissioncontroller", "accessibility"))


def _time_in_front(ctx: Context, intent: str, window: float = 6.0) -> float | None:
    """Opens the page; seconds it stayed focused (0 if never seen), None if it never left."""
    dev = ctx.child
    dev.home()
    out = dev.start_intent(intent)
    if "Error" in out or "Exception" in out:
        ctx.skip(f"this Android version can't open the page ({intent}): {out.strip()[:200]}")
    first_seen: float | None = None
    deadline = time.monotonic() + window
    while time.monotonic() < deadline:
        pkg = dev.focused_package()
        now = time.monotonic()
        if _is_settings(pkg):
            first_seen = first_seen or now
        elif first_seen is not None and pkg:
            return now - first_seen
    return None if first_seen is not None else 0.0


def _check_page(ctx: Context, page: str) -> None:
    seed_protection(ctx, lockSettings=True)
    ctx.cleanup("leave settings", ctx.child.home)
    intent = PAGES[page]
    # Wait until the lock has synced to the phone (the page gets bounced at all) ...
    try:
        wait_until(lambda: _time_in_front(ctx, intent) is not None, ctx.t(40), 1.0, f"{page} to be closed by Shield")
    except WaitTimeout:
        raise AssertionError(f"Shield never closed the {page} page while Settings are locked "
                             f"(focus now: {ctx.child.focused_package()})") from None
    # ... then measure a clean attempt.
    took = _time_in_front(ctx, intent)
    assert took is not None, f"{page} stayed open on the second attempt"
    ctx.note(f"{page}: in front for {took:.2f}s (limit {MAX_BOUNCE_S}s, includes ~0.2s polling)")
    assert took <= MAX_BOUNCE_S, f"{page} stayed reachable for {took:.2f}s (> {MAX_BOUNCE_S}s)"


@test("settings_lock_app_info", needs=("child",))
def app_info(ctx: Context) -> None:
    """Shield's App info (Force stop / Uninstall) is closed within 1.5 s."""
    _check_page(ctx, "app_info")


@test("settings_lock_accessibility", needs=("child",))
def accessibility(ctx: Context) -> None:
    """The Accessibility settings list is closed within 1.5 s."""
    _check_page(ctx, "accessibility")


@test("settings_lock_usage_access", needs=("child",))
def usage_access(ctx: Context) -> None:
    """The Usage access list (shows Shield) is closed within 1.5 s."""
    _check_page(ctx, "usage_access")


@test("settings_lock_turn_off_page", needs=("child",))
def turn_off(ctx: Context) -> None:
    """Shield's accessibility on/off page is closed within 1.5 s."""
    _check_page(ctx, "turn_off")
