"""Location: publishing, the parent's map, places (geofences), Ring and refresh.

Child: S/location/GeofenceSyncService.kt, RingActivity.kt. Parent: W/feature/geofence/*,
W/feature/overview/ChildCover.kt (the "Ring" tile) + W/feature/home/HomeSheets.kt (Ring sheet).
Places are seeded in Firestore; positions are set with ``adb emu geo fix``.
"""
from __future__ import annotations

import re
import time

from harness.apps import open_bell, open_child_page, parent_tab, select_child
from harness.runner import Context, test
from harness.seed import delete_new_docs, new_docs, seed_place
from harness.uitree import Sel
from harness.waits import WaitTimeout, now_ms, wait_until

# A place and a point ~2.5 km away (Mountain View; any open-sky spot works).
PLACE = (37.4220, -122.0841)
AWAY = (37.4000, -122.1050)


def geo_fix(ctx: Context, lat: float, lng: float) -> None:
    """Moves the child emulator's GPS (note: geo fix takes longitude first)."""
    out = ctx.child.adb.text("emu", "geo", "fix", f"{lng:.6f}", f"{lat:.6f}", timeout=15)
    if "KO" in out:
        ctx.skip(f"'adb emu geo fix' failed (not an emulator?): {out.strip()}")


def _fix_time(ctx: Context) -> int:
    return int((ctx.fs.get(ctx.paths.location) or {}).get("timestampMillis", 0))


def _wait_for_new_fix(ctx: Context, after: int, timeout: float = 90) -> int:
    """Re-sends the locate command until live/location has a fix newer than [after]."""
    def probe() -> int:
        geo_fix(ctx, *AWAY)
        # FirebaseDeviceRepository.requestLocation: {nonce: now}; the child ignores
        # the listener's first value and nonces older than 2 min (LocationSampler).
        ctx.fs.set(ctx.paths.locate_command, {"nonce": now_ms()})
        try:
            return wait_until(lambda: (t := _fix_time(ctx)) > after and t, 10, 1.0, "fix")
        except WaitTimeout:
            return 0
    return wait_until(probe, ctx.t(timeout), 0.5, "a fresh live/location fix from the child")


@test("location_published_and_shown_on_map")
def published(ctx: Context) -> None:
    """The child publishes a fresh fix on request; the parent's map shows it as fresh."""
    before = _fix_time(ctx)
    fix = _wait_for_new_fix(ctx, before)
    ctx.note(f"fix timestamp {fix} ({(now_ms() - fix) / 1000:.1f}s old)")
    select_child(ctx, ctx.cfg.child_name)
    dev = parent_tab(ctx, "History")
    dev.tap(dev.wait_for(Sel(text="Live"), timeout=30))  # History opens on the day's replay
    dev.wait_for(Sel(text_regex=r"^Updated "), timeout=30)  # W/feature/geofence/MapText.kt:33-42


@test("refresh_reaches_child_locate_opens_map")
def locate(ctx: Context) -> None:
    """Refreshing the child's page sends commands/location and the child answers with a fix; "Places" opens the Map.

    W/feature/overview/OverviewScreen.kt: pull to refresh -> OverviewViewModel.refresh ->
    requestLocation; the "Places" tile only jumps to the Map.
    """
    nonce_before = int((ctx.fs.get(ctx.paths.locate_command) or {}).get("nonce", 0))
    fix_before = _fix_time(ctx)
    geo_fix(ctx, *AWAY)
    dev = open_child_page(ctx, ctx.cfg.child_name)
    # The "Refresh" button no longer exists: the child's page refreshes when it is pulled down
    # (PullToRefreshBox in OverviewScreen.kt; "Locate now" at the foot of the page does the same).
    # Checked on a phone: this swipe counts as a pull, and commands/location is written.
    dev.swipe(up=False)
    wait_until(lambda: int((ctx.fs.get(ctx.paths.locate_command) or {}).get("nonce", 0)) > nonce_before,
               ctx.t(20), 1.0, "the refresh to write commands/location")
    # When this times out though the command was written, read live/locationStatus: a request that
    # comes a few seconds after the phone's own once-a-minute rough fix is answered with that fix
    # (about 90 m on the emulator), and S/location/LocationPublisher.kt drops it ("rejected_low_accuracy").
    wait_until(lambda: _fix_time(ctx) > fix_before, ctx.t(60), 1.0,
               lambda: "a new live/location fix; live/locationStatus says "
                       f"{(ctx.fs.get(ctx.paths.doc + '/live/locationStatus') or {}).get('lastOutcome')!r}")
    # The "Locate" button no longer exists: the "Places" tile on the child's page (ChildCover.kt)
    # is what opens the Map now.
    dev.tap(dev.scroll_to(Sel(text="Places")))
    dev.wait_any([Sel(text="Live"), Sel(text_regex=r"^Updated ")], timeout=20)


@test("ring_reaches_child")
def ring(ctx: Context) -> None:
    """Ring from the child's page rings Okiddo Kids; "I'm okay" stops it and clears live/ring."""
    ctx.cleanup("stop ring", lambda: ctx.fs.patch(ctx.paths.ring, {"active": False}))
    dev = open_child_page(ctx, ctx.cfg.child_name)
    dev.tap(Sel(text="Ring"))
    # W/feature/home/HomeSheets.kt RingSheet: titled "Ring Emma's phone" from a child's page,
    # ready messages, a field "Or write your own", and one button that says whose phone rings.
    dev.tap(Sel(text="Or write your own"))
    dev.type_text("E2E ring test")
    dev.wait_for(Sel(text="E2E ring test"))
    # The button says the same as the title: it is the lower of the two.
    dev.tap(dev.find_all(Sel(text_regex=rf"^Ring {re.escape(ctx.cfg.child_name)}\b"))[-1])
    data = wait_until(lambda: (d := ctx.fs.get(ctx.paths.ring) or {}).get("active") is True and d,
                      ctx.t(20), 1.0, "live/ring active")
    assert data.get("message") == "E2E ring test", f"ring message not sent: {data}"
    child = ctx.child
    child.wait_for(Sel(text="Your family is ringing you"), timeout=40)
    child.wait_for(Sel(text='"E2E ring test"'))  # S/location/RingActivity.kt: the message is shown in quotes
    child.tap(Sel(text="I'm okay, stop ringing"))
    child.wait_for(Sel(text="They know you're okay"))
    wait_until(lambda: (ctx.fs.get(ctx.paths.ring) or {}).get("active") is False, ctx.t(20), 1.0, "live/ring cleared")
    child.tap(Sel(text="Done"))


def _event(ctx: Context, before: set[str], place_id: str, transition: str) -> dict | None:
    for _id, d in new_docs(ctx, ctx.paths.geofence_events, before):
        if d.get("geofenceId") == place_id and d.get("transition") == transition:
            return d
    return None


# S/location/GeofenceRegistrar.kt DWELL_DELAY_MS and GeofenceTransitionChecker.EXIT_CONFIRM_MS:
# an arrival counts after 3 min inside, a departure after 2 min beyond the edge.
DWELL_S = {"ENTER": 180, "EXIT": 120}
# Fixes only come as often as the tracking mode allows; a locate request forces one.
LOCATE_EVERY_S = 20


def _move_until(ctx: Context, point: tuple[float, float], before: set[str], place_id: str, transition: str) -> None:
    """Keeps reporting [point] (with tiny jitter), asking for fresh fixes, until the
    [transition] event appears (which takes the dwell time plus a fix or two)."""
    step = [0]
    last_locate = [0.0]

    def probe() -> dict | None:
        step[0] += 1
        jitter = (step[0] % 3) * 0.00001
        geo_fix(ctx, point[0] + jitter, point[1])
        if time.time() - last_locate[0] >= LOCATE_EVERY_S:
            last_locate[0] = time.time()
            ctx.fs.set(ctx.paths.locate_command, {"nonce": now_ms()})
        return _event(ctx, before, place_id, transition)
    wait_until(probe, ctx.t(DWELL_S[transition] + 150), 5.0, f"a {transition} geofenceEvent for the test place")


@test("geofence_arrive_and_leave_alerts")
def geofence(ctx: Context) -> None:
    """Moving into and out of a place writes ENTER/EXIT events; the bell shows "Arrived at"/"Left" (slow: ~6-9 min)."""
    name = f"E2E Place {now_ms() % 100000}"
    geo_fix(ctx, *AWAY)
    before = delete_new_docs(ctx, ctx.paths.geofence_events)
    place_id = seed_place(ctx, name, *PLACE)
    _move_until(ctx, PLACE, before, place_id, "ENTER")
    select_child(ctx, ctx.cfg.child_name)
    dev = open_bell(ctx)
    dev.wait_for(Sel(text_contains=f"arrived at {name}"), timeout=30)  # W/feature/alerts/AlertsText.kt:83
    dev.back()  # the Inbox has no Back arrow
    _move_until(ctx, AWAY, before, place_id, "EXIT")
    dev = open_bell(ctx)
    dev.wait_for(Sel(text_contains=f"Left {name}"), timeout=30)
    dev.back()  # the Inbox has no Back arrow
