"""Parent account screens (opened only; nothing is changed).

W/feature/settings/SettingsScreen.kt:126,133; W/feature/security/MfaScreen.kt;
W/feature/security/ChangePasswordScreen.kt:54-61.
"""
from __future__ import annotations

from harness.apps import TWO_STEP_ROW, open_parent_settings
from harness.runner import Context, test
from harness.uitree import Sel


@test("parent_two_factor_screen", needs=("parent",))
def two_factor(ctx: Context) -> None:
    """Settings -> Two-step sign-in opens on its first step."""
    dev = open_parent_settings(ctx)
    dev.tap(TWO_STEP_ROW)
    dev.wait_any([
        Sel(text="Turn it on"),  # W/feature/security/MfaScreen.kt: "Add a second key" / "Two-step sign-in is on"
        Sel(text="Turn it off"),
        Sel(text="Verify your email first"),
        Sel(text="Confirm your password"),
    ], timeout=20)
    dev.tap(Sel(desc="Back"))
    dev.wait_for(Sel(text="Change password"))


@test("parent_change_password_screen", needs=("parent",))
def change_password(ctx: Context) -> None:
    """Settings -> Change password shows its three fields (nothing is typed)."""
    dev = open_parent_settings(ctx)
    dev.tap(dev.scroll_to(Sel(text="Change password")))
    dev.wait_for(Sel(text="Current password"))
    dev.wait_for(Sel(text="New password again"))  # W/feature/security/ChangePasswordScreen.kt
    dev.tap(Sel(desc="Back"))
    dev.wait_for(TWO_STEP_ROW)


@test("parent_delete_account_screen", needs=("parent",))
def delete_account(ctx: Context) -> None:
    """Settings -> Delete account shows the warning and its two fields (nothing is typed or deleted)."""
    dev = open_parent_settings(ctx)
    dev.tap(dev.scroll_to(Sel(text="Delete account")))
    dev.wait_for(Sel(text="This can't be undone"))
    dev.wait_for(Sel(text="Your password"))
    dev.wait_for(Sel(text="Type DELETE to confirm"))
    dev.tap(Sel(desc="Back"))
    dev.wait_for(Sel(text="Change password"))


@test("child_supervised_notification", needs=("child",))
def supervised_notice(ctx: Context) -> None:
    """A supervised phone always shows that it is supervised (S/location/GeofenceSyncService.kt)."""
    from harness.apps import open_shield
    from harness.config import CHILD_PACKAGE
    from harness.waits import wait_until
    open_shield(ctx)
    wait_until(lambda: ctx.child.has_notification(CHILD_PACKAGE, "This phone is supervised"), ctx.t(30), 2.0,
               "Shield's 'This phone is supervised' notification")
