"""Restrictions the child adds on Shield, which only the parent can remove.

Child: S/feature/rules/AddRestrictionScreen.kt, AddRestrictionParts.kt; texts from
core/model/.../ChildLock.kt describe(). Parent: W/feature/childlocks/ChildLocksScreen.kt ("Emma's own rules"),
reached from the Rules page's row "N restriction(s) added in Okiddo Kids" (W/feature/overview/OverviewText.kt).
"""
from __future__ import annotations

from typing import Any

from harness.apps import expect_blocked, expect_opens, open_add_restriction, parent_tab, scroll_clear, select_child, target_app
from harness.device import Device
from harness.runner import Context, test
from harness.seed import delete_new_docs, new_docs
from harness.uitree import Sel, nearest_below
from harness.waits import wait_until


def _confirm_add(ctx: Context, before: set[str], kind: str) -> str:
    """Taps "Add it" in the confirm sheet and returns the new childLocks doc id.

    The rule's own page has an "Add it" too, so this waits for the sheet's words and takes the last one.
    """
    ctx.child.wait_for(Sel(text_contains="undo this on this phone"))
    ctx.child.tap(ctx.child.find_all(Sel(text="Add it"))[-1])

    def created() -> str | None:
        for doc_id, d in new_docs(ctx, ctx.paths.child_locks, before):
            if d.get("kind") == kind:
                return doc_id
        return None
    doc_id = wait_until(created, ctx.t(20), 1.0, f"a new {kind} childLocks doc")
    data: dict[str, Any] = ctx.fs.get(f"{ctx.paths.child_locks}/{doc_id}") or {}
    assert data.get("enc") is True and data.get("e"), f"child lock {doc_id} isn't sealed: {sorted(data)}"
    return doc_id


def _open_added_on_phone(ctx: Context) -> Device:
    # The row is on the child's Rules page now (Menu -> Rules; W/feature/overview/RulesScreen.kt,
    # OverviewItems.kt PhoneLocksSection), not on the child's own page.
    select_child(ctx, ctx.cfg.child_name)
    dev = parent_tab(ctx, "Rules")
    dev.wait_for(Sel(desc=f"{ctx.cfg.child_name}'s rules"))
    dev.tap(scroll_clear(dev, Sel(text_regex=r"restrictions? added in Okiddo Kids$"), max_swipes=10))
    # The page is titled with the child's name now ("Emma's own rules"; it was "Added on the phone").
    dev.wait_for(Sel(text_regex=r"'s own rules$"))
    return dev


def _parent_removes(ctx: Context, title: Sel, doc_id: str) -> None:
    dev = _open_added_on_phone(ctx)
    row = dev.scroll_to(title)
    button = nearest_below(dev.find_all(Sel(text="Remove")), row)
    assert button is not None, f"no Remove button under {title}\n{dev.describe_screen()}"
    dev.tap(button)
    dev.wait_for(Sel(text_regex=r'^Remove ".*"\?$'))
    dev.tap(dev.find_all(Sel(text="Remove"))[-1])
    wait_until(lambda: ctx.fs.get(f"{ctx.paths.child_locks}/{doc_id}") is None, ctx.t(20), 1.0,
               f"childLocks/{doc_id} to be deleted")
    dev.tap(Sel(desc="Back"))


@test("child_adds_app_block_parent_removes")
def child_block(ctx: Context) -> None:
    """Child blocks an app on Shield -> sealed childLocks doc + app blocked -> parent removes it."""
    pkg, label = target_app(ctx)
    before = delete_new_docs(ctx, ctx.paths.child_locks)
    dev = open_add_restriction(ctx)
    dev.tap(Sel(text="Close an app"))
    dev.tap(Sel(text="Search apps"))
    dev.type_text(label)
    dev.tap(Sel(text=pkg), timeout=20)  # a searched row shows the package under the label
    dev.tap(Sel(text="Add it"))  # the rule's page; the confirm sheet follows
    dialog = dev.wait_for(Sel(text_regex=r"^Block .+\?$"))
    real_label = dialog.text[len("Block "):-1]
    doc_id = _confirm_add(ctx, before, "APP_BLOCK")
    ctx.note(f"childLocks/{doc_id} for {real_label}")
    expect_blocked(ctx, pkg, Sel(text_regex=r" is closed$"))
    _parent_removes(ctx, Sel(text=f"Block {real_label}"), doc_id)
    ctx.child.home()
    expect_opens(ctx, pkg)


@test("child_turns_off_floating_player_parent_removes")
def child_no_floating(ctx: Context) -> None:
    """Child turns off an app's floating player -> sealed doc, app still opens -> parent removes it."""
    pkg, label = target_app(ctx)
    before = delete_new_docs(ctx, ctx.paths.child_locks)
    dev = open_add_restriction(ctx)
    dev.tap(dev.scroll_to(Sel(text="No floating video")))
    dev.tap(Sel(text="Search apps"))
    dev.type_text(label)
    dev.tap(Sel(text=pkg), timeout=20)
    dev.tap(Sel(text="Add it"))
    dialog = dev.wait_for(Sel(text_regex=r"^Turn off .+'s floating player\?$"))
    title = dialog.text[:-1]
    doc_id = _confirm_add(ctx, before, "APP_NO_FLOATING")
    ctx.note(f"childLocks/{doc_id}: {title}")
    # Only the floating player goes: full screen keeps working.
    ctx.child.home()
    expect_opens(ctx, pkg)
    _parent_removes(ctx, Sel(text=title), doc_id)


@test("child_turns_on_check_pictures_parent_removes")
def child_check_pictures(ctx: Context) -> None:
    """Child turns on "Check pictures" for an app -> sealed doc, app still opens -> parent removes it."""
    pkg, label = target_app(ctx)
    before = delete_new_docs(ctx, ctx.paths.child_locks)
    dev = open_add_restriction(ctx)
    dev.tap(dev.scroll_to(Sel(text="Check pictures in an app")))
    dev.tap(Sel(text="Search apps"))
    dev.type_text(label)
    dev.tap(Sel(text=pkg), timeout=20)
    dev.tap(Sel(text="Suggestive too"))
    dev.tap(Sel(desc="5 min"))  # the chip reads "5"
    dev.tap(Sel(text="Add it"))
    dialog = dev.wait_for(Sel(text_regex=r"^Check pictures in .+\?$"))
    title = dialog.text[:-1]
    doc_id = _confirm_add(ctx, before, "APP_CHECK_PICTURES")
    ctx.note(f"childLocks/{doc_id}: {title}")
    ctx.child.home()
    expect_opens(ctx, pkg)
    _parent_removes(ctx, Sel(text=title), doc_id)


def _pick_check_pictures(ctx: Context, pkg: str, label: str, level: str, minutes: str) -> None:
    dev = open_add_restriction(ctx)
    dev.tap(dev.scroll_to(Sel(text="Check pictures in an app")))
    dev.tap(Sel(text="Search apps"))
    dev.type_text(label)
    dev.tap(Sel(text=pkg), timeout=20)
    dev.tap(Sel(text=level))
    dev.tap(Sel(desc=minutes))
    dev.tap(Sel(text="Add it"))


@test("child_adds_check_pictures_twice_one_row")
def child_check_pictures_twice(ctx: Context) -> None:
    """A stricter "Check pictures" for the same app joins the first: one row, removed as one.

    core/model/.../ChildLock.kt rows(), covered(). The same or a weaker one is not added.
    """
    pkg, label = target_app(ctx)
    before = delete_new_docs(ctx, ctx.paths.child_locks)
    dev = ctx.child
    _pick_check_pictures(ctx, pkg, label, "Explicit only", "1 min")
    first = _confirm_add(ctx, before, "APP_CHECK_PICTURES")
    _pick_check_pictures(ctx, pkg, label, "Suggestive too", "5 min")
    second = _confirm_add(ctx, before | {first}, "APP_CHECK_PICTURES")
    # Shield lists it once, as the stricter.
    title = Sel(text_regex=r"^Check pictures in .+$")
    dev.scroll_to(Sel(text="Suggestive too: closed for 5 min after a picture"))
    assert len(dev.find_all(title)) == 1, f"two rows for one app\n{dev.describe_screen()}"
    # The same again changes nothing, so it isn't added.
    _pick_check_pictures(ctx, pkg, label, "Explicit only", "1 min")
    dev.wait_for(Sel(text="Already on"))
    dev.tap(Sel(text="OK"))
    assert len(new_docs(ctx, ctx.paths.child_locks, before)) == 2, "a third restriction was saved"
    dev.home()
    # Watch Dog shows one row; removing it removes both.
    parent = _open_added_on_phone(ctx)
    row = parent.scroll_to(title)
    assert len(parent.find_all(title)) == 1, f"two rows in Watch Dog\n{parent.describe_screen()}"
    parent.tap(nearest_below(parent.find_all(Sel(text="Remove")), row))
    parent.wait_for(Sel(text_regex=r'^Remove ".*"\?$'))
    parent.tap(parent.find_all(Sel(text="Remove"))[-1])
    wait_until(lambda: not new_docs(ctx, ctx.paths.child_locks, before), ctx.t(20), 1.0,
               f"childLocks {first} and {second} to be deleted")
    parent.tap(Sel(desc="Back"))


@test("child_adds_focus_time_parent_removes")
def child_focus(ctx: Context) -> None:
    """Child adds a School focus time -> QUIET_TIME doc -> listed for the parent -> removed."""
    before = delete_new_docs(ctx, ctx.paths.child_locks)
    dev = open_add_restriction(ctx)
    dev.tap(dev.scroll_to(Sel(text="Quiet time")))  # below the app rows
    dev.tap(Sel(text="School"))
    dev.tap(Sel(text_regex=r"^Rest from "))  # the button spells out the time
    dev.wait_for(Sel(text="School?"))
    doc_id = _confirm_add(ctx, before, "QUIET_TIME")
    _parent_removes(ctx, Sel(text="School"), doc_id)


@test("child_adds_set_hours_parent_removes")
def child_set_hours(ctx: Context) -> None:
    """Child blocks an app at set hours -> sealed APP_HOURS doc -> Watch Dog lists it under
    the child's own rules (set hours are not a switch on the app's rule) -> parent removes it."""
    pkg, label = target_app(ctx)
    before = delete_new_docs(ctx, ctx.paths.child_locks)
    dev = open_add_restriction(ctx)
    dev.tap(dev.scroll_to(Sel(text="Set hours for an app")))
    dev.tap(Sel(text="Search apps"))
    dev.type_text(label)
    dev.tap(Sel(text=pkg), timeout=20)
    dev.tap(Sel(text="Close on"))
    dev.tap(Sel(text="Add it"))
    dev.wait_for(Sel(text_regex=r"^Block .+ at set hours\?$"))
    doc_id = _confirm_add(ctx, before, "APP_HOURS")
    _parent_removes(ctx, Sel(text_regex=r"^Block .+ at set hours$"), doc_id)
