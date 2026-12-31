"""On-demand screenshots from the child's screen page ("Emma's screen").

The page is opened with "See all" in the "Screenshots" section of a child's own page
(W/feature/screenshot/ScreenshotSection.kt -> W/feature/watch/WatchShotsScreen.kt); its button
"See the screen now" asks for one, and the ones asked for are listed first ("Taken by you").
(The "See screen" tile on the child's page asks for one too, and scrolls to that section.)
Parent: W/feature/watch/WatchShotsScreen.kt, W/feature/screenshot/ScreenshotViewer.kt, ScreenshotViewModel.kt.
Child: S/enforcement/RemoteScreenshots.kt writes commands/screenshotStatus.
Watch Dog downloads each shot and then deletes its Firestore doc, so arrival is
asserted through the status doc and the parent's thumbnails.
"""
from __future__ import annotations

import re
from typing import Any

from harness.apps import open_child_page
from harness.device import Device
from harness.runner import Context, test
from harness.uitree import Sel
from harness.waits import wait_until

# W/feature/watch/WatchShotsScreen.kt SeeNow: it reads "Looking at the screen" while one is on its way.
CAPTURE = Sel(text="See the screen now")
# W/feature/watch/WatchShotsScreen.kt MineRow: "Screenshot from <day and time>".
THUMB = Sel(desc_regex=r"^Screenshot from ")
ERROR = Sel(text_contains="Couldn't")
# W/feature/screenshot/ScreenshotViewer.kt: the picture, full screen.
VIEWER = Sel(desc="Next screenshot")
# The floating Menu pill covers the bottom of the screen: a thumbnail must end above this share of it.
BAR_CLEAR = 0.8


def _status(ctx: Context) -> dict[str, Any]:
    return ctx.fs.get(ctx.paths.screenshot_status) or {}


def _open_screen_section(ctx: Context) -> Device:
    # The "Screenshots" section is on the child's own page (W/feature/overview/OverviewScreen.kt), below
    # its tiles; its "See all" opens the page with the button and every screenshot.
    dev = open_child_page(ctx, ctx.cfg.child_name)
    for _ in range(3):
        label = dev.scroll_to(Sel(text="Screenshots"), max_swipes=10)
        # Other sections have a "See all" too: the section's own is the one on its label's line.
        links = [n for n in dev.find_all(Sel(text="See all")) if abs(n.center[1] - label.center[1]) < 60]
        _, height = dev.screen_size()
        if links and links[0].center[1] <= height * BAR_CLEAR:
            dev.tap(links[0])
            break
        dev.swipe(up=True)  # under the floating Menu pill: bring it up
    else:
        raise AssertionError(f"no 'See all' beside 'Screenshots' on the child's page\n{dev.describe_screen()}")
    dev.wait_for(CAPTURE)
    return dev


def _capture(ctx: Context, dev: Device) -> int:
    """Taps Capture; waits for the child's "ok" status and the parent going idle. Returns atMillis."""
    previous = int(_status(ctx).get("atMillis", 0))
    dev.tap(dev.scroll_to(CAPTURE))

    def finished() -> dict[str, Any] | None:
        s = _status(ctx)
        newer = int(s.get("atMillis", 0)) > previous
        return s if newer and not str(s.get("status", "")).startswith("capturing") else None
    status = wait_until(finished, ctx.t(60), 1.0, "a new commands/screenshotStatus after the request")
    assert str(status.get("status", "")).startswith("ok"), f"capture failed on the child: {status}"
    # The picture opens by itself, over the page with the button (W/feature/watch/WatchShotsScreen.kt).
    i, _ = dev.wait_any([VIEWER, ERROR], timeout=60)
    assert i == 0, f"Watch Dog shows an error after capture:\n{dev.describe_screen()}"
    dev.back()
    dev.wait_for(CAPTURE)
    return int(status["atMillis"])


@test("screenshot_on_demand_arrives")
def on_demand(ctx: Context) -> None:
    """Capture -> the child uploads a screenshot -> a thumbnail appears on the parent."""
    ctx.child.home()
    dev = _open_screen_section(ctx)
    _capture(ctx, dev)
    _thumb(dev)


@test("screenshot_back_to_back")
def back_to_back(ctx: Context) -> None:
    """Two captures one right after the other both succeed (regression: 44a544f)."""
    ctx.child.home()
    dev = _open_screen_section(ctx)
    first = _capture(ctx, dev)
    second = _capture(ctx, dev)
    assert second > first, f"the second capture reused the first one (status atMillis {first} -> {second})"
    ctx.note(f"captures {second - first} ms apart")


def _thumb(dev: Device, timeout: float = 30):
    """The newest thumbnail; the row sits under Capture, so scroll it into view first,
    clear of the floating Menu pill (a tap on a thumbnail under the old tab bar hit "Dashboard")."""
    if not dev.exists(THUMB):
        dev.swipe(up=True)
    node = dev.wait_for(THUMB, timeout=timeout)
    for _ in range(3):
        _, height = dev.screen_size()
        if node.bounds[3] <= height * BAR_CLEAR:
            break
        dev.swipe(up=True)
        node = dev.wait_for(THUMB, timeout=timeout)
    return node


def _viewer_total(dev: Device) -> int:
    # W/feature/screenshot/ScreenshotViewer.kt PageStepper: "1 of 4" (it was "1 / 4").
    node = dev.wait_for(Sel(text_regex=r"^\d+ of \d+$"))
    return int(re.search(r" of (\d+)$", node.text).group(1))  # type: ignore[union-attr]


@test("screenshot_delete_with_confirm")
def delete_one(ctx: Context) -> None:
    """Viewer -> Delete -> "Delete this screenshot?" -> Delete removes exactly one."""
    ctx.child.home()
    dev = _open_screen_section(ctx)
    if not dev.exists(THUMB):
        dev.swipe(up=True)
    if not dev.exists(THUMB):
        _capture(ctx, dev)
    dev.tap(_thumb(dev))
    total = _viewer_total(dev)
    dev.tap(Sel(text="Delete"))  # the viewer's action: an icon with its name under it
    dev.wait_for(Sel(text="Delete this screenshot?"))
    hits = dev.find_all(Sel(text="Delete"))
    assert hits, "no Delete button in the confirm dialog"
    dev.tap(hits[-1])
    dev.wait_gone(Sel(text="Delete this screenshot?"))
    if total > 1:
        wait_until(lambda: _viewer_total(dev) == total - 1, 10, 0.5, f"viewer to show {total - 1} shots")
        dev.tap(Sel(desc="Back"))  # the viewer's arrow (it was "Close")
    else:
        dev.wait_gone(Sel(text_regex=r"^\d+ of \d+$"))  # the viewer closed (the page under it has a "Back" too)
