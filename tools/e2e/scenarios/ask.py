"""Asks: block screen -> request -> parent answers in the bell -> child sees it.

Child texts: S/enforcement/BlockText.kt, BlockContent.kt:108,126, S/feature/ask/NotNowNotifier.kt.
Parent texts: W/feature/alerts/RequestCard.kt, W/feature/alerts/AlertsText.kt askLine (a waiting ask reads
"Emma asks to open Calendar"; W/messaging/AskText.kt cardTitle, "Calendar — unlock", is only its row once answered).
"""
from __future__ import annotations

import re
from typing import Any

from harness.apps import expect_blocked, expect_opens, open_bell, select_child, target_app
from harness.config import CHILD_PACKAGE
from harness.runner import Context, test
from harness.seed import delete_new_docs, new_docs, seed_ask, seed_rule
from harness.uitree import Sel, nearest_below
from harness.waits import now_ms, wait_until


def _ask_from_block_screen(ctx: Context, pkg: str, label: str) -> tuple[str, dict[str, Any]]:
    """Blocks [pkg], taps "Ask to open it", returns the new PENDING request."""
    before = delete_new_docs(ctx, ctx.paths.requests)
    seed_rule(ctx, pkg, label, blocked=True)
    expect_blocked(ctx, pkg, Sel(text=f"{label} is closed"))
    ctx.child.tap(Sel(text="Ask to open it"))
    # S/enforcement/BlockContent.kt: the waiting status replaces the asks until an answer.
    ctx.child.wait_for(Sel(text="Sent to your parents"))
    ctx.child.wait_for(Sel(text="Cancel"))

    def pending() -> tuple[str, dict[str, Any]] | None:
        for doc_id, d in new_docs(ctx, ctx.paths.requests, before):
            if d.get("appPackage") == pkg and d.get("status") == "PENDING":
                return doc_id, d
        return None
    doc_id, data = wait_until(pending, ctx.t(20), 1.0, f"a PENDING request for {pkg}")
    assert data.get("kind") == "UNLOCK_APP", f"block screen should ask UNLOCK_APP, got {data.get('kind')}"
    return doc_id, data


def _answer_in_bell(ctx: Context, label: str, button: Sel) -> None:
    """Opens the Inbox and taps [button] on the waiting card that reads "<child> asks to open <label>"."""
    select_child(ctx, ctx.cfg.child_name)
    dev = open_bell(ctx)
    sentence = Sel(text_regex=rf"^.+ asks to open {re.escape(label)}$")
    # The waiting card's approve button ("Allow 30 min") shows that the ask has arrived.
    i, title = dev.wait_any([sentence, Sel(text_regex=r"^Allow ")], timeout=30)
    if i == 1:
        # The Inbox opens with the card's face and sentence above the top of its list, only the two
        # buttons showing (W/feature/alerts/AlertsScreen.kt: the asks are put in above what the list
        # already shows). Pull the list down to read it, and say so in the report.
        ctx.note("app fault: the Inbox opened with the waiting ask's sentence scrolled out of sight "
                 "(only 'Not now' / 'Allow' showed); the list was pulled down to read it")
        dev.swipe(up=False)
        title = dev.wait_for(sentence)
    target = nearest_below(dev.find_all(button), title)
    assert target is not None, f"no {button} under the {label!r} card\n{dev.describe_screen()}"
    dev.tap(target)


def _status(ctx: Context, doc_id: str) -> dict[str, Any]:
    return ctx.fs.get(f"{ctx.paths.requests}/{doc_id}") or {}


@test("ask_approve_opens_app_until_grant_ends")
def ask_approve(ctx: Context) -> None:
    """Ask -> parent approves -> the app opens on the child; blocked again once the grant ends."""
    pkg, label = target_app(ctx)
    doc_id, _ = _ask_from_block_screen(ctx, pkg, label)
    _answer_in_bell(ctx, label, Sel(text_regex=r"^Allow"))
    data = wait_until(lambda: (d := _status(ctx, doc_id)).get("status") == "APPROVED" and d, ctx.t(20), 1.0,
                      "the request to be APPROVED")
    ctx.note(f"approved, grantUntilMillis={data.get('grantUntilMillis')}")
    # BlockActivity.watchAnswers reopens the app as soon as the approval lands.
    ctx.child.wait_top(pkg, timeout=30)
    # End the grant early instead of waiting the full hour.
    ctx.fs.patch(f"{ctx.paths.requests}/{doc_id}", {"grantUntilMillis": now_ms() + 5_000})
    ctx.child.home()
    expect_blocked(ctx, pkg, Sel(text=f"{label} is closed"), timeout=90)


@test("ask_not_now_shows_kind_note")
def ask_not_now(ctx: Context) -> None:
    """Ask -> parent taps "Not now" -> the block screen and a notification say so kindly."""
    pkg, label = target_app(ctx)
    doc_id, _ = _ask_from_block_screen(ctx, pkg, label)
    _answer_in_bell(ctx, label, Sel(text="Not now"))
    wait_until(lambda: _status(ctx, doc_id).get("status") == "DENIED", ctx.t(30), 1.0, "the request to be DENIED")
    ctx.child.wait_for(Sel(text="Not right now"), timeout=20)
    wait_until(lambda: ctx.child.has_notification(CHILD_PACKAGE, "Not right now"), ctx.t(20), 1.0,
               "Shield's 'Not right now' notification")


@test("grant_lets_app_through_until_rule_changes", needs=("child",))
def seeded_grant(ctx: Context) -> None:
    """An approved unlock lets a blocked app open; a newer rule change voids it (GrantWindows.appAllowed)."""
    pkg, label = target_app(ctx)
    delete_new_docs(ctx, ctx.paths.requests)
    seed_rule(ctx, pkg, label, blocked=True)
    seed_ask(ctx, "UNLOCK_APP", pkg, label, status="APPROVED", grant_until=now_ms() + 10 * 60_000)
    expect_opens(ctx, pkg)
    ctx.fs.patch(ctx.paths.app_rule(pkg), {"updatedAtMillis": now_ms() + 1_000})
    ctx.child.home()
    expect_blocked(ctx, pkg, Sel(text=f"{label} is closed"))
