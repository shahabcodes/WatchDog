"""App rules: hard block, daily limit, set hours, supervised; the bell's block attempt.

Block-screen texts: S/enforcement/BlockText.kt (blockTitle / blockMessage).
"""
from __future__ import annotations

import time

from harness.apps import expect_blocked, expect_opens, open_parent, parent_tab, pick_apps, target_app
from harness.runner import Context, test
from harness.seed import ALMOST_ALL_DAY, ONLY_MIDNIGHT, delete_new_docs, new_docs, seed_rule, window
from harness.uitree import Sel
from harness.waits import now_ms, wait_until

# BlockAttemptThrottle.WINDOW_MS (core/firebase/.../blockattempt/BlockAttemptThrottle.kt):
# Shield records at most one attempt per app per 10 minutes.
ATTEMPT_THROTTLE_S = 600


@test("block_rule_shows_block_screen", needs=("child",))
def block_rule(ctx: Context) -> None:
    """A blocked app opens Shield's BlockActivity; "Go to home screen" leaves it."""
    pkg, label = target_app(ctx)
    seed_rule(ctx, pkg, label, blocked=True)
    expect_blocked(ctx, pkg, Sel(text=f"{label} is off for now"))
    ctx.child.wait_for(Sel(text=f"Your parent turned {label} off. You can ask them for it below."))
    ctx.child.wait_for(Sel(text="Ask to allow it"))
    ctx.child.tap(Sel(text="Go to home screen"))
    wait_until(lambda: not ctx.child.top_component()[1].endswith("BlockActivity"), 10, 0.5, "block screen to close")


@test("block_attempt_reaches_parent")
def block_attempt(ctx: Context) -> None:
    """Opening a blocked app writes a (sealed) blockAttempts event the parent reads."""
    apps = pick_apps(ctx, 2)
    pkg, label = apps[-1]
    key = f"attempt:{ctx.cfg.child_serial}:{pkg}"
    last = ctx.recall_all().get(key, 0)
    wait_left = ATTEMPT_THROTTLE_S - (time.time() - last)
    if wait_left > 0:
        ctx.skip(f"Shield throttles block attempts to one per app per 10 min; {pkg} was used "
                 f"{int(time.time() - last)}s ago, re-run in {int(wait_left)}s or set E2E_ATTEMPT_APP")
    before = delete_new_docs(ctx, ctx.paths.block_attempts)
    started = now_ms()
    seed_rule(ctx, pkg, label, blocked=True)
    expect_blocked(ctx, pkg, Sel(text=f"{label} is off for now"))
    ctx.remember(key, time.time())
    docs = wait_until(lambda: new_docs(ctx, ctx.paths.block_attempts, before), ctx.t(30), 1.0,
                      "a new blockAttempts doc")
    doc_id, data = docs[0]
    # Rules allow only {enc, e, atMillis} (firebase/firestore.rules blockAttempts).
    assert data.get("enc") is True and data.get("e"), f"attempt {doc_id} not sealed: {data}"
    assert data.get("atMillis", 0) >= started - 120_000, f"attempt {doc_id} has an old atMillis: {data}"
    ctx.note(f"blockAttempts/{doc_id} written {data['atMillis'] - started} ms after the test started")
    if not ctx.cfg.push:
        ctx.note("bell row not checked: Watch Dog shows block attempts only from the FCM push (BellLog); set E2E_PUSH=1")
        return
    # W/feature/alerts/AlertsText.kt:98 - "$asker tried to open $label"
    dev = open_parent(ctx)
    dev.tap(Sel(desc_regex=r"^Notifications"))
    dev.wait_for(Sel(text_contains=f"tried to open {label}"), timeout=60)


@test("daily_limit_used_up_blocks", needs=("child",))
def daily_limit(ctx: Context) -> None:
    """A 0-minute daily limit is always used up: "Time's up for <app>"."""
    pkg, label = target_app(ctx)
    seed_rule(ctx, pkg, label, daily_limit=0)
    expect_blocked(ctx, pkg, Sel(text=f"Time's up for {label}"))
    ctx.child.wait_for(Sel(text_contains=f"You've used all of today's time for {label}"))
    ctx.child.wait_for(Sel(text="Ask for 15 more minutes"))


@test("set_hours_block_now", needs=("child",))
def set_hours_block(ctx: Context) -> None:
    """'Block at set hours' covering (nearly) the whole day blocks the app now."""
    pkg, label = target_app(ctx)
    seed_rule(ctx, pkg, label, schedule=[window(ALMOST_ALL_DAY)], schedule_blocks=True)
    expect_blocked(ctx, pkg, Sel(text=f"Your parent turned {label} off at this time of day."))
    # A plain block, not "Time's up" (an hours block once got the daily-limit screen).
    ctx.child.wait_for(Sel(text=f"{label} is off for now"))
    ctx.child.wait_for(Sel(text="Ask to allow it"))
    ctx.child.wait_for(Sel(text="Ask to remove the set hours"))


@test("set_hours_allow_only_outside", needs=("child",))
def allowed_hours_outside(ctx: Context) -> None:
    """'Allow only at set hours' (00:00-00:01) blocks the app the rest of the day."""
    pkg, label = target_app(ctx)
    seed_rule(ctx, pkg, label, schedule=[window(ONLY_MIDNIGHT)], schedule_blocks=False)
    expect_blocked(ctx, pkg, Sel(text=f"Your parent lets you use {label} only at set hours."))


@test("set_hours_allow_only_inside", needs=("child",))
def allowed_hours_inside(ctx: Context) -> None:
    """'Allow only at set hours' covering now lets the app open."""
    pkg, label = target_app(ctx)
    seed_rule(ctx, pkg, label, schedule=[window(ALMOST_ALL_DAY)], schedule_blocks=False)
    expect_opens(ctx, pkg)


@test("supervised_app_sends_screenshots")
def supervised(ctx: Context) -> None:
    """A Supervised app (watchEverySeconds) produces sealed watchShots; the parent lists them."""
    pkg, label = target_app(ctx)
    before = delete_new_docs(ctx, ctx.paths.watch_shots)
    seed_rule(ctx, pkg, label, watch_every=15)
    expect_opens(ctx, pkg)
    # S/enforcement/WatchCapturer.kt: one shot at a random moment in each 15 s interval.
    docs = wait_until(lambda: new_docs(ctx, ctx.paths.watch_shots, before), ctx.t(60), 2.0, "a new watchShots doc")
    _id, data = docs[0]
    assert data.get("enc") is True and data.get("e"), f"watch shot not sealed: {sorted(data)}"
    ctx.child.home()
    # W/feature/usage/AppCard.kt:125 "Supervised apps" card -> W/feature/watch/WatchShotsScreen.kt:91
    dev = parent_tab(ctx, "Apps")
    dev.tap(dev.scroll_to(Sel(text="Supervised apps")))
    dev.wait_for(Sel(text="Screenshots at random moments"))
    dev.wait_for(Sel(desc="Screenshot"), timeout=30)
    dev.tap(Sel(desc="Back"))
