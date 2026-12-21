"""Pushes to Watch Dog and the data behind its home-screen widgets.

Pushes come from the Cloud Functions (functions/index.js) through FCM; the
Functions emulator can only deliver them with real credentials, so push tests
run only with E2E_PUSH=1. Notification texts: W/messaging/PushText.kt,
W/messaging/AskText.kt; widget data: W/widget/WidgetStore.kt (files/widgets/snapshot.json).
"""
from __future__ import annotations

import json
import time
from typing import Any

from harness.apps import expect_blocked, open_parent, pick_apps
from harness.config import PARENT_PACKAGE
from harness.runner import Context, test
from harness.seed import seed_ask, seed_rule
from harness.uitree import Sel
from harness.waits import wait_until

NO_PUSH = ("FCM delivery from the Firebase emulators needs real FCM credentials in the Functions "
           "emulator; set E2E_PUSH=1 once pushes reach the emulators")


@test("push_block_attempt_notification")
def push_block_attempt(ctx: Context) -> None:
    """A block attempt posts "<child> tried to open <app>" on the parent phone."""
    if not ctx.cfg.push:
        ctx.skip(NO_PUSH)
    apps = pick_apps(ctx, 3)
    if len(apps) < 3:
        ctx.skip("needs a third launchable app (block attempts are throttled per app for 10 min)")
    pkg, label = apps[2]
    key = f"attempt:{ctx.cfg.child_serial}:{pkg}"
    if time.time() - ctx.recall_all().get(key, 0) < 600:
        ctx.skip(f"{pkg} produced a block attempt < 10 min ago (Shield throttles per app)")
    seed_rule(ctx, pkg, label, blocked=True)
    expect_blocked(ctx, pkg, Sel(text=f"{label} is off for now"))
    ctx.remember(key, time.time())
    title = f"{ctx.cfg.child_name} tried to open {label}"
    wait_until(lambda: ctx.parent.has_notification(PARENT_PACKAGE, title), ctx.t(60), 2.0, f"notification {title!r}")


@test("push_ask_notification")
def push_ask(ctx: Context) -> None:
    """A new ask posts "<app> · <child>" with Approve / Not now on the parent phone."""
    if not ctx.cfg.push:
        ctx.skip(NO_PUSH)
    pkg, label = pick_apps(ctx, 1)[0]
    seed_ask(ctx, "UNLOCK_APP", pkg, label)
    title = f"{label} · {ctx.cfg.child_name}"
    wait_until(lambda: ctx.parent.has_notification(PARENT_PACKAGE, title), ctx.t(60), 2.0, f"notification {title!r}")


def _widget_snapshot(ctx: Context) -> dict[str, Any] | None:
    out = ctx.parent.adb.shell(f"run-as {PARENT_PACKAGE} cat files/widgets/snapshot.json")
    # run-as reports this on stderr, which shell() doesn't return: ask the package manager too.
    if ("not debuggable" in out or "Unknown package" in out
            or (not out.strip() and "DEBUGGABLE" not in ctx.parent.adb.shell(f"dumpsys package {PARENT_PACKAGE}"))):
        ctx.skip(f"can't read Watch Dog's files with run-as (needs a debug build): {out.strip()[:120]}")
    try:
        return json.loads(out)
    except ValueError:
        return None


@test("widget_data_has_pending_ask", needs=("parent",))
def widget_data(ctx: Context) -> None:
    """A pending ask reaches the widgets' snapshot (refreshed when Watch Dog starts)."""
    pkg, label = "com.example.e2e", "E2E App"
    doc_id = seed_ask(ctx, "UNLOCK_APP", pkg, label)
    open_parent(ctx, fresh=True)  # MainActivity.onCreate -> WidgetRefreshWorker.refreshNow

    def has_ask() -> bool:
        snap = _widget_snapshot(ctx) or {}
        return any(r.get("id") == doc_id for r in snap.get("requests", []))
    wait_until(has_ask, ctx.t(45), 2.0, f"request {doc_id} in files/widgets/snapshot.json")
    snap = _widget_snapshot(ctx) or {}
    assert snap.get("signedIn") is True, "widget snapshot says signed out"
    assert any(c.get("id") == ctx.cfg.child_uid for c in snap.get("children", [])), "child missing from widget snapshot"


@test("widget_on_home_screen_updates", needs=())
def widget_on_home(ctx: Context) -> None:
    """SKIP by design: placing a widget on the launcher."""
    ctx.skip("adb can't place an app widget: binding one needs the launcher's own UI "
             "(AppWidgetManager.bindAppWidgetIdIfAllowed is for the host). widget_data_has_pending_ask "
             "checks the data the widgets render.")
