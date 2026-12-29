"""Updating both apps over an older version keeps the pairing and the rules.

Needs the older build's APKs: E2E_OLD_CHILD_APK and E2E_OLD_PARENT_APK (built for
the Firebase emulators, e.g. from a worktree of the last release). The new ones
default to this checkout's debug APKs (E2E_NEW_CHILD_APK / E2E_NEW_PARENT_APK).
"""
from __future__ import annotations

import os
from pathlib import Path

from harness.apps import expect_blocked, open_parent, select_child, target_app
from harness.config import CHILD_PACKAGE, PARENT_PACKAGE
from harness.runner import Context, test
from harness.seed import seed_rule
from harness.uitree import Sel

REPO = Path(__file__).resolve().parents[3]
# The block screen's title: "<app> is closed" on the current build, "<app> is off for now" on
# builds from before the redesign (the older build this test starts from may be either).
BLOCKED = Sel(text_regex=r" is (closed|off for now)$")


def _apk(env: str, default: Path | None = None) -> Path | None:
    value = os.environ.get(env)
    path = Path(value) if value else default
    return path if path and path.is_file() else None


def _install(dev, apk: Path, downgrade: bool = False) -> None:
    args = ["install", "-r"] + (["-d"] if downgrade else []) + [str(apk)]
    out = dev.adb.text(*args, timeout=240)
    assert "Success" in out, f"adb install {apk.name} failed: {out.strip()[:300]}"


@test("upgrade_keeps_pairing_and_rules")
def upgrade(ctx: Context) -> None:
    """Old Shield and Watch Dog, paired with a block rule -> both updated in place -> the
    app is still blocked without opening Shield, and Watch Dog still shows the child."""
    old_child, old_parent = _apk("E2E_OLD_CHILD_APK"), _apk("E2E_OLD_PARENT_APK")
    if not old_child or not old_parent:
        ctx.skip("set E2E_OLD_CHILD_APK and E2E_OLD_PARENT_APK to an older build's APKs")
    new_child = _apk("E2E_NEW_CHILD_APK", REPO / "child-app/build/outputs/apk/debug/child-app-debug.apk")
    new_parent = _apk("E2E_NEW_PARENT_APK", REPO / "parent-app/build/outputs/apk/debug/parent-app-debug.apk")
    assert new_child and new_parent, "build the current debug APKs first"
    child, parent = ctx.child, ctx.parent
    pkg, label = target_app(ctx)
    seed_rule(ctx, pkg, label, blocked=True)

    # Whatever happens, the phones end on the current build.
    ctx.cleanup("current Shield", lambda: child.adb.text("install", "-r", "-d", str(new_child), timeout=240))
    ctx.cleanup("current Watch Dog", lambda: parent.adb.text("install", "-r", "-d", str(new_parent), timeout=240))

    _install(child, old_child, downgrade=True)
    _install(parent, old_parent, downgrade=True)
    # TODO(redesign): on the older build this used open_shield() and select_child(), which walked the
    # bottom tabs. Those are gone, and the older build may have either the tabs or the Menu, so both
    # apps are only opened here; the helpers are used on the current build, after the update.
    child.launch(CHILD_PACKAGE)
    child.wait_top(CHILD_PACKAGE, timeout=30)
    child.home()
    expect_blocked(ctx, pkg, BLOCKED)
    child.home()
    parent.launch(PARENT_PACKAGE)
    parent.wait_top(PARENT_PACKAGE, timeout=30)

    _install(child, new_child)
    _install(parent, new_parent)

    # Shield isn't opened: its protection has to come back by itself after an update.
    services = child.adb.shell("settings get secure enabled_accessibility_services")
    assert CHILD_PACKAGE in services, f"Shield's accessibility service is off after the update: {services.strip()}"
    expect_blocked(ctx, pkg, BLOCKED, timeout=ctx.t(90))
    child.home()
    doc = ctx.fs.get(ctx.paths.doc) or {}
    assert doc.get("linkedParents"), "the child lost its parent in the update"
    open_parent(ctx, fresh=True)
    select_child(ctx, ctx.cfg.child_name)
    assert parent.top_component()[0] == PARENT_PACKAGE
