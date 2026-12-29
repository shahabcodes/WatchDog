"""Captures Okiddo Kids' "closed" screens for the side-by-side comparison with the prototype.

    E2E_CHILD_UID=... E2E_CHILD_NAME=... python tools/e2e/capture_states.py [state ...]

Each state is seeded exactly as its scenario does (scenarios/blocking.py, focus.py,
ask.py, settings_lock.py), the target app is opened the way the scenario opens it,
a screenshot is saved, the closed screen is left by its own "Go to home screen"
(or the Home key), and the state's cleanups put the child's documents back.
The child's rules, settings, asks and phone-made rules are read before and after,
and the comparison is printed. Okiddo Kids is never force-stopped.
"""
from __future__ import annotations

import os
import sys
import time
import traceback
from pathlib import Path
from typing import Any, Callable

sys.path.insert(0, str(Path(__file__).resolve().parent))

from harness.adb import Adb  # noqa: E402
from harness.apps import expect_blocked, open_shield, target_app  # noqa: E402
from harness.config import load_config  # noqa: E402
from harness.device import Device  # noqa: E402
from harness.firestore import Firestore  # noqa: E402
from harness.runner import Context  # noqa: E402
from harness.seed import (  # noqa: E402
    ALMOST_ALL_DAY, ONLY_MIDNIGHT, delete_new_docs, focus_window, seed_ask, seed_focus, seed_protection, seed_rule,
    window,
)
from harness.uitree import Sel  # noqa: E402
from harness.waits import WaitTimeout, pause  # noqa: E402

APP_SHOTS = Path(os.environ.get("CAPTURE_OUT") or r"D:\FMS\design-prototypes\compare\app")  # CAPTURE_OUT: other folder
CLOSED_1 = "when-something-is-closed-1"
CLOSED_2 = "when-something-is-closed-2"
EVERY_DAY_1 = "every-day-1"
GO_HOME = Sel(text="Go to home screen")  # S/enforcement/BlockContent.kt
SETTLE_S = 1.5  # "Still open for you" is read after the screen is up
WATCHED = ("appRules", "settings", "requests", "childLocks")


def shot(ctx: Context, sheet: str, cell: str) -> None:
    """Saves the child phone's screen as <sheet>/<cell>.png."""
    pause(SETTLE_S)
    path = APP_SHOTS / sheet / f"{cell}.png"
    path.parent.mkdir(parents=True, exist_ok=True)
    ctx.child.screenshot(path)
    print(f"      saved {sheet}/{cell}.png", flush=True)


def leave(ctx: Context) -> None:
    """The closed screen's own home button when it is there, else the Home key."""
    node = ctx.child.find(GO_HOME)
    if node:
        ctx.child.tap(node)
    else:
        ctx.child.home()
    pause(1.0)


def keep_app_made_docs_out(ctx: Context) -> None:
    """What Okiddo Kids writes while a closed screen shows is deleted again (as the tests do)."""
    delete_new_docs(ctx, ctx.paths.block_attempts)
    delete_new_docs(ctx, ctx.paths.requests)


def kids_home(ctx: Context, sheet: str, cell: str) -> None:
    """Okiddo Kids' Home page while the state is on."""
    open_shield(ctx)
    pause(2.0)
    shot(ctx, sheet, cell)
    ctx.child.home()


# ---- the states ------------------------------------------------------------------


def time_used_up(ctx: Context) -> None:
    """blocking.daily_limit_used_up_blocks; then a waiting ask (seed_ask) for "Ask sent"."""
    pkg, label = target_app(ctx)
    keep_app_made_docs_out(ctx)
    seed_rule(ctx, pkg, label, daily_limit=0)
    expect_blocked(ctx, pkg, Sel(text=f"That's all your {label} for today"))
    ctx.child.wait_for(Sel(text="Ask for 15 more minutes"))
    shot(ctx, CLOSED_1, "r0c0")
    seed_ask(ctx, "MORE_TIME", pkg, label, minutes=15)
    ctx.child.wait_for(Sel(text="Sent to your parents"), timeout=20)
    ctx.child.wait_for(Sel(text="Cancel"))
    shot(ctx, CLOSED_1, "r0c1")
    leave(ctx)
    kids_home(ctx, EVERY_DAY_1, "r0c2")


def not_now(ctx: Context) -> None:
    """blocking.block_rule_shows_block_screen, then an ask answered "Not now" (ask.ask_not_now's note)."""
    pkg, label = target_app(ctx)
    keep_app_made_docs_out(ctx)
    seed_rule(ctx, pkg, label, blocked=True)
    expect_blocked(ctx, pkg, Sel(text=f"{label} is closed"))
    seed_ask(ctx, "UNLOCK_APP", pkg, label, status="DENIED")
    ctx.child.wait_for(Sel(text="Not right now"), timeout=20)
    shot(ctx, CLOSED_1, "r0c2-notnow")
    leave(ctx)


def outside_hours(ctx: Context) -> None:
    """blocking.set_hours_allow_only_outside."""
    pkg, label = target_app(ctx)
    keep_app_made_docs_out(ctx)
    seed_rule(ctx, pkg, label, schedule=[window(ONLY_MIDNIGHT)], schedule_blocks=False)
    # The page says when it opens: "Open 12 AM to 12:01 AM."
    expect_blocked(ctx, pkg, Sel(text_regex=r"^Open .+ to .+\.$"))
    shot(ctx, CLOSED_1, "r0c3")
    leave(ctx)


def blocked_hours(ctx: Context) -> None:
    """blocking.set_hours_block_now."""
    pkg, label = target_app(ctx)
    keep_app_made_docs_out(ctx)
    seed_rule(ctx, pkg, label, schedule=[window(ALMOST_ALL_DAY)], schedule_blocks=True)
    expect_blocked(ctx, pkg, Sel(text=f"Your parent closes {label} at this time of day."))
    ctx.child.wait_for(Sel(text="Ask to remove the set hours"))
    shot(ctx, CLOSED_1, "r0c3-blocked-hours")
    leave(ctx)


def bedtime(ctx: Context) -> None:
    """focus.bedtime_blocks_apps_keeps_essentials; then Okiddo Kids' Home during Bedtime."""
    pkg, _label = target_app(ctx)
    keep_app_made_docs_out(ctx)
    seed_focus(ctx, bedtime=focus_window(True), school=focus_window(False))
    expect_blocked(ctx, pkg, Sel(text="Bedtime"))
    ctx.child.wait_for(Sel(text="Ask to stay up 15 minutes"))
    shot(ctx, CLOSED_1, "r1c0")
    leave(ctx)
    kids_home(ctx, EVERY_DAY_1, "r1c0")


def school(ctx: Context) -> None:
    """focus.school_time_blocks_apps."""
    pkg, _label = target_app(ctx)
    keep_app_made_docs_out(ctx)
    seed_focus(ctx, bedtime=focus_window(False), school=focus_window(True))
    expect_blocked(ctx, pkg, Sel(text="School time"))
    ctx.child.wait_for(Sel(text="Ask to use it at school"))
    shot(ctx, CLOSED_1, "r1c1")
    leave(ctx)


def _is_settings(pkg: str) -> bool:
    """What counts as Settings (scenarios/settings_lock.py _is_settings)."""
    return any(k in pkg for k in ("settings", "permissioncontroller", "accessibility"))


def locked_settings(ctx: Context) -> None:
    """settings_lock.settings_lock_accessibility: the cover shows only until Home is pressed
    (under 1.5 s), so a burst of screenshots is taken as the page opens."""
    dev = ctx.child
    seed_protection(ctx, lockSettings=True)
    ctx.cleanup("leave settings", dev.home)
    burst = APP_SHOTS / CLOSED_2
    burst.mkdir(parents=True, exist_ok=True)
    deadline = time.monotonic() + ctx.t(40)
    attempt = 0
    while time.monotonic() < deadline:
        attempt += 1
        dev.home()
        pause(1.0)
        dev.start_intent("-a android.settings.ACCESSIBILITY_SETTINGS")
        raws: list[bytes] = []
        seen = False
        for _ in range(8):
            raws.append(dev.screenshot_raw())
            front = dev.focused_package()
            if _is_settings(front):
                seen = True
            elif seen and front:  # the page was in front and Shield closed it
                raws.append(dev.screenshot_raw())
                for old in burst.glob("r0c1-burst*.png"):
                    old.unlink()
                for i, raw in enumerate(raws):
                    Device.save_raw_png(raw, burst / f"r0c1-burst{i}.png")
                print(f"      settings page closed on attempt {attempt} (now {front}); {len(raws)} shots saved", flush=True)
                return
    raise WaitTimeout("the Accessibility settings page was never closed while Settings are locked")


STATES: list[tuple[str, Callable[[Context], None]]] = [
    ("time_used_up", time_used_up),
    ("not_now", not_now),
    ("outside_hours", outside_hours),
    ("blocked_hours", blocked_hours),
    ("bedtime", bedtime),
    ("school", school),
    ("locked_settings", locked_settings),
]


def snapshot(fs: Firestore, child: str) -> dict[str, Any]:
    """Every watched document of the child, as raw Firestore fields."""
    out: dict[str, Any] = {}
    for sub in WATCHED:
        collection = f"children/{child}/{sub}"
        for doc_id in sorted(fs.ids(collection)):
            out[f"{sub}/{doc_id}"] = fs.get_raw(f"{collection}/{doc_id}")
    return out


def main(argv: list[str]) -> int:
    for stream in (sys.stdout, sys.stderr):
        if hasattr(stream, "reconfigure"):
            stream.reconfigure(errors="replace")
    cfg = load_config()
    fs = Firestore(cfg.firestore_base)
    fs.ping()
    dev = Device(Adb(cfg.adb, cfg.child_serial), "child", cfg.timeout_scale)
    out_dir = cfg.out_root / ("capture-" + time.strftime("%Y%m%d-%H%M%S"))
    out_dir.mkdir(parents=True, exist_ok=True)
    wanted = [s for s in STATES if not argv or s[0] in argv]
    print(f"child {cfg.child_name} {cfg.child_uid} on {cfg.child_serial}")
    before = snapshot(fs, cfg.child_uid)
    print(f"before: {len(before)} documents: {sorted(before)}")
    results: dict[str, str] = {}
    for name, func in wanted:
        print(f"  {name} ...", flush=True)
        ctx = Context(cfg, fs, {"child": dev}, out_dir, name)
        try:
            dev.wake()
            dev.home()
            func(ctx)
            results[name] = "ok"
        except Exception as e:  # record it and go on; the cleanups below still run
            results[name] = f"NOT CAPTURED: {type(e).__name__}: {str(e)[:600]}"
            traceback.print_exc(limit=3)
        finally:
            try:
                dev.home()
            except Exception as e:
                print(f"      home failed: {e}")
            errors = ctx.run_cleanups()
            if errors:
                results[name] += " | CLEANUP ERRORS: " + "; ".join(errors)
        print(f"  {name}: {results[name]}", flush=True)
    after = snapshot(fs, cfg.child_uid)
    same = before == after
    print(f"after: {len(after)} documents; identical to before: {same}")
    if not same:
        for key in sorted(set(before) | set(after)):
            if before.get(key) != after.get(key):
                print(f"   DIFFERS: {key}\n     before={before.get(key)}\n     after ={after.get(key)}")
    dev.home()
    return 0 if same else 1


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
