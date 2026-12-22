"""App-level navigation for Watch Dog (parent) and Shield (child).

On-screen texts are the Compose string literals; sources are cited relative to
parent-app/.../watchdog/ (W/) and child-app/.../shield/ (S/).
"""
from __future__ import annotations

import re

from .config import CHILD_PACKAGE, PARENT_PACKAGE
from .device import Device
from .runner import Context
from .uitree import Sel
from .waits import WaitTimeout, wait_until

# ---- Watch Dog -------------------------------------------------------------------

# W/ui/shell/ParentShell.kt:52-54 - the bottom bar has exactly these three tabs.
PARENT_TABS = ("Dashboard", "Map", "Apps")
# W/feature/overview/HomeHero.kt:236,252-256 - icon buttons in the Dashboard hero.
SETTINGS_BUTTON = Sel(desc="Settings")
BELL_BUTTON = Sel(desc_regex=r"^Notifications")
# W/feature/overview/QuickActions.kt:50-53 - quick actions on the Dashboard.
DASHBOARD_MARKERS: list[str | Sel] = [Sel(text="Ring"), Sel(text="Locate")]


def dismiss_parent_dialogs(dev: Device) -> None:
    """Closes the start-up nag "Two-factor is off" (W/ui/shell/ShellDialogs.kt:59-63)."""
    if dev.exists(Sel(text="Two-factor is off")):
        dev.tap(Sel(text="Later"))


# Android's runtime permission prompt (camera, location, ...): a screen that asked
# and was left open (e.g. the QR scanner) asks again when the app comes back.
PERMISSION_PROMPT = Sel(text="Only this time")


def open_parent(ctx: Context, fresh: bool = False) -> Device:
    """Brings Watch Dog to the Dashboard tab (restarting it when [fresh])."""
    dev = ctx.parent
    if fresh:
        dev.force_stop(PARENT_PACKAGE)
    dev.launch(PARENT_PACKAGE)
    for _ in range(6):
        try:
            i, _node = dev.wait_any([Sel(any_text="Dashboard"), Sel(text="Two-factor is off"), PERMISSION_PROMPT,
                                     Sel(desc="Back")], timeout=30)
        except WaitTimeout:
            # A screen scrolled past its own Back arrow (Settings, left that way by an earlier test).
            dev.back()
            dev.launch(PARENT_PACKAGE)
            continue
        if i == 0:
            break
        if i == 1:
            dismiss_parent_dialogs(dev)
        elif i == 2:
            dev.tap(PERMISSION_PROMPT)
        else:
            dev.back()
    dev.tap(Sel(any_text="Dashboard"))
    return dev


def parent_tab(ctx: Context, tab: str) -> Device:
    """Opens one of [PARENT_TABS]."""
    dev = ctx.parent
    if not dev.exists(Sel(any_text=tab)):
        open_parent(ctx)
    dev.tap(Sel(any_text=tab))
    return dev


def open_bell(ctx: Context) -> Device:
    """Opens the Notifications screen for the current child (W/feature/alerts/AlertsScreen.kt:177)."""
    dev = open_parent(ctx)
    dev.tap(BELL_BUTTON)
    dev.wait_for(Sel(text="Notifications"))
    return dev


def open_parent_settings(ctx: Context) -> Device:
    """Opens Settings (W/feature/settings/SettingsScreen.kt:77)."""
    dev = open_parent(ctx)
    dev.tap(SETTINGS_BUTTON)
    dev.wait_for(Sel(text="Two-factor authentication"))
    return dev


def select_child(ctx: Context, name: str) -> None:
    """Switches Watch Dog to child [name] (W/feature/overview/HomeHero.kt:214 "Switch child").

    With a single child there is no switcher and nothing to do.
    """
    dev = open_parent(ctx)
    switch = dev.find(Sel(desc="Switch child"))
    if switch is None:
        return
    dev.tap(switch)
    try:
        dev.tap(Sel(text=name), timeout=8)
    except WaitTimeout:
        dev.back()
        raise
    dev.wait_for(Sel(any_text="Dashboard"))


# ---- Shield ----------------------------------------------------------------------

# S/feature/kid/KidShell.kt:53-56 - the kid shell's bottom tabs.
CHILD_TABS = ("Home", "My time", "My apps", "Me")


def open_shield(ctx: Context) -> Device:
    """Brings Shield to its Home tab. Never force-stops it (that kills enforcement)."""
    dev = ctx.child
    dev.launch(CHILD_PACKAGE)
    for _ in range(6):
        try:
            i, _node = dev.wait_any([Sel(text="My time"), Sel(desc="Back"), Sel(text="Done"), PERMISSION_PROMPT],
                                    timeout=10)
        except WaitTimeout:
            front = dev.focused_package()
            if front != CHILD_PACKAGE:
                # Shield isn't in front (the launch didn't take): open it again, not Back.
                ctx.note(f"Shield wasn't in front after opening it ({front or 'nothing focused'}); opening again")
                dev.launch(CHILD_PACKAGE)
            else:
                # A sub-screen scrolled past its top bar hides its Back button: use the system key.
                dev.back()
            continue
        if i == 0:
            break
        dev.tap(Sel(desc="Back") if i == 1 else Sel(text="Done") if i == 2 else PERMISSION_PROMPT)
    else:
        dev.wait_for(Sel(text="My time"))
    child_tab(ctx, "Home")
    return dev


def child_tab(ctx: Context, tab: str) -> Device:
    """Opens one of [CHILD_TABS] (the label is both a Text and an icon desc)."""
    dev = ctx.child
    dev.tap(Sel(any_text=tab))
    return dev


def open_child_rules(ctx: Context) -> Device:
    """Me -> "Rules from your parent" (S/feature/kid/KidMeTab.kt:123) -> Rules screen."""
    dev = open_shield(ctx)
    child_tab(ctx, "Me")
    dev.tap(dev.scroll_to(Sel(text="Rules from your parent")))
    dev.wait_for(Sel(text="Rules"))
    return dev


def open_add_restriction(ctx: Context) -> Device:
    """Rules -> "Add a restriction" (S/feature/rules/AddRestrictionScreen.kt:56,119)."""
    dev = open_child_rules(ctx)
    dev.tap(dev.scroll_to(Sel(text="Add a restriction")))
    dev.wait_for(Sel(text="Block an app"))
    return dev


# ---- target apps on the child phone --------------------------------------------------

# Launchable, non-exempt apps on stock Google-APIs emulator images (package, label).
# Clock is last: it keeps a small pop-up window open, so Shield covers it with an
# overlay (WindowGuard) instead of opening BlockActivity.
CANDIDATE_APPS = (
    ("com.google.android.calendar", "Calendar"),
    ("com.android.chrome", "Chrome"),
    ("com.google.android.youtube", "YouTube"),
    ("com.google.android.apps.maps", "Maps"),
    ("com.android.camera2", "Camera"),
    ("com.google.android.apps.photos", "Photos"),
    ("com.google.android.deskclock", "Clock"),
)


def pick_apps(ctx: Context, count: int = 2) -> list[tuple[str, str]]:
    """Installed candidate apps on the child, configured ones first (fails if none)."""
    chosen: list[tuple[str, str]] = []
    configured = [(ctx.cfg.target_app, ctx.cfg.target_label), (ctx.cfg.attempt_app, ctx.cfg.attempt_label)]
    for pkg, label in configured + list(CANDIDATE_APPS):
        if pkg and all(pkg != c[0] for c in chosen) and ctx.child.launcher_activity(pkg):
            chosen.append((pkg, label or pkg))
        if len(chosen) == count:
            return chosen
    if not chosen:
        ctx.skip("no launchable target app on the child; set E2E_TARGET_APP / E2E_TARGET_LABEL")
    return chosen


def target_app(ctx: Context) -> tuple[str, str]:
    """(package, label) of the app the blocking tests open."""
    return pick_apps(ctx, 1)[0]


BLOCK_ACTIVITY = "BlockActivity"  # S/enforcement/BlockActivity.kt


def shield_cover_shown(dev: Device) -> bool:
    """Whether Shield has a cover over most of the screen.

    With more than one app window on screen (a pop-up, split screen, or an app's
    own small pop-up window), Shield covers a blocked app with an accessibility
    overlay instead of BlockActivity (S/enforcement/WindowGuard.kt ``scan``).
    uiautomator can't read another app's overlay, so it's found in the window list.
    """
    width, height = dev.screen_size()
    out = dev.adb.shell("dumpsys window windows")
    for block in re.split(r"\n\s*Window #\d+ ", out):
        header = block.split("\n", 1)[0]
        if f"u0 {CHILD_PACKAGE}}}" not in header or "ty=ACCESSIBILITY_OVERLAY" not in block:
            continue
        if "mViewVisibility=0x0" not in block:
            continue
        size = re.search(r"\((\d+)x(\d+)\)", block)
        if size and int(size.group(1)) * int(size.group(2)) >= width * height // 2:
            return True
    return False


def expect_blocked(ctx: Context, package: str, text: str | Sel, timeout: float = 45) -> None:
    """Opens [package] until Shield blocks it (rules take a moment to sync).

    Shield shows BlockActivity with [text], or (when the app has more than one
    window) a cover over it; the cover's text can't be read, so that is noted.
    """
    dev = ctx.child
    covered = False

    def attempt() -> bool:
        nonlocal covered
        dev.launch(package)
        try:
            dev.wait_for(text, timeout=6)
            return True
        except WaitTimeout:
            if dev.top_component()[0] == package and shield_cover_shown(dev):
                covered = True
                return True
            dev.home()
            return False
    wait_until(attempt, ctx.t(timeout), 0.5, lambda: f"block screen with {text}\n{dev.describe_screen()}")
    if covered:
        ctx.note(f"{package} was covered by Shield's overlay (it has more than one window), not BlockActivity")
        return
    pkg, act = dev.top_component()
    assert pkg == CHILD_PACKAGE and act.endswith(BLOCK_ACTIVITY), f"expected Shield's BlockActivity on top, got {pkg}/{act}"


def expect_opens(ctx: Context, package: str, hold: float = 4.0, timeout: float = 45) -> None:
    """Opens [package] until it is in front and stays there for [hold] seconds unblocked."""
    dev = ctx.child

    def stays_open() -> bool:
        dev.home()
        dev.launch(package)
        try:
            dev.wait_top(package, timeout=8)
        except WaitTimeout:
            return False
        try:  # the block screen or a cover hides a blocked app within a second
            wait_until(lambda: dev.top_component()[0] != package or shield_cover_shown(dev), hold, 0.4)
            return False
        except WaitTimeout:
            return True
    wait_until(stays_open, ctx.t(timeout), 0.5, lambda: f"{package} to open unblocked (top: {dev.top_component()})")
