"""Smoke: both apps start without crashing and every tab / main screen opens."""
from __future__ import annotations

from harness.apps import (
    PARENT_TABS, child_tab, open_add_restriction, open_bell, open_child_rules, open_parent,
    open_parent_settings, open_shield, parent_tab,
)
from harness.runner import Context, test
from harness.uitree import Sel


@test("smoke_parent_launch", needs=("parent",))
def parent_launch(ctx: Context) -> None:
    """Watch Dog cold-starts to the Dashboard with its three tabs."""
    dev = open_parent(ctx, fresh=True)
    dev.wait_for(Sel(text="Ring"), timeout=30)  # W/feature/overview/QuickActions.kt:50
    for tab in PARENT_TABS:
        assert dev.exists(Sel(any_text=tab)), f"bottom tab {tab!r} missing"


@test("smoke_parent_tabs", needs=("parent",))
def parent_tabs(ctx: Context) -> None:
    """Dashboard, Map, Apps, the bell (Notifications) and Settings all open."""
    dev = parent_tab(ctx, "Map")
    # W/feature/geofence/MapControls.kt:163,202 and GeofenceScreen.kt:271
    dev.wait_any([Sel(text="Live"), Sel(desc="Add a place"), Sel(text_regex=r"^Places \(")], timeout=20)
    parent_tab(ctx, "Apps")
    # W/feature/usage/UsageScreen.kt:124,138
    dev.wait_any([Sel(text="Screen time today"), Sel(text=f"{ctx.cfg.child_name}'s apps")], timeout=20)
    parent_tab(ctx, "Dashboard")
    dev.wait_for(Sel(text="Locate"))
    open_bell(ctx)
    # W/feature/alerts/AlertsScreen.kt:226,244,248,287
    dev.wait_any([Sel(text="REQUESTS"), Sel(text="TODAY"), Sel(text="EARLIER"), Sel(text="All quiet")])
    dev.tap(Sel(desc="Back"))
    open_parent_settings(ctx)
    dev.wait_for(Sel(text="Change password"))
    dev.tap(Sel(desc="Back"))


@test("smoke_child_launch", needs=("child",))
def child_launch(ctx: Context) -> None:
    """Shield opens on its Home tab (S/feature/kid/KidHomeTab.kt:99,195)."""
    dev = open_shield(ctx)
    dev.wait_any([Sel(text="Screen time today"), Sel(text_regex=r"^Hi "), Sel(text="FOCUS TIMES")])
    for tab in ("Home", "My time", "My apps", "Me"):
        assert dev.exists(Sel(any_text=tab)), f"kid tab {tab!r} missing"


@test("smoke_child_tabs", needs=("child",))
def child_tabs(ctx: Context) -> None:
    """My time, My apps, Me, the Rules screen and Add a restriction all open."""
    dev = open_shield(ctx)
    child_tab(ctx, "My time")
    dev.wait_for(Sel(text="This week"))  # S/feature/kid/KidTimeTab.kt:69
    child_tab(ctx, "My apps")
    dev.wait_for(Sel(text="Has limits"))  # S/feature/kid/MyAppsTab.kt:54
    child_tab(ctx, "Me")
    dev.wait_for(Sel(text="Me & my family"))  # S/feature/kid/KidMeTab.kt:67
    open_child_rules(ctx)
    # SectionHeader shows its text in capitals (core/ui SectionHeader.kt).
    dev.scroll_to(Sel(text="ADDED ON THIS PHONE"))  # S/feature/rules/AddRestrictionScreen.kt:42
    open_add_restriction(ctx)
    dev.wait_for(Sel(text="Add a focus time"))  # S/feature/rules/AddRestrictionLogic.kt
    dev.tap(Sel(desc="Back"))
