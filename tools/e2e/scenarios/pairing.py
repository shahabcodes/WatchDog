"""E2EE pairing: "Verify <child>'s phone" and Shield's secure code.

Parent: W/feature/overview/DashboardCards.kt (banner on the child's page, only while unverified),
W/ui/shell/VerifyConnectionScreen.kt. Child: S/feature/settings/SettingsScreen.kt.
"""
from __future__ import annotations

from harness.apps import child_tab, open_child_page, open_shield
from harness.runner import Context, test
from harness.uitree import Sel


@test("verify_phone_flow_starts", needs=("parent",))
def verify_flow(ctx: Context) -> None:
    """The "Verify Leo's phone" banner opens "Check the connection"."""
    # The banner is on the child's own page (W/feature/overview/OverviewScreen.kt), not on Home.
    dev = open_child_page(ctx, ctx.cfg.child_name)
    banner = dev.find(Sel(text=f"Verify {ctx.cfg.child_name}'s phone"))
    if banner is None:
        ctx.skip(f"no 'Verify {ctx.cfg.child_name}'s phone' banner: the phone is already verified "
                 "(the banner only shows while the key is unverified)")
    dev.tap(Sel(text="Verify"))
    # The screen asks for the camera (to scan the QR) on first use: allow it once.
    i, _node = dev.wait_any([Sel(text="Only this time"), Sel(text="Check the connection")], timeout=20)
    if i == 0:
        dev.tap(Sel(text="Only this time"))
    dev.wait_for(Sel(text="Check the connection"))
    dev.wait_for(Sel(text="Pick a screenshot of the code"))
    dev.tap(Sel(desc="Back"))


@test("child_secure_code_shows_qr", needs=("child",))
def secure_code(ctx: Context) -> None:
    """Shield: Me -> Settings -> Secure code shows the QR."""
    dev = open_shield(ctx)
    child_tab(ctx, "Me")
    dev.tap(dev.scroll_to(Sel(text="Settings")))
    dev.tap(dev.scroll_to(Sel(text="Secure code")))  # S/feature/settings/SettingsScreen.kt (the row, then its own page)
    dev.wait_for(Sel(text="Let a parent scan this"))
    dev.wait_for(Sel(desc="Secure pairing code"), timeout=30)
    dev.tap(Sel(text="Done"))


@test("verify_qr_scan_completes", needs=())
def verify_scan(ctx: Context) -> None:
    """SKIP by design: scanning the child's QR with the parent."""
    ctx.skip("the parent must scan the child's QR with the camera (needs the emulator's virtual-scene "
             "camera aimed at the other screen) or pick it from the gallery through the system photo "
             "picker; neither is reliable from adb. verify_phone_flow_starts and child_secure_code_shows_qr "
             "cover both ends.")
