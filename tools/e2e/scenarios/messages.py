"""Message home and "I need help" on the child's Home (S/feature/message/MessageHome.kt).

The parent sees each as a card that slides down and a row in the Inbox
(W/feature/alerts/ArrivalsViewModel.kt, HistoryRows.kt).
"""
from __future__ import annotations

from harness.apps import child_tab, open_bell, open_shield
from harness.device import Device
from harness.runner import Context, test
from harness.seed import delete_new_docs, new_docs
from harness.uitree import Sel
from harness.waits import wait_until

from .offline import _network


def _home(ctx: Context) -> Device:
    dev = open_shield(ctx)
    child_tab(ctx, "Home")
    return dev


def _arrived(ctx: Context, before: set[str], kind: str) -> None:
    wait_until(lambda: any(d.get("kind") == kind for _id, d in new_docs(ctx, ctx.paths.messages, before)),
               ctx.t(20), 1.0, f"a {kind} message on the server")


@test("message_home_and_help_reach_the_parent")
def message_and_help(ctx: Context) -> None:
    """Child sends "I'm on my way", then asks for help -> both reach the parent's Inbox."""
    before = delete_new_docs(ctx, ctx.paths.messages)
    dev = _home(ctx)
    dev.tap(dev.scroll_to(Sel(text="Message home")))
    dev.tap(Sel(text="I'm on my way"))
    _arrived(ctx, before, "ON_MY_WAY")
    dev.wait_gone(Sel(text="I'm on my way"))
    dev.tap(dev.scroll_to(Sel(text="I need help")))
    dev.tap(Sel(text="Get help now"))
    _arrived(ctx, before, "HELP")
    parent = open_bell(ctx)
    parent.scroll_to(Sel(text="Asked for help"))
    parent.scroll_to(Sel(text="I'm on my way"))


@test("help_without_internet_can_be_tried_again", needs=("child",))
def help_offline(ctx: Context) -> None:
    """No internet: "Get help now" comes back to be pressed again, and the failed call is not sent later by itself."""
    before = delete_new_docs(ctx, ctx.paths.messages)
    dev = _home(ctx)
    ctx.cleanup("child phone back online", lambda: _network(ctx, True))
    _network(ctx, False)
    dev.tap(dev.scroll_to(Sel(text="I need help")))
    button = Sel(text="Get help now")
    dev.tap(button)
    # While it tries, the button is off; within its time limit it can be pressed again and the sheet is still up.
    wait_until(lambda: not _can_press(dev, button), ctx.t(8), 0.3, "the help button to go off while it tries")
    wait_until(lambda: _can_press(dev, button), ctx.t(25), 1.0, "the help button to work again")
    assert not new_docs(ctx, ctx.paths.messages, before), "a message arrived without internet"
    _network(ctx, True)

    def sent() -> bool:
        if dev.exists(button):
            dev.tap(button)
        return any(d.get("kind") == "HELP" for _id, d in new_docs(ctx, ctx.paths.messages, before))
    wait_until(sent, ctx.t(90), 12.0, "the call for help once the internet is back")


def _can_press(dev: Device, label: Sel) -> bool:
    """Whether the button around [label] is on: the smallest box that holds its words (the sheet is a box too)."""
    text = dev.find(label)
    if text is None:
        return False
    x, y = text.center
    boxes = [n for n in dev.dump() if n is not text and n.text != text.text
             and n.bounds[0] <= x <= n.bounds[2] and n.bounds[1] <= y <= n.bounds[3]]
    box = min(boxes, key=lambda n: (n.bounds[2] - n.bounds[0]) * (n.bounds[3] - n.bounds[1]))
    return box.clickable and box.enabled
