"""The child phone without a connection: rules keep applying, changes arrive when it is back.

S/enforcement (rules are read from Firestore's on-device cache while offline).
"""
from __future__ import annotations

import time

from harness.apps import expect_blocked, expect_opens, target_app
from harness.runner import Context, test
from harness.seed import seed_rule
from harness.uitree import Sel

BLOCKED = Sel(text_contains="is off for now")


def _network(ctx: Context, on: bool) -> None:
    word = "enable" if on else "disable"
    ctx.child.adb.shell(f"svc wifi {word}; svc data {word}")


@test("offline_rules_keep_applying_and_catch_up", needs=("child",))
def offline(ctx: Context) -> None:
    """Blocked online -> still blocked offline -> the parent unblocks while it is offline
    (the phone can't know) -> back online, the app opens."""
    pkg, label = target_app(ctx)
    dev = ctx.child
    seed_rule(ctx, pkg, label, blocked=True)
    expect_blocked(ctx, pkg, BLOCKED)
    dev.home()

    ctx.cleanup("child phone back online", lambda: _network(ctx, True))
    _network(ctx, False)
    time.sleep(ctx.t(5))
    expect_blocked(ctx, pkg, BLOCKED)
    dev.home()

    # The parent lifts the block; the phone has no connection, so nothing changes there.
    seed_rule(ctx, pkg, label, blocked=False)
    time.sleep(ctx.t(8))
    expect_blocked(ctx, pkg, BLOCKED)
    dev.home()

    _network(ctx, True)
    expect_opens(ctx, pkg, timeout=ctx.t(90))
