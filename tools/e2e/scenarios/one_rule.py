"""A restriction added on the phone and the parent's rule for the app are one rule.

Watch Dog's app page shows what the child added in Shield as its own switch
(W/feature/usage/UsageViewModel.kt shownRules; core/model/.../ChildLock.kt
ChildLocks.shownRules, inRule). Changing or removing the app's rule there (each
change saves as it's made) removes the phone's copies, so a switch the parent
turns off is off on the phone.
"""
from __future__ import annotations

from harness.apps import (
    expect_blocked, expect_opens, open_add_restriction, open_child_rules, parent_tab, scroll_clear, select_child, target_app,
)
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
    """Watch Dog: Apps -> search -> the app's rule page (W/feature/usage/RulePage.kt), once its rule has loaded."""
    ctx.parent.launch("com.shahaabapps.watchdog")
    select_child(ctx, ctx.cfg.child_name)
    dev = parent_tab(ctx, "Apps")
    # A rule page a failed test left open shows in place of the list (the Menu stays): back to the list.
    # (The search box shows its hint, "Search Leo's apps", or the Clear button when a search was left in it:
    # W/feature/usage/AppsList.kt AppsControls.)
    search = Sel(text_regex=r"^Search (.+ )?apps$")
    listed = [search, Sel(desc_contains="Clear")]
    i, _node = dev.wait_any([*listed, Sel(desc="Back")], timeout=20)
    if i == 2:
        dev.back()
        dev.wait_any(listed)
    # A search left by an earlier test is cleared first.
    clear = dev.find(Sel(desc_contains="Clear"))
    if clear is not None:
        dev.tap(clear)
    dev.tap(search)
    dev.type_text(label)
    # The list no longer says "1 app" once it has loaded (the count shows only while rules load):
    # exactly one app is listed when one row's switch is left, the app's own
    # (W/feature/usage/AppCard.kt: each row's switch reads "<app> open").
    wait_until(lambda: [n.desc for n in dev.find_all(Sel(desc_regex=r" open$"))] == [f"{label} open"], ctx.t(20), 0.5,
               lambda: f"the search to leave only {label}\n{dev.describe_screen()}")
    # The label shows twice: in the search field, then on the app's row.
    dev.tap(dev.find_all(Sel(text=label))[-1])
    # The page shows a loader, and no controls, until the rule and the phone's restrictions are in.
    # W/feature/usage/OpenCard.kt heads the controls: its switch reads "Open", or "Closed" for an app
    # that is blocked, with "Time a day" under it. (The line "on <phone>" under the app's name is gone.)
    dev.wait_for(Sel(text="Time a day"), timeout=30)
    dev.wait_for(Sel(text_regex=r"^(Open|Closed)$"))
    return dev


def _open_safety(dev: Device) -> None:
    """Folds open "Screenshots and safety" (W/feature/usage/RulePage.kt FoldRow, RuleTiles.kt SafetyFold):
    its four tiles (Screenshots, Check pictures, No floating video, No private tabs) show only then."""
    if dev.exists(Sel(text="Check pictures")):
        return
    dev.tap(scroll_clear(dev, Sel(text="Screenshots and safety"), max_swipes=6))
    dev.wait_for(Sel(text="Check pictures"))


def _tile(dev: Device, title: str) -> Node:
    """The tile titled [title] under "Screenshots and safety": the clickable box around its name.

    Every tile is a switch now: one tap turns it on or off and saves at once; its box is
    checked when on (W/feature/usage/RuleTiles.kt SafetyTile).
    """
    _open_safety(dev)
    name = scroll_clear(dev, Sel(text=title), max_swipes=6)
    x, y = name.center
    boxes = [
        n for n in dev.dump()
        if n.clickable and n.bounds[0] <= x <= n.bounds[2] and n.bounds[1] <= y <= n.bounds[3]
    ]
    assert boxes, f"no tile around {title!r} (dimmed while the app is Blocked?)\n{dev.describe_screen()}"
    return min(boxes, key=lambda n: (n.bounds[2] - n.bounds[0]) * (n.bounds[3] - n.bounds[1]))


def _pictures_on(dev: Device) -> bool:
    """Whether the "Check pictures" tile is on (its line then reads "Suggestive too, closed 5 min"; "Not checked" otherwise)."""
    return _tile(dev, "Check pictures").checked


def _gone(ctx: Context, before: set[str], what: str) -> None:
    wait_until(lambda: not new_docs(ctx, ctx.paths.child_locks, before), ctx.t(20), 1.0, f"{what} to be deleted")


@test("phone_picture_check_is_the_parents_switch")
def picture_check_one_rule(ctx: Context) -> None:
    """Child adds "Check pictures" -> Watch Dog's tile is on -> parent switches it off -> gone on the phone."""
    pkg, label = target_app(ctx)
    _keep_rule(ctx, pkg)
    before = delete_new_docs(ctx, ctx.paths.child_locks)
    _pick_check_pictures(ctx, pkg, label, "Suggestive too", "5 min")
    doc_id = _confirm_add(ctx, before, "APP_CHECK_PICTURES")
    ctx.child.home()

    dev = _open_app_rule(ctx, label)
    # The tile is on, and the phone's level and closed time show as the rule's.
    assert _tile(dev, "Check pictures").checked, \
        f"Watch Dog shows 'Check pictures' off though the phone added it\n{dev.describe_screen()}"
    assert dev.exists(Sel(text="Suggestive too, closed 5 min")), \
        f"the tile doesn't show the phone's level and closed time\n{dev.describe_screen()}"
    # "Change how strict pictures are" opens the small box (how strict, and "Stay closed for"; that was
    # "How long closed"). The switch is no longer in it: the tile itself is the switch, and saves in one tap.
    dev.tap(scroll_clear(dev, Sel(text="Change how strict pictures are"), max_swipes=6))
    dev.wait_for(Sel(text="Stay closed for"))
    dev.back()  # closes the box without saving
    dev.wait_gone(Sel(text="Stay closed for"))
    dev.tap(_tile(dev, "Check pictures"))
    wait_until(lambda: not _pictures_on(dev), ctx.t(20), 1.0, "the tile to turn off")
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
    child.tap(Sel(text="Close an app"))
    child.tap(Sel(text="Search apps"))
    child.type_text(label)
    child.tap(Sel(text=pkg), timeout=20)
    child.tap(Sel(text="Add it"))  # the rule's page; the confirm sheet follows
    child.wait_for(Sel(text_regex=r"^Block .+\?$"))
    doc_id = _confirm_add(ctx, before, "APP_BLOCK")
    expect_blocked(ctx, pkg, Sel(text_regex=r" is closed$"))

    dev = _open_app_rule(ctx, label)
    dev.tap(scroll_clear(dev, Sel(text="Remove every rule for this app"), max_swipes=12))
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
    child.tap(child.scroll_to(Sel(text="No floating video")))
    child.tap(Sel(text="Search apps"))
    child.type_text(label)
    child.tap(Sel(text=pkg), timeout=20)
    child.tap(Sel(text="Add it"))  # the rule's page; the confirm sheet follows
    child.wait_for(Sel(text_regex=r"^Turn off .+'s floating player\?$"))
    second = _confirm_add(ctx, before | {first}, "APP_NO_FLOATING")
    child.home()

    dev = _open_app_rule(ctx, label)
    floating = _tile(dev, "No floating video")
    assert floating.checked, f"'No floating video' shows off\n{dev.describe_screen()}"
    assert _pictures_on(dev), f"'Check pictures' shows off\n{dev.describe_screen()}"
    # One tap switches the tile off, and the change saves at once (there is no Save).
    dev.tap(_tile(dev, "No floating video"))
    wait_until(lambda: not _tile(dev, "No floating video").checked, ctx.t(10), 1.0, "'No floating video' to turn off")
    assert _pictures_on(dev), f"'Check pictures' shows off\n{dev.describe_screen()}"
    _gone(ctx, before, f"childLocks {first} and {second}")
    dev.back()

    # The parent's own rule now carries the picture check: Watch Dog still shows it on.
    dev = _open_app_rule(ctx, label)
    assert _pictures_on(dev), f"the picture check was lost on save\n{dev.describe_screen()}"
    assert not _tile(dev, "No floating video").checked, "'No floating video' came back"
    dev.back()


@test("phone_set_hours_show_on_the_apps_rule")
def set_hours_on_the_rule(ctx: Context) -> None:
    """Child blocks an app at set hours -> the app's rule in Watch Dog says so -> "Remove these hours" removes them."""
    pkg, label = target_app(ctx)
    _keep_rule(ctx, pkg)
    before = delete_new_docs(ctx, ctx.paths.child_locks)
    child = open_add_restriction(ctx)
    child.tap(child.scroll_to(Sel(text="Set hours for an app")))
    child.tap(Sel(text="Search apps"))
    child.type_text(label)
    child.tap(Sel(text=pkg), timeout=20)
    child.tap(Sel(text="Close on"))
    child.tap(Sel(text="Add it"))  # the rule's page; the confirm sheet follows
    child.wait_for(Sel(text_regex=r"^Block .+ at set hours\?$"))
    doc_id = _confirm_add(ctx, before, "APP_HOURS")
    child.home()

    dev = _open_app_rule(ctx, label)
    dev.scroll_to(Sel(text="Hours added on the phone"), max_swipes=12)
    dev.tap(scroll_clear(dev, Sel(text="Remove these hours"), max_swipes=12))
    _gone(ctx, before, f"childLocks/{doc_id}")
    wait_until(lambda: not dev.exists(Sel(text="Hours added on the phone")), ctx.t(10), 1.0, "the phone hours banner to go")
    dev.back()
