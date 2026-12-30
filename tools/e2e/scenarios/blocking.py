"""App rules: hard block, daily limit, set hours, supervised; the bell's block attempt.

Block-screen texts: S/enforcement/BlockText.kt (blockTitle / blockMessage).
"""
from __future__ import annotations

import os
import time

from harness.apps import BLOCK_ACTIVITY, expect_blocked, expect_opens, open_bell, parent_tab, pick_apps, select_child, target_app
from harness.config import CHILD_PACKAGE
from harness.runner import Context, test
from harness.seed import ALMOST_ALL_DAY, ONLY_MIDNIGHT, delete_new_docs, new_docs, seed_protection, seed_rule, window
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
    expect_blocked(ctx, pkg, Sel(text=f"{label} is closed"))
    ctx.child.wait_for(Sel(text="A grown-up chose this. You can ask about it."))
    ctx.child.wait_for(Sel(text="Ask to open it"))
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
    expect_blocked(ctx, pkg, Sel(text=f"{label} is closed"))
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
    # W/feature/alerts/AlertsText.kt blockedTitle - "<label> — tried to open", a row of the child's Inbox
    select_child(ctx, ctx.cfg.child_name)
    dev = open_bell(ctx)
    dev.wait_for(Sel(text_contains=f"tried {label}"), timeout=60)


@test("daily_limit_used_up_blocks", needs=("child",))
def daily_limit(ctx: Context) -> None:
    """A 0-minute daily limit is always used up: "That's all your <app> for today"."""
    pkg, label = target_app(ctx)
    seed_rule(ctx, pkg, label, daily_limit=0)
    expect_blocked(ctx, pkg, Sel(text=f"That's all your {label} for today"))
    ctx.child.wait_for(Sel(text_regex=r"^You used your .+\. It starts again tomorrow\.$"))
    ctx.child.wait_for(Sel(text="Ask for 15 more minutes"))


@test("set_hours_block_now", needs=("child",))
def set_hours_block(ctx: Context) -> None:
    """'Block at set hours' covering (nearly) the whole day blocks the app now."""
    pkg, label = target_app(ctx)
    seed_rule(ctx, pkg, label, schedule=[window(ALMOST_ALL_DAY)], schedule_blocks=True)
    expect_blocked(ctx, pkg, Sel(text=f"Your parent closes {label} at this time of day."))
    # A plain block, not "That's all your ... for today" (an hours block once got the daily-limit screen).
    ctx.child.wait_for(Sel(text=f"{label} is closed right now"))
    ctx.child.wait_for(Sel(text="Ask to open it now"))
    ctx.child.wait_for(Sel(text="Ask to remove the set hours"))


@test("set_hours_allow_only_outside", needs=("child",))
def allowed_hours_outside(ctx: Context) -> None:
    """'Allow only at set hours' (00:00-00:01) blocks the app the rest of the day."""
    pkg, label = target_app(ctx)
    seed_rule(ctx, pkg, label, schedule=[window(ONLY_MIDNIGHT)], schedule_blocks=False)
    # The page says when it opens: "Open 12 AM to 12:01 AM."
    expect_blocked(ctx, pkg, Sel(text_regex=r"^Open .+ to .+\.$"))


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
    # W/feature/usage/AppCard.kt WatchedCard "Apps with screenshots" -> W/feature/watch/WatchShotsScreen.kt
    select_child(ctx, ctx.cfg.child_name)
    dev = parent_tab(ctx, "Apps")
    dev.tap(dev.scroll_to(Sel(text="Apps with screenshots")))
    # The page is the child's screen page now ("Emma's screen"); "Taken by itself" leaves only the
    # supervised apps' screenshots on it (the line "Taken at random moments" is gone).
    dev.tap(Sel(text="Taken by itself"))
    dev.wait_for(Sel(desc="Screenshot"), timeout=30)
    dev.tap(Sel(desc="Back"))


FLOATER = "com.shahaabapps.e2e.floater"  # tools/e2e/fixtures/floater: floats when Home is pressed


def _pinned(ctx: Context) -> bool:
    """Whether any app is in a floating player (picture-in-picture) on the child phone."""
    return " mode=pinned" in ctx.child.adb.shell("dumpsys activity activities")


def _open_then_home(ctx: Context) -> None:
    dev = ctx.child
    dev.home()
    dev.launch(FLOATER)
    dev.wait_top(FLOATER, timeout=20)
    time.sleep(4)
    assert dev.top_component()[0] == FLOATER, "the app was blocked full screen"
    dev.home()


@test("floating_player_is_closed_app_stays_open")
def floating_player_closed(ctx: Context) -> None:
    """Rule "No floating player": the app opens full screen, its floating player is closed.

    S/enforcement/BlockDecider.kt floatingCover, WindowGuard.kt. Uses the Floater
    test app (build and install it from tools/e2e/fixtures/floater).
    """
    dev = ctx.child
    if FLOATER not in dev.adb.shell(f"pm list packages {FLOATER}"):
        ctx.skip("the Floater test app isn't installed (tools/e2e/fixtures/floater)")

    # The switch is per app: the all-apps pop-up block is off for this test.
    # A freshly installed test app would also wait for review as a new app.
    seed_protection(ctx, multiWindowBlock="off", blockNewApps=False)
    # Without the switch the floating player stays.
    seed_rule(ctx, FLOATER, "Floater")
    time.sleep(5)
    _open_then_home(ctx)
    wait_until(lambda: _pinned(ctx), 10, 0.5, "the app to float")
    time.sleep(6)
    assert _pinned(ctx), "the floating player went away although the rule allows it"
    dev.force_stop(FLOATER)

    seed_rule(ctx, FLOATER, "Floater", no_floating=True)
    time.sleep(5)
    _open_then_home(ctx)
    wait_until(lambda: not _pinned(ctx), ctx.t(15), 0.5, "the floating player to be closed")
    time.sleep(3)
    assert not _pinned(ctx), "the floating player came back"
    dev.force_stop(FLOATER)


# S/enforcement/PictureDebug.kt: debug builds take the hit threshold from here.
PICTURE_THRESHOLD = "shield_debug_picture_threshold"


@test("check_pictures_closes_app_on_a_hit")
def check_pictures(ctx: Context) -> None:
    """Rule "Check pictures": an ordinary screen stays open; a hit closes the app for a minute.

    S/enforcement/PictureChecker.kt, PictureClassifier.kt. The real model runs on
    the phone; a hit is forced by lowering the threshold, since the suite holds no
    explicit picture.
    """
    dev = ctx.child
    if "DEBUGGABLE" not in dev.adb.shell(f"dumpsys package {CHILD_PACKAGE}"):
        ctx.skip("Shield honours the test threshold in a debuggable build only (S/enforcement/PictureDebug.kt)")
    pkg, label = target_app(ctx)
    dev.adb.shell(f"settings delete global {PICTURE_THRESHOLD}")
    seed_rule(ctx, pkg, label, check_pictures=True)
    time.sleep(5)
    # The model looks every 1.5 s: an ordinary screen must not close the app.
    expect_opens(ctx, pkg, hold=12)

    dev.adb.shell(f"settings put global {PICTURE_THRESHOLD} 0.01")
    # The checker skips a screen it has already cleared, so the same app has to
    # look different now: switch the phone between light and dark.
    was_dark = "yes" in dev.adb.shell("cmd uimode night")
    ctx.cleanup("restore light/dark", lambda: dev.adb.shell(f"cmd uimode night {'yes' if was_dark else 'no'}"))
    dev.adb.shell(f"cmd uimode night {'no' if was_dark else 'yes'}")
    try:
        dev.home()
        dev.launch(pkg)
        # No UI dumps while waiting: uiautomator suspends accessibility services
        # (Shield's checker with them) each time it reads the screen.
        wait_until(lambda: dev.top_component()[1].endswith(BLOCK_ACTIVITY), ctx.t(30), 1.0, "the app to be closed")
        dev.wait_for(Sel(text_contains="A picture on screen isn't allowed."))
        assert not dev.find_all(Sel(text="Ask to open it")), "a picture block offers nothing to ask for"
        dev.tap(Sel(text="Go to home screen"))
    finally:
        dev.adb.shell(f"settings delete global {PICTURE_THRESHOLD}")
    # Still closed right away, open again after the one-minute hold.
    time.sleep(3)
    dev.launch(pkg)
    # Again without UI dumps: a paused service notices the app late and can't show its block screen.
    wait_until(lambda: dev.top_component()[1].endswith(BLOCK_ACTIVITY), ctx.t(15), 1.0, "the app to stay closed")
    dev.wait_for(Sel(text_contains="A picture on screen isn't allowed."))
    dev.home()
    expect_opens(ctx, pkg, hold=6, timeout=120)


@test("check_pictures_closes_app_on_a_supplied_picture")
def check_pictures_supplied(ctx: Context) -> None:
    """A real picture, shown full screen in the Floater test app, closes it for the rule's time.

    The suite holds no such picture: give one with E2E_PICTURE=<path to a jpg> (a
    screenshot of a feed, or the picture itself) and, when it should only count on
    a stricter level, E2E_PICTURE_LEVEL=1 or 2. Skipped without it.
    """
    dev = ctx.child
    picture = os.environ.get("E2E_PICTURE", "")
    if not picture or not os.path.isfile(picture):
        ctx.skip("set E2E_PICTURE to a picture that should close the app")
    if FLOATER not in dev.adb.shell("pm list packages"):
        ctx.skip("the Floater test app isn't installed (tools/e2e/fixtures/floater)")
    level = int(os.environ.get("E2E_PICTURE_LEVEL", "0"))
    dev.adb.shell(f"settings delete global {PICTURE_THRESHOLD}")
    dev.adb.run("push", picture, "/data/local/tmp/picture.jpg")
    dev.adb.shell(f"run-as {FLOATER} cp /data/local/tmp/picture.jpg files/picture.jpg")
    dev.adb.shell(f"am force-stop {FLOATER}")
    try:
        # A freshly installed test app would wait for review as a new app.
        seed_protection(ctx, blockNewApps=False)
        seed_rule(ctx, FLOATER, "Floater", check_pictures=True, picture_level=level, picture_hold=2)
        time.sleep(5)
        dev.home()
        dev.launch(FLOATER)
        # No UI dumps while waiting (see check_pictures above).
        wait_until(lambda: dev.top_component()[1].endswith(BLOCK_ACTIVITY), ctx.t(45), 1.0, "the app to be closed")
        dev.wait_for(Sel(text_contains="It opens again in 2 min."))
        # Other tests use this app: let the two minutes run out.
        time.sleep(125)
    finally:
        dev.adb.shell(f"run-as {FLOATER} rm -f files/picture.jpg")
        dev.adb.shell("rm -f /data/local/tmp/picture.jpg")
        dev.adb.shell(f"am force-stop {FLOATER}")


@test("hidden_screen_closes_app_only_with_the_switch")
def hidden_screen(ctx: Context) -> None:
    """Rule "Close when the screen is hidden": an app that hides its screen (as a private tab does) is closed.

    S/enforcement/PictureChecker.kt HiddenStreak, EnforcementService.onHiddenScreen.
    The Floater test app sets FLAG_SECURE when files/secure exists.
    """
    dev = ctx.child
    if FLOATER not in dev.adb.shell(f"pm list packages {FLOATER}"):
        ctx.skip("the Floater test app isn't installed (tools/e2e/fixtures/floater)")
    dev.adb.shell(f"run-as {FLOATER} touch files/secure")
    dev.force_stop(FLOATER)
    try:
        seed_protection(ctx, blockNewApps=False)
        # Without the switch a hidden screen is left alone.
        seed_rule(ctx, FLOATER, "Floater")
        time.sleep(5)
        dev.home()
        dev.launch(FLOATER)
        time.sleep(10)
        assert dev.top_component()[0] == FLOATER, f"the app was closed although the switch is off: {dev.top_component()}\n{dev.describe_screen()}"
        dev.force_stop(FLOATER)
        seed_rule(ctx, FLOATER, "Floater", close_when_hidden=True)
        time.sleep(5)
        dev.home()
        dev.launch(FLOATER)
        # No UI dumps while waiting (see check_pictures above).
        wait_until(lambda: dev.top_component()[1].endswith(BLOCK_ACTIVITY), ctx.t(45), 1.0, "the app to be closed")
        dev.wait_for(Sel(text_contains="hid its screen from Okiddo Kids"))
        assert not dev.find_all(Sel(text="Ask to open it")), "a hidden-screen block offers nothing to ask for"
        dev.tap(Sel(text="Go to home screen"))
        # With the screen shown again the app stays open.
        dev.adb.shell(f"run-as {FLOATER} rm -f files/secure")
        dev.force_stop(FLOATER)
        time.sleep(6)
        dev.launch(FLOATER)
        time.sleep(10)
        assert dev.top_component()[0] == FLOATER, "the app was closed although its screen is no longer hidden"
    finally:
        dev.adb.shell(f"run-as {FLOATER} rm -f files/secure")
        dev.force_stop(FLOATER)


@test("rule_change_is_told_to_the_child", needs=("child",))
def rule_change_told(ctx: Context) -> None:
    """A parent blocks, then unblocks an app -> Shield tells the child each time (S/enforcement/RuleChangeNotifier.kt)."""
    import time

    from harness.apps import open_shield
    from harness.config import CHILD_PACKAGE
    pkg, label = target_app(ctx)
    # A rule that restricts nothing reads as no rule: Shield's starting point.
    seed_rule(ctx, pkg, label)
    open_shield(ctx)
    ctx.child.home()
    # Shield takes a read once it has stood for 5 s (a list still loading isn't a change).
    time.sleep(ctx.t(9))
    seed_rule(ctx, pkg, label, blocked=True)
    wait_until(lambda: ctx.child.has_notification(CHILD_PACKAGE, f"Your parent blocked {label}."), ctx.t(40), 2.0,
               f"Shield to tell the child that {label} was blocked")
    seed_rule(ctx, pkg, label)
    wait_until(lambda: ctx.child.has_notification(CHILD_PACKAGE, f"Your parent unblocked {label}."), ctx.t(40), 2.0,
               f"Shield to tell the child that {label} was unblocked")
