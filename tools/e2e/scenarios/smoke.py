"""Smoke: both apps start without crashing and every page of their Menus / main screen opens."""
from __future__ import annotations

from harness.apps import (
    CHILD_MENU, CHILD_MENU_PILL, MENU_PILL, PARENT_MENU, PARENT_TABS, child_tab, open_add_restriction, open_bell,
    open_child_page, open_child_rules, open_child_setup, open_parent, open_parent_settings, open_shield, parent_tab,
)
from harness.runner import Context, test
from harness.uitree import Sel


@test("smoke_parent_launch", needs=("parent",))
def parent_launch(ctx: Context) -> None:
    """Okiddo cold-starts to Home; its Menu lists every page."""
    dev = open_parent(ctx, fresh=True)
    dev.wait_for(Sel(text="Ring"), timeout=30)  # W/feature/home/HomeScreen.kt QuickActions
    # The bottom tabs became the Menu (W/ui/shell/MenuPill.kt): each page is a tile in it.
    dev.tap(MENU_PILL)
    dev.wait_for(PARENT_MENU[PARENT_TABS[0]])
    for tab in PARENT_TABS:
        assert dev.exists(Sel(text=tab)) and dev.exists(PARENT_MENU[tab]), f"Menu entry {tab!r} missing"
    dev.back()  # closes the Menu
    dev.wait_for(MENU_PILL)


@test("smoke_parent_tabs", needs=("parent",))
def parent_tabs(ctx: Context) -> None:
    """The child's page, Map, Apps, the Inbox and Settings all open."""
    # The child's own page (what the Dashboard was): W/feature/overview/OverviewScreen.kt.
    # "Locate" is gone; the "Places" tile opens the Map instead.
    dev = open_child_page(ctx)
    dev.wait_for(Sel(text="Ring"))
    dev.wait_for(Sel(text="Places"))
    parent_tab(ctx, "History")
    # W/feature/geofence/MapControls.kt ("Live", "Add a place") and GeofenceScreenParts.kt ("Places, 2 saved")
    dev.wait_any([Sel(text="Live"), Sel(desc="Add a place"), Sel(desc_regex=r"^Places(,|$)")], timeout=20)
    parent_tab(ctx, "Apps")
    # W/feature/usage/AppsList.kt: the day's total and the title are read out with these descriptions.
    dev.wait_any([Sel(desc_regex=r"^Screen time today"), Sel(desc=f"{ctx.cfg.child_name}'s apps")], timeout=20)
    open_bell(ctx)
    # W/feature/alerts/AlertsScreen.kt: a waiting ask, a part of today, "Earlier", or the empty history
    # ("Nothing here"; it was "All quiet").
    dev.wait_any([Sel(text="Not now"), Sel(text_regex=r"^(Morning|Afternoon|Evening)$"), Sel(text="Earlier"),
                  Sel(text="Nothing here")])
    dev.back()  # the Inbox has no Back arrow
    open_parent_settings(ctx)
    dev.scroll_to(Sel(text="Change password"))
    dev.leave()  # Settings' own arrow has scrolled out of view by now


@test("smoke_child_launch", needs=("child",))
def child_launch(ctx: Context) -> None:
    """Okiddo Kids opens on its Home page (S/feature/kid/KidHomeTab.kt, KidHomeTop.kt); its Menu lists every page."""
    dev = open_shield(ctx)
    dev.wait_any([Sel(text="Screen time today"), Sel(text="You can play for"),
                  Sel(text_regex=r"^Good (morning|afternoon|evening)"), Sel(text="FOCUS TIMES")])
    # The bottom tabs became the Menu (S/feature/kid/KidMenu.kt): an entry reads "label, line".
    dev.tap(CHILD_MENU_PILL)
    dev.wait_for(Sel(desc=f"Home, {CHILD_MENU['Home']}"))
    for tab in ("Home", "My time", "My apps", "Me"):
        assert dev.exists(Sel(desc=f"{tab}, {CHILD_MENU[tab]}")), f"kid Menu entry {tab!r} missing"
    dev.back()  # closes the Menu
    dev.wait_for(CHILD_MENU_PILL)


@test("smoke_child_tabs", needs=("child",))
def child_tabs(ctx: Context) -> None:
    """My time, My apps, Me, the Setup page, the Rules screen and Add a restriction all open."""
    dev = open_shield(ctx)
    child_tab(ctx, "My time")
    dev.wait_for(Sel(text="Last 7 days"))  # S/feature/kid/KidTimeTab.kt
    child_tab(ctx, "My apps")
    dev.wait_for(Sel(text="Everything they set"))  # S/feature/kid/MyAppsTab.kt ("All my rules" leaf; "Has limits" is gone)
    child_tab(ctx, "Me")
    dev.wait_for(Sel(text="Me"))  # S/feature/kid/KidMeTab.kt (the title was "Me & my family")
    dev.scroll_to(Sel(text="All my rules"))
    open_child_setup(ctx)  # Me -> "Setup" (S/feature/kid/KidSetupPage.kt)
    dev.tap(Sel(desc="Back"))
    open_child_rules(ctx)
    # SectionHeader shows its text as written, no longer in capitals (core/ui SectionHeader.kt).
    dev.scroll_to(Sel(text="Added on this phone"))  # S/feature/rules/AddRestrictionScreen.kt
    open_add_restriction(ctx)
    dev.scroll_to(Sel(text="Add a focus time"))  # S/feature/rules/AddRestrictionLogic.kt (under "Focus times", below the app rows)
    dev.tap(Sel(desc="Back"))
