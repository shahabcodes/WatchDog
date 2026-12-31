"""One child with two Okiddo Kids devices: a rule the parent sets reaches both, and they show as one child.

W/feature/kids (KidDirectory fan-out), functions/kids.js. Needs a second paired
child phone (E2E_CHILD2_SERIAL / E2E_CHILD2_UID, same parent). The two phones are
joined for the test by writing the `kid` group the mergeChildren function writes,
and separated again afterwards.
"""
from __future__ import annotations

from types import SimpleNamespace

from harness.adb import Adb
from harness.apps import expect_blocked, expect_opens, open_child_page, open_parent, parent_tab, target_app
from harness.device import Device
from harness.paths import ChildPaths
from harness.runner import Context, test
from harness.seed import keep_doc
from harness.uitree import Sel
from harness.waits import wait_until
from scenarios.one_rule import _keep_rule, _open_app_rule, _tile

BLOCKED = Sel(text_regex=r" is closed$")


def _second_phone(ctx: Context) -> tuple[Device, ChildPaths]:
    cfg = ctx.cfg
    if not cfg.child2_serial or not cfg.child2_uid:
        ctx.skip("no second child phone: set E2E_CHILD2_SERIAL and E2E_CHILD2_UID")
    adb = Adb(cfg.adb, cfg.child2_serial)
    if adb.state() != "device":
        ctx.skip(f"the second child phone ({cfg.child2_serial}) isn't running")
    paths = ChildPaths(cfg.child2_uid)
    doc = ctx.fs.get(paths.doc)
    mine = ctx.fs.get(ctx.paths.doc) or {}
    if not doc or sorted(doc.get("linkedParents") or []) != sorted(mine.get("linkedParents") or []):
        ctx.skip("the second child phone isn't paired with the same parent")
    return Device(adb, "child2", cfg.timeout_scale), paths


def _as(ctx: Context, dev: Device) -> SimpleNamespace:
    """[ctx] as the app helpers need it, acting on [dev] instead of the first child phone."""
    return SimpleNamespace(child=dev, t=ctx.t, note=ctx.note, cfg=ctx.cfg)


@test("two_phones_share_a_rule")
def shared_rule(ctx: Context) -> None:
    """Two phones joined as one child -> the parent blocks an app once -> blocked on both
    -> the parent removes the rule -> it opens on both."""
    second, paths2 = _second_phone(ctx)
    pkg, label = target_app(ctx)
    if not second.is_installed(pkg):
        ctx.skip(f"{pkg} isn't on the second child phone")
    _keep_rule(ctx, pkg)
    keep_doc(ctx, paths2.app_rule_hashed(pkg))
    keep_doc(ctx, paths2.app_rule(pkg))

    # Join the phones (what mergeChildren writes), and separate them afterwards.
    phones = [ctx.cfg.child_uid, ctx.cfg.child2_uid]
    kid = {"id": "e2e-kid", "name": ctx.cfg.child_name, "phones": phones}
    for path in (ctx.paths.doc, paths2.doc):
        ctx.cleanup(f"separate {path}", lambda p=path: ctx.fs.delete_field(p, "kid"))
        ctx.fs.patch(path, {"kid": kid})

    both = (_as(ctx, ctx.child), _as(ctx, second))
    for phone in both:
        phone.child.home()
        expect_opens(phone, pkg)
        phone.child.home()

    dev = _open_app_rule(ctx, label)
    # The "Open" switch (it was the Access row's "Blocked" choice) saves as it's tapped; the line
    # under it then says so (W/feature/usage/OpenCard.kt, RuleSentence.kt).
    switch = _tile(dev, "Open")
    assert switch.checked, f"{label} isn't open in the parent's rule before the test closes it\n{dev.describe_screen()}"
    dev.tap(switch)
    dev.wait_for(Sel(text_contains="is closed. It can't be opened at all."), timeout=20)
    dev.back()
    for phone in both:
        expect_blocked(phone, pkg, BLOCKED, timeout=60)
        phone.child.home()

    dev = _open_app_rule(ctx, label)
    dev.tap(dev.scroll_to(Sel(text="Remove every rule for this app"), max_swipes=12))
    dev.wait_for(Sel(text="Remove rule?"))
    dev.tap(dev.find_all(Sel(text_regex=r"^Remove( rule)?$"))[-1])
    wait_until(lambda: ctx.fs.get(paths2.app_rule_hashed(pkg)) is None and ctx.fs.get(paths2.app_rule(pkg)) is None,
               ctx.t(30), 1.0, "the rule to leave the second phone")
    for phone in both:
        expect_opens(phone, pkg, timeout=60)
        phone.child.home()


@test("two_phones_show_as_one_child")
def one_child(ctx: Context) -> None:
    """Two devices joined as one child -> Family shows one card for the child ("2 devices"),
    not one per device -> the child's page has their name and picture, lists each device and offers "Add another device"
    -> the child's own page has the device switch at its top (W/feature/kids/DeviceSwitch.kt)."""
    _second, paths2 = _second_phone(ctx)
    phones = [ctx.cfg.child_uid, ctx.cfg.child2_uid]
    kid = {"id": "e2e-kid", "name": ctx.cfg.child_name, "phones": phones}
    for path in (ctx.paths.doc, paths2.doc):
        ctx.cleanup(f"separate {path}", lambda p=path: ctx.fs.delete_field(p, "kid"))
        ctx.fs.patch(path, {"kid": kid})

    open_parent(ctx)
    dev = parent_tab(ctx, "Family")  # Menu -> Family (W/ui/shell/ManageChildrenScreen.kt, FamilyParts.kt)
    dev.wait_for(Sel(text="2 devices"), timeout=ctx.t(30))
    assert len(dev.find_all(Sel(text=ctx.cfg.child_name))) == 1, f"one card for the child\n{dev.describe_screen()}"
    dev.tap(Sel(text=ctx.cfg.child_name))
    dev.wait_for(Sel(text="Devices"))
    dev.wait_for(Sel(text="Rename"))
    dev.wait_for(Sel(text="Add another device"))
    dev.tap(Sel(text="How they work together"))
    dev.wait_for(Sel(text="Each device counts its own time"))
    dev.back()
    dev.back()
    # Home: the child's card opens their page, which has the switch between the two devices.
    open_child_page(ctx, ctx.cfg.child_name)
    dev.wait_for(Sel(desc="Which device"), timeout=ctx.t(20))
