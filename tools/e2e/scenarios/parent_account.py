"""Parent account screens (opened only; nothing is changed).

W/feature/settings/SettingsScreen.kt:126,133; W/feature/security/MfaScreen.kt;
W/feature/security/ChangePasswordScreen.kt:54-61.
"""
from __future__ import annotations

from harness.apps import open_parent_settings
from harness.runner import Context, test
from harness.uitree import Sel


@test("parent_two_factor_screen", needs=("parent",))
def two_factor(ctx: Context) -> None:
    """Settings -> Two-factor authentication opens on its first step."""
    dev = open_parent_settings(ctx)
    dev.tap(Sel(text="Two-factor authentication"))
    dev.wait_any([
        Sel(text="Turn on"),
        Sel(text="Turn off two-factor authentication"),
        Sel(text="Verify your email first"),
        Sel(text="Confirm your password"),
    ], timeout=20)
    dev.tap(Sel(desc="Back"))
    dev.wait_for(Sel(text="Change password"))


@test("parent_change_password_screen", needs=("parent",))
def change_password(ctx: Context) -> None:
    """Settings -> Change password shows its three fields (nothing is typed)."""
    dev = open_parent_settings(ctx)
    dev.tap(Sel(text="Change password"))
    dev.wait_for(Sel(text="Current password"))
    dev.wait_for(Sel(text="Confirm new password"))
    dev.tap(Sel(desc="Back"))
    dev.wait_for(Sel(text="Two-factor authentication"))
