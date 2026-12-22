"""Real-world conditions: a slow connection, as on a weak mobile signal.

Everything else runs against Firebase emulators on this PC, where every read and
write answers in milliseconds, so code that waits on the server (or writes for no
reason) never shows. On a real phone it did: "Loading apps…" that didn't end and
"Syncing…" right after opening Watch Dog (0.1.391).

W: feature/overview/HomeHero.kt, feature/usage/UsageScreen.kt:201, ui/shell/ShellBanners.kt:94.
core/firebase: e2ee/E2eeManager.keyedFlow, e2ee/ReaderRings (keys from the phone first,
server reads time-limited, no re-share request while keys are only loading).
"""
from __future__ import annotations

import time

from harness.apps import dismiss_parent_dialogs, open_parent, parent_tab, select_child
from harness.config import PARENT_PACKAGE
from harness.network import slow_network
from harness.runner import Context, test
from harness.uitree import Sel
from harness.waits import now_ms, wait_until

# Added to every packet the phone sends: a round trip to the server takes ~3 s.
SLOW_MS = 1500
HERO_LOCATION = Sel(text_regex=r"^(At .+|Near .+|Outside known areas)$")
LOADING_APPS = Sel(text="Loading apps…")
SYNCING = Sel(text="Syncing…")
# The Dashboard's loading state, which a return to it from another tab mustn't show.
def _reloading(text: str) -> bool:
    return text == "Connecting…" or (text.startswith("Loading ") and text.endswith("'s phone…"))
# What the Dashboard showed for a child whose data hadn't arrived yet (0.1.391).
PLACEHOLDERS = {"Child", "Offline", "Location unknown"}
# From the Dashboard opening to the location on it, from what the phone already has.
# (Start-up itself is timed but not judged: a debug build on an emulator is slow.)
LOCATION_WITHIN_S = 8
# From tapping Apps to the list, after the phone has read it once (its own copy).
APPS_WITHIN_S = 4


def _warm_up(ctx: Context) -> None:
    """Opens the child's Dashboard and Apps once at full speed, so the phone has them."""
    dev = open_parent(ctx)
    select_child(ctx, ctx.cfg.child_name)
    dev.wait_for(HERO_LOCATION, timeout=30)
    parent_tab(ctx, "Apps")
    dev.wait_gone(LOADING_APPS, timeout=30)
    parent_tab(ctx, "Dashboard")


@test("slow_network_dashboard_and_apps_fill_in", needs=("parent",))
def slow_screens(ctx: Context) -> None:
    """On a slow connection the Dashboard shows a loading state (never a made-up
    "Child" that's "Offline" with "Location unknown"), then the location within
    seconds of opening, from what the phone already has; the Apps list too."""
    _warm_up(ctx)
    dev = ctx.parent
    slow_network(ctx, dev, SLOW_MS)
    dev.force_stop(PARENT_PACKAGE)
    started = time.time()
    dev.launch(PARENT_PACKAGE)
    misleading: set[str] = set()
    dashboard_at = None
    while time.time() - started < 40:
        nodes = dev.dump()
        texts = {n.text for n in nodes}
        if dashboard_at is None and "Ring" in texts:
            dashboard_at = time.time()
        misleading |= texts & PLACEHOLDERS
        if any(HERO_LOCATION.matches(n) for n in nodes):
            break
        dismiss_parent_dialogs(dev)
    shown = time.time()
    assert dashboard_at is not None, "the Dashboard didn't open within 40s"
    after = shown - dashboard_at
    ctx.note(f"Dashboard {dashboard_at - started:.1f}s after opening; location {after:.1f}s after that")
    assert not misleading, f"while loading the Dashboard showed {sorted(misleading)} as if it were the child's state"
    assert after <= LOCATION_WITHIN_S, (
        f"the location took {after:.0f}s to show on the open Dashboard (limit {LOCATION_WITHIN_S}s)")
    parent_tab(ctx, "Apps")
    tapped = time.time()
    dev.wait_gone(LOADING_APPS, timeout=20)
    took = time.time() - tapped
    ctx.note(f"apps listed {took:.1f}s after opening the tab")
    # The list was read at full speed before: it comes from the phone's own copy.
    assert took <= APPS_WITHIN_S, (
        f"the Apps list took {took:.0f}s on a slow connection though the phone had it (limit {APPS_WITHIN_S}s)")
    # Back to the Dashboard after its listeners have stopped (5 s off screen): it
    # shows what it had, never "Connecting…" / "Loading …'s phone" again.
    time.sleep(7)
    parent_tab(ctx, "Dashboard")
    seen: set[str] = set()
    back = time.time()
    while time.time() - back < 4:
        seen |= {n.text for n in dev.dump() if n.text and _reloading(n.text)}
    assert not seen, f"going back to the Dashboard loaded it again: {sorted(seen)}"


@test("parent_open_writes_nothing", needs=("parent",))
def open_writes_nothing(ctx: Context) -> None:
    """Opening Watch Dog and looking around writes nothing by itself, so a slow
    connection shows no "Syncing…": the encryption key and push token aren't
    rewritten, and keys that are only loading don't send the child a re-share request."""
    _warm_up(ctx)
    uid = ctx.cfg.parent_uid
    keys_before = ctx.fs.list(f"publicKeys/{uid}/devices")
    tokens_before = ctx.fs.list(f"users/{uid}/fcmTokens")
    dev = ctx.parent
    slow_network(ctx, dev, SLOW_MS)
    since = now_ms()
    open_parent(ctx, fresh=True)
    syncing_on = []
    for tab in ("Map", "Apps", "Dashboard"):
        parent_tab(ctx, tab)
        end = time.time() + 5
        while time.time() < end:
            if dev.exists(SYNCING):
                syncing_on.append(tab)
                break
            time.sleep(0.5)
    dev.home()  # leaving the app sends its diagnostics batch

    def watchdog_events() -> list[dict] | None:
        rows = [d for _id, d in ctx.fs.query_since("diagEvents", "atMillis", since)
                if d.get("app") == PARENT_PACKAGE]
        return rows if any(r.get("message") == "background" for r in rows) else None
    events = wait_until(watchdog_events, ctx.t(60), 2.0, "Watch Dog's diagnostics batch")
    reshare = [e["message"] for e in events if "re-share" in str(e.get("message"))]
    assert not reshare, f"opening the app asked the child to re-share keys: {reshare}"
    assert ctx.fs.list(f"publicKeys/{uid}/devices") == keys_before, "opening the app rewrote its encryption key"
    assert ctx.fs.list(f"users/{uid}/fcmTokens") == tokens_before, "opening the app rewrote its push token"
    assert not syncing_on, f"\"Syncing…\" showed with nothing saved, on: {', '.join(syncing_on)}"


@test("apps_list_opens_on_most_used")
def apps_list_top(ctx: Context) -> None:
    """Watch Dog restarted -> Apps tab -> the most-used app is at the top, not the first by name.

    W/feature/usage/UsageScreen.kt rememberListKeptAtTop: the list opened in name order,
    then followed its old first row down when the screen time arrived.
    """
    from harness.apps import pick_apps
    from harness.seed import keep_doc
    # The last by name, so name order and used-time order put it at opposite ends.
    pkg, label = max(pick_apps(ctx, 7), key=lambda app: app[1].lower())
    day = ctx.parent.adb.shell("date +%F").strip()
    path = f"{ctx.paths.doc}/usage/{day}"
    keep_doc(ctx, path)
    # Shield reports the real screen time over the seeded one: its phone is offline for
    # the test (never force-stop Shield: that turns its accessibility service off).
    ctx.cleanup("child phone back online", lambda: ctx.child.adb.shell("svc wifi enable; svc data enable"))
    ctx.child.adb.shell("svc wifi disable; svc data disable")
    ctx.fs.set(path, {"apps": {pkg: 50}, "updatedAtMillis": now_ms()})
    open_parent(ctx, fresh=True)
    select_child(ctx, ctx.cfg.child_name)
    dev = parent_tab(ctx, "Apps")
    dev.wait_for(Sel(text="50m"), timeout=30)
    # Let the order settle, then look at what is on screen.
    dev.wait_for(Sel(text_regex=r"^\d+ apps$"))
    nodes = dev.dump()
    # "50m" is also the total in the header: the app's row is the lower one.
    used = max((n for n in nodes if n.text == "50m"), key=lambda n: n.bounds[1])
    above = [n for n in nodes if n.text == "Not used" and n.bounds[1] < used.bounds[1]]
    assert not above, f"{len(above)} unused apps sit above {label} (50m): the list didn't open at the top\n{dev.describe_screen()}"
    assert any(n.text == label and abs(n.bounds[1] - used.bounds[1]) < 120 for n in nodes), \
        f"the 50m row isn't {label}\n{dev.describe_screen()}"
