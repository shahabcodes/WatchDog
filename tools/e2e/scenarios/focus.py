"""Focus times (Bedtime / School): non-exempt apps blocked, essentials still work.

Exempt apps: S/enforcement/FocusExempt.kt (home launchers, keyboards, default
dialer, com.android.phone, system UI). Titles: S/enforcement/BlockText.kt.
"""
from __future__ import annotations

import re

from harness.apps import expect_blocked, expect_opens, target_app
from harness.runner import Context, test
from harness.seed import focus_window, seed_focus
from harness.uitree import Sel
from harness.waits import WaitTimeout, wait_until


def _default_dialer(ctx: Context) -> str | None:
    out = ctx.child.adb.shell("cmd role get-role-holders android.app.role.DIALER").strip()
    if not out or " " in out:
        out = ctx.child.adb.shell("telecom get-default-dialer").strip()
    return out if re.fullmatch(r"[\w.]+", out or "") else None


def _home_package(ctx: Context) -> str:
    out = ctx.child.adb.shell(
        "cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME")
    lines = [ln.strip() for ln in out.splitlines() if "/" in ln]
    return lines[-1].split("/")[0] if lines else ""


@test("bedtime_blocks_apps_keeps_essentials", needs=("child",))
def bedtime(ctx: Context) -> None:
    """Bedtime active: the target app is blocked; dialer and launcher still work."""
    pkg, _label = target_app(ctx)
    seed_focus(ctx, bedtime=focus_window(True), school=focus_window(False))
    expect_blocked(ctx, pkg, Sel(text="Bedtime. Time to wind down"))
    ctx.child.wait_for(Sel(text="Ask to stay up 15 minutes"))
    dialer = _default_dialer(ctx)
    if dialer and ctx.child.launcher_activity(dialer):
        expect_opens(ctx, dialer, timeout=20)
    else:
        ctx.note("no default dialer with a launcher entry on this image; dialer check skipped")
    home = _home_package(ctx)
    ctx.child.home()
    try:  # the launcher must stay in front, never covered by the block screen
        wait_until(lambda: ctx.child.top_component()[1].endswith("BlockActivity"), 4, 0.5)
        raise AssertionError("the home screen was covered by the block screen during Bedtime")
    except WaitTimeout:
        pass
    if home:
        assert ctx.child.top_component()[0] == home, f"expected launcher {home} on top, got {ctx.child.top_component()}"


@test("school_time_blocks_apps", needs=("child",))
def school(ctx: Context) -> None:
    """School time active: the target app shows the School block screen."""
    pkg, _label = target_app(ctx)
    seed_focus(ctx, bedtime=focus_window(False), school=focus_window(True))
    expect_blocked(ctx, pkg, Sel(text="School time. Stay focused"))
    ctx.child.wait_for(Sel(text="Ask to use this app"))


@test("focus_allowlisted_app_opens", needs=("child",))
def allowlisted(ctx: Context) -> None:
    """An app on Bedtime's allowed list keeps working while Bedtime is on."""
    pkg, _label = target_app(ctx)
    seed_focus(ctx, bedtime=focus_window(True, allowed=[pkg]), school=focus_window(False))
    expect_opens(ctx, pkg)
