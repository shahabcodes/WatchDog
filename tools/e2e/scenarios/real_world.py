"""Real-world conditions: a slow connection, as on a weak mobile signal.

Everything else runs against Firebase emulators on this PC, where every read and
write answers in milliseconds, so code that waits on the server (or writes for no
reason) never shows. On a real phone it did: "Loading apps…" that didn't end and
"Syncing…" right after opening Okiddo (0.1.391).

The app opens on Home now (every child as a card), not on one child's Dashboard: what
these tests watched on the Dashboard they watch on Home, and Home is reached from the Menu.
W: feature/home/HomeCards.kt, HomeText.kt, feature/overview/ChildCover.kt, feature/usage/AppsList.kt,
ui/shell/ShellBanners.kt.
core/firebase: e2ee/E2eeManager.keyedFlow, e2ee/ReaderRings (keys from the phone first,
server reads time-limited, no re-share request while keys are only loading).
"""
from __future__ import annotations

import time

from harness.adb import AdbError
from harness.apps import dismiss_parent_dialogs, open_parent, parent_tab, select_child
from harness.config import PARENT_PACKAGE
from harness.network import slow_network
from harness.runner import Context, test
from harness.uitree import Sel
from harness.waits import now_ms, wait_until

# Added to every packet the phone sends: a round trip to the server takes ~3 s.
SLOW_MS = 1500
# The place line on a child's own page (W/feature/overview/ChildCover.kt; "Out" was "Outside known areas").
HERO_LOCATION = Sel(text_regex=r"^(At .+|Near .+|Out)$")
# The same on Home, where a child's card is one node that reads "Leo, At home, 1h 20m left"
# (W/feature/home/HomeCards.kt childCard, HomeText.kt). "Finding…" there means not known yet.
HOME_LOCATION = Sel(desc_regex=r"^[^,]+, (At [^,]+|Near [^,]+|Out)(,|$)")
LOADING_APPS = Sel(text="Loading apps…")
# The note about a change that waits to be sent, now and as it was before ("Syncing…").
SYNCING = Sel(text_regex=r"^(Syncing.*|Saved\. It reaches .+|Waiting for internet)$")
# The loading states, which a return to Home from another page mustn't show: the old
# Dashboard's, a child's page's, Home's own ("Loading your family…") and a card whose
# place went back to "Finding…" (what "Connecting…" was).
def _reloading(text: str) -> bool:
    return (text in ("Connecting…", "Loading your family…", "Finding…")
            or (text.startswith("Loading ") and text.endswith("'s phone…")))
# What the Dashboard showed for a child whose data hadn't arrived yet (0.1.391).
PLACEHOLDERS = {"Child", "Offline", "Location unknown"}


def _words(nodes: list) -> set[str]:
    """Every text on screen, and each part of a card's spoken line (a child's card on Home
    is one node: "Leo, At home, 1h 20m left")."""
    return {n.text for n in nodes if n.text} | {part for n in nodes for part in n.desc.split(", ") if part}
# From the Dashboard opening to the location on it, from what the phone already has.
# (Start-up itself is timed but not judged: a debug build on an emulator is slow.)
LOCATION_WITHIN_S = 8
# From tapping Apps to the list, after the phone has read it once (its own copy).
APPS_WITHIN_S = 4


def _seconds_until_gone(ctx: Context, loading: Sel, since: float, watch: float = 8.0) -> float:
    """Seconds from [since] until [loading] was gone and the screen had settled.

    A UI dump takes 2-3 s here (and one taken during a page change fails and is taken
    again), which is as long as the limits this is used for. So the screen is
    photographed for [watch] seconds first (a fraction of a second each), then read
    once [loading] is gone, and the answer is the first photograph from which the
    screen already looked as it does then. A screen that never looked like that in the
    photographs is timed by the read, as before.
    """
    dev = ctx.parent
    shots: list[tuple[float, str, bytes]] = []
    while time.time() - since < watch:
        key, raw = dev.screen_look()
        if shots and shots[-1][1] == key:
            raw = b""  # the same picture again: keep the time only
        shots.append((time.time() - since, key, raw))
    dev.wait_gone(loading, timeout=20)
    took = time.time() - since
    final, _raw = dev.screen_look()
    settled = [at for at, key, _ in shots if key == final]
    if settled and all(key == final for at, key, _ in shots if at >= settled[0]):
        took = settled[0]
    else:
        ctx.note(f"the screen kept changing while it was photographed ({len(shots)} pictures in {watch:.0f}s): "
                 "timed by reading it instead, which takes seconds longer")
    # What the screen looked like on the way, for the report (one picture per look).
    for at, _key, raw in shots:
        if raw:
            try:
                dev.save_raw_png(raw, ctx.out_dir / f"{ctx.name}__{loading.text or 'loading'}__{at:04.1f}s.png".replace("…", "").replace(" ", "_"))
            except OSError:
                pass
    return took


def _warm_up(ctx: Context) -> None:
    """Opens the child's page, Apps and Home once at full speed, so the phone has them."""
    dev = open_parent(ctx)
    select_child(ctx, ctx.cfg.child_name)
    dev.wait_for(HERO_LOCATION, timeout=30)
    parent_tab(ctx, "Apps")
    dev.wait_gone(LOADING_APPS, timeout=30)
    parent_tab(ctx, "Home")
    dev.wait_for(HOME_LOCATION, timeout=30)


@test("slow_network_dashboard_and_apps_fill_in", needs=("parent",))
def slow_screens(ctx: Context) -> None:
    """On a slow connection Home shows a loading state (never a made-up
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
        try:
            nodes = dev.dump()
        except AdbError:  # no window yet: Okiddo is still starting
            continue
        texts = _words(nodes)
        if dashboard_at is None and "Ring" in texts:
            dashboard_at = time.time()
        misleading |= texts & PLACEHOLDERS
        if any(HOME_LOCATION.matches(n) for n in nodes):
            break
        dismiss_parent_dialogs(dev)
    shown = time.time()
    assert dashboard_at is not None, "Home didn't open within 40s"
    after = shown - dashboard_at
    ctx.note(f"Home {dashboard_at - started:.1f}s after opening; location {after:.1f}s after that")
    assert not misleading, f"while loading Home showed {sorted(misleading)} as if it were the child's state"
    assert after <= LOCATION_WITHIN_S, (
        f"the location took {after:.0f}s to show on the open Home (limit {LOCATION_WITHIN_S}s)")
    # settle=False: the clock starts at the tap on the Menu's Apps tile, as it did at the tap on the tab.
    parent_tab(ctx, "Apps", settle=False)
    tapped = time.time()
    took = _seconds_until_gone(ctx, LOADING_APPS, tapped)
    ctx.note(f"apps listed {took:.1f}s after opening the tab")
    # The list was read at full speed before: it comes from the phone's own copy.
    assert took <= APPS_WITHIN_S, (
        f"the Apps list took {took:.0f}s on a slow connection though the phone had it (limit {APPS_WITHIN_S}s)")
    # Back to Home after its listeners have stopped (5 s off screen): it
    # shows what it had, never a loading state or "Finding…" again.
    time.sleep(7)
    parent_tab(ctx, "Home", settle=False)
    seen: set[str] = set()
    back = time.time()
    while time.time() - back < 4:
        seen |= {word for word in _words(dev.dump()) if _reloading(word)}
    assert not seen, f"going back to Home loaded it again: {sorted(seen)}"


@test("parent_open_writes_nothing", needs=("parent",))
def open_writes_nothing(ctx: Context) -> None:
    """Opening Watch Dog and looking around writes nothing by itself, so a slow
    connection shows no note about a change waiting to be sent: the encryption key and push token aren't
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
    for tab in ("History", "Apps", "Home"):
        parent_tab(ctx, tab, settle=False)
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
    assert not syncing_on, f"a change seemed to wait with nothing saved, on: {', '.join(syncing_on)}"


@test("apps_list_opens_on_most_used")
def apps_list_top(ctx: Context) -> None:
    """Okiddo restarted -> Apps (from the Menu) -> the most-used app is at the top, not the first by name.

    W/feature/usage/UsageScreen.kt rememberListKeptAtTop: the list opened in name order,
    then followed its old first row down when the screen time arrived.
    """
    from harness.apps import pick_apps
    from harness.seed import keep_doc
    # The last by name, so name order and used-time order put it at opposite ends.
    # An app with a rule of its own is left out: a closed app's row reads "Closed", not its time.
    free = [app for app in pick_apps(ctx, 7)
            if ctx.fs.get_raw(ctx.paths.app_rule(app[0])) is None and ctx.fs.get_raw(ctx.paths.app_rule_hashed(app[0])) is None]
    if not free:
        ctx.skip("every candidate app on the child has a rule already: its row wouldn't show the seeded time")
    pkg, label = max(free, key=lambda app: app[1].lower())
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
    dev.wait_for(Sel(text="50 min"), timeout=30)  # the day's total in the header
    # Let the order settle, then look at what is on screen. (The list has no "12 apps" line
    # any more once it has loaded; a row reads "50m today", an idle one "Not used today":
    # W/feature/usage/AppsText.kt appRowLine.)
    row = Sel(text_regex=r"^50m today")
    dev.wait_for(row)
    dev.wait_gone(Sel(text_contains="Loading rules…"))
    nodes = dev.dump()
    used = max((n for n in nodes if row.matches(n)), key=lambda n: n.bounds[1])
    above = [n for n in nodes if n.text.startswith("Not used today") and n.bounds[1] < used.bounds[1]]
    assert not above, f"{len(above)} unused apps sit above {label} (50m): the list didn't open at the top\n{dev.describe_screen()}"
    assert any(n.text == label and abs(n.bounds[1] - used.bounds[1]) < 120 for n in nodes), \
        f"the 50m row isn't {label}\n{dev.describe_screen()}"
