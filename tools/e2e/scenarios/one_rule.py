"""A restriction added on the phone and the parent's rule for the app are one rule.

Watch Dog's app screen shows what the child added in Shield as its own switch
(W/feature/usage/UsageViewModel.kt shownRules; core/model/.../ChildLock.kt
ChildLocks.shownRules, inRule). Saving or removing the app's rule there removes
the phone's copies, so a switch the parent turns off is off on the phone.
"""
from __future__ import annotations

from harness.apps import expect_blocked, expect_opens, open_add_restriction, open_child_rules, parent_tab, select_child, target_app
from harness.device import Device
from harness.runner import Context, test
from harness.seed import delete_new_docs, keep_doc, new_docs
from harness.uitree import Node, Sel
from harness.waits import wait_until

from .child_locks import _confirm_add, _pick_check_pictures


def _keep_rule(ctx: Context, pkg: str) -> None:
    """The app's rule docs come back as they were after the test (the parent saves one here)."""
    keep_doc(ctx, ctx.paths.app_rule_hashed(pkg))
    keep_doc(ctx, ctx.paths.app_rule(pkg))


def _open_app_rule(ctx: Context, label: str) -> Device:
    """Watch Dog: Apps -> search -> the app's rule sheet."""
    # A rule sheet a failed test left open would hide the tabs.
    ctx.parent.launch("com.shahaabapps.watchdog")
    for _ in range(3):
        _i, node = ctx.parent.wait_any([Sel(desc="Close sheet"), Sel(any_text="Dashboard")], timeout=20)
        if node.desc != "Close sheet":
            break
        ctx.parent.back()
        discard = ctx.parent.find(Sel(text="Discard"))
        if discard is not None:
            ctx.parent.tap(discard)
    select_child(ctx, ctx.cfg.child_name)
    dev = parent_tab(ctx, "Apps")
    # A search left by an earlier test is cleared first.
    clear = dev.find(Sel(desc_contains="Clear"))
    if clear is not None:
        dev.tap(clear)
    dev.tap(Sel(text="Search apps"))
    dev.type_text(label)
    dev.wait_for(Sel(text="1 app"), timeout=20)
    # The label shows twice: in the search field, then on the app's row.
    dev.tap(dev.find_all(Sel(text=label))[-1])
    dev.wait_for(Sel(text_regex=r"^on .+"))
    return dev


def _switch(dev: Device, title: str) -> Node:
    """The switch on the row titled [title], scrolled into view."""
    row = dev.scroll_to(Sel(text=title), max_swipes=12)
    nodes = dev.dump()
    width, height = max(n.bounds[2] for n in nodes), max(n.bounds[3] for n in nodes)
    if row.center[1] > height * 0.7:
        # The switch sits below its title: bring the whole row clear of the bottom edge.
        dev.adb.shell(f"input swipe {width // 2} {int(height * 0.7)} {width // 2} {int(height * 0.4)} 400")
        row = dev.wait_for(Sel(text=title))
    ry = row.center[1]
    # A Compose switch has no text: the clickable element at the row's right end.
    switches = [
        n for n in dev.dump()
        if n.clickable and not n.label and n.center[0] > width * 0.6 and abs(n.center[1] - ry) < 300
        and (n.bounds[2] - n.bounds[0]) < width * 0.3
    ]
    assert switches, f"no switch beside {title!r}\n{dev.describe_screen()}"
    return min(switches, key=lambda n: abs(n.center[1] - ry))


def _save(dev: Device) -> None:
    dev.tap(dev.scroll_to(Sel(text="Save"), max_swipes=12))
    dev.wait_gone(Sel(text="Save"), timeout=20)


def _gone(ctx: Context, before: set[str], what: str) -> None:
    wait_until(lambda: not new_docs(ctx, ctx.paths.child_locks, before), ctx.t(20), 1.0, f"{what} to be deleted")


@test("phone_picture_check_is_the_parents_switch")
def picture_check_one_rule(ctx: Context) -> None:
    """Child adds "Check pictures" -> Watch Dog's switch is on -> parent switches it off -> gone on the phone."""
    pkg, label = target_app(ctx)
    _keep_rule(ctx, pkg)
    before = delete_new_docs(ctx, ctx.paths.child_locks)
    _pick_check_pictures(ctx, pkg, label, "Suggestive too", "5 min")
    doc_id = _confirm_add(ctx, before, "APP_CHECK_PICTURES")
    ctx.child.home()

    dev = _open_app_rule(ctx, label)
    switch = _switch(dev, "Check pictures")
    assert switch.checked, f"Watch Dog shows 'Check pictures' off though the phone added it\n{dev.describe_screen()}"
    # The phone's level and closed time show as the rule's.
    dev.scroll_to(Sel(text="Keep it closed for"), max_swipes=6)
    dev.tap(_switch(dev, "Check pictures"))
    assert not _switch(dev, "Check pictures").checked, "the switch didn't turn off"
    _save(dev)
    _gone(ctx, before, f"childLocks/{doc_id}")

    child = open_child_rules(ctx)
    wait_until(lambda: not child.exists(Sel(text_regex=r"^Check pictures in .+$")), ctx.t(20), 1.0,
               "Shield to stop listing the picture check")
    child.home()


@test("phone_block_goes_with_remove_rule")
def block_one_rule(ctx: Context) -> None:
    """Child blocks an app -> Watch Dog shows it blocked -> "Remove rule" -> the app opens again."""
    pkg, label = target_app(ctx)
    _keep_rule(ctx, pkg)
    before = delete_new_docs(ctx, ctx.paths.child_locks)
    child = open_add_restriction(ctx)
    child.tap(Sel(text="Block an app"))
    child.tap(Sel(text="Search apps"))
    child.type_text(label)
    child.tap(Sel(text=pkg), timeout=20)
    child.wait_for(Sel(text_regex=r"^Block .+\?$"))
    doc_id = _confirm_add(ctx, before, "APP_BLOCK")
    expect_blocked(ctx, pkg, Sel(text_contains="is off for now"))

    dev = _open_app_rule(ctx, label)
    dev.tap(dev.scroll_to(Sel(text="Remove rule"), max_swipes=12))
    dev.wait_for(Sel(text="Remove rule?"))
    dev.tap(dev.find_all(Sel(text_regex=r"^Remove( rule)?$"))[-1])
    _gone(ctx, before, f"childLocks/{doc_id}")
    ctx.child.home()
    expect_opens(ctx, pkg)


@test("parent_keeps_the_rest_of_a_phone_rule")
def keep_the_rest(ctx: Context) -> None:
    """Child adds a picture check and "no floating player"; the parent switches one off.

    Both of the phone's copies go, and the one left on stays, now as the parent's rule.
    """
    pkg, label = target_app(ctx)
    _keep_rule(ctx, pkg)
    before = delete_new_docs(ctx, ctx.paths.child_locks)
    _pick_check_pictures(ctx, pkg, label, "Explicit only", "1 min")
    first = _confirm_add(ctx, before, "APP_CHECK_PICTURES")
    child = open_add_restriction(ctx)
    child.tap(child.scroll_to(Sel(text="Turn off an app's floating player")))
    child.tap(Sel(text="Search apps"))
    child.type_text(label)
    child.tap(Sel(text=pkg), timeout=20)
    child.wait_for(Sel(text_regex=r"^Turn off .+'s floating player\?$"))
    second = _confirm_add(ctx, before | {first}, "APP_NO_FLOATING")
    child.home()

    dev = _open_app_rule(ctx, label)
    floating = _switch(dev, "No floating player")
    assert floating.checked, f"'No floating player' shows off\n{dev.describe_screen()}"
    dev.tap(floating)
    assert not _switch(dev, "No floating player").checked, f"'No floating player' didn't turn off\n{dev.describe_screen()}"
    assert _switch(dev, "Check pictures").checked, f"'Check pictures' shows off\n{dev.describe_screen()}"
    _save(dev)
    _gone(ctx, before, f"childLocks {first} and {second}")

    # The parent's own rule now carries the picture check: Watch Dog still shows it on.
    dev = _open_app_rule(ctx, label)
    assert _switch(dev, "Check pictures").checked, f"the picture check was lost on save\n{dev.describe_screen()}"
    assert not _switch(dev, "No floating player").checked, "'No floating player' came back"
    dev.back()
