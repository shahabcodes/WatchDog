"""App-level navigation for Okiddo (parent, package watchdog) and Okiddo Kids (child, package shield).

On-screen texts are the apps' string resources (parent-app, child-app and core/ui
res/values/strings.xml); sources are cited relative to
parent-app/.../watchdog/ (W/) and child-app/.../shield/ (S/).

Neither app has bottom tabs any more. Okiddo opens on Home (every child as a card);
a floating "Menu" pill opens a card that leads to Home, Apps, Rules, Inbox, History and
Family (plus "Find anything" and Settings; "History" is the Map page: "Where they went").
Apps, Rules, Inbox and History open for the
child whose page was shown last, so [select_child] opens that child's page first.
Okiddo Kids has the same kind of "Menu" pill, leading to Home, My time, My apps and Me.
"""
from __future__ import annotations

import re

from .config import CHILD_PACKAGE, PARENT_PACKAGE
from .device import Device
from .runner import Context
from .uitree import Node, Sel
from .waits import WaitTimeout, wait_until

# ---- Okiddo (parent) -----------------------------------------------------------------

# W/ui/shell/MenuPill.kt - the pill reads "Menu", and "Close" while its card is open.
MENU_PILL = Sel(text="Menu")
MENU_OPEN = Sel(text="Close")
# W/ui/shell/ParentShellParts.kt (menu entries) - each page of the Menu, found by the
# line under its label: the label alone ("Apps", "Home") is also a page title,
# and the page stays in the tree under the open menu.
PARENT_MENU: dict[str, Sel] = {
    "Home": Sel(text="Map and children"),
    "Apps": Sel(text="Time and limits"),
    "Rules": Sel(text="Bedtime, school"),
    "Inbox": Sel(text="Asks and alerts"),
    "History": Sel(text="Where they went"),  # the Map page; the Menu calls it "History"
    "Family": Sel(text="People, pictures"),
}
# The pages the Menu leads to (what the bottom tabs "Dashboard", "Map", "Apps" became; "Map" is "History" here).
PARENT_TABS = tuple(PARENT_MENU)
# W/feature/home/HomeScreen.kt - round buttons at the top of Home.
SETTINGS_BUTTON = Sel(desc="Settings")
HOME_HELP_BUTTON = Sel(desc="Show me how it works")
# W/feature/home/HomeScreen.kt (QuickActions) - only Home has "Give time".
HOME_MARKERS: list[str | Sel] = [HOME_HELP_BUTTON, Sel(text="Give time")]
# W/feature/overview/OverviewScreen.kt, ChildCover.kt - a child's own page (the old
# Dashboard): its Back arrow, and its quick tiles. "Locate" is gone ("Places" opens the Map).
CHILD_PAGE_BACK = Sel(desc="Back to Home")
DASHBOARD_MARKERS: list[str | Sel] = [Sel(text="Ring"), Sel(text="See screen")]
# W/feature/overview/ChildCover.kt - the bell on a child's page ("Inbox" / "Inbox, 2 waiting").
BELL_BUTTON = Sel(desc_regex=r"^Inbox($|, )")
# W/feature/alerts/AlertsText.kt (inboxTitle) - the Inbox's title says what waits.
INBOX_TITLE = Sel(text_regex=r"^(One thing needs you|\d+ things need you|All caught up|Inbox)$")
# W/feature/settings/SettingsScreen.kt - the first account row (it was "Two-factor authentication").
TWO_STEP_ROW = Sel(text="Two-step sign-in")


def dismiss_parent_dialogs(dev: Device) -> None:
    """Closes the start-up nag "Two-factor is off" (W/ui/shell/ShellDialogs.kt)."""
    if dev.exists(Sel(text="Two-factor is off")):
        dev.tap(Sel(text="Later"))


# Android's runtime permission prompt (camera, location, ...): a screen that asked
# and was left open (e.g. the QR scanner) asks again when the app comes back.
PERMISSION_PROMPT = Sel(text="Only this time")
# core/ui TourBubble.kt - the walk-through starts by itself once on a new phone.
SKIP_TOUR = Sel(text="Skip tour")


def open_parent(ctx: Context, fresh: bool = False) -> Device:
    """Brings Okiddo to Home (restarting it when [fresh])."""
    dev = ctx.parent
    if fresh:
        dev.force_stop(PARENT_PACKAGE)
    dev.launch(PARENT_PACKAGE)
    targets: list[str | Sel] = [Sel(text="Two-factor is off"), PERMISSION_PROMPT, SKIP_TOUR, MENU_OPEN,
                                *HOME_MARKERS, MENU_PILL, CHILD_PAGE_BACK, Sel(desc="Back")]
    home = (4, 5)
    for _ in range(8):
        try:
            i, _node = dev.wait_any(targets, timeout=30)
        except WaitTimeout:
            # A screen scrolled past its own Back arrow (Settings, left that way by an earlier test).
            dev.back()
            dev.launch(PARENT_PACKAGE)
            continue
        if i in home:
            break
        if i == 0:
            dismiss_parent_dialogs(dev)
        elif i == 1:
            dev.tap(PERMISSION_PROMPT)
        elif i == 2:
            dev.tap(SKIP_TOUR)
        elif i == 3:
            dev.back()  # the open Menu (or a full-screen viewer): Back closes it
        elif i == 6:
            # Another page the Menu leads to (Apps, Map, Inbox, ...), or Home scrolled down.
            _tap_menu_entry(dev, "Home")
            if not any(dev.exists(m) for m in HOME_MARKERS):
                dev.swipe(up=False)
        else:
            dev.back()
    else:
        dev.wait_any(HOME_MARKERS)
    return dev


def _tap_menu_entry(dev: Device, page: str, settle: bool = True) -> None:
    """Opens the Menu and taps [page]'s tile (the last match: the menu is drawn over the page).

    Then waits for the menu to close, unless [settle] is off: a test that times or
    watches what the page does from the moment of the tap reads the screen itself.
    """
    entry = PARENT_MENU[page]
    if not dev.exists(entry):
        dev.tap(MENU_PILL)
    dev.wait_for(entry)
    dev.tap(dev.find_all(entry)[-1])
    if settle:
        dev.wait_gone(entry)  # the menu closed again


def parent_tab(ctx: Context, tab: str, settle: bool = True) -> Device:
    """Opens one of [PARENT_TABS] from the Menu.

    Apps, Rules, Inbox and History (the Map) open for the child whose page was shown last
    ([select_child]). The Menu pill is on Home, a child's page and the Menu's own
    pages; from anywhere else this goes Home first. With [settle] off it returns
    right after the tap on the Menu's tile, as tapping a bottom tab used to.
    """
    dev = ctx.parent
    if not dev.exists(MENU_PILL) and not dev.exists(PARENT_MENU[tab]):
        open_parent(ctx)
        if tab == "Home":
            return dev
    _tap_menu_entry(dev, tab, settle)
    return dev


def _area(node: Node) -> int:
    x1, y1, x2, y2 = node.bounds
    return (x2 - x1) * (y2 - y1)


def open_child_page(ctx: Context, name: str | None = None) -> Device:
    """Home -> the child's card -> their own page (what the Dashboard tab was).

    A card is one node whose content-desc starts with the child's name
    (W/feature/home/HomeCards.kt childCard: "Leo, At home, 1h 20m left").
    With one child whose card has another name, that one card is opened.
    """
    name = name or ctx.cfg.child_name
    dev = open_parent(ctx)
    card = Sel(desc_regex=rf"^{re.escape(name)}(,|$)", clickable=True)
    try:
        dev.wait_for(card, timeout=8)
        # The map's pin reads the same way when children stand together ("Emma, Leo"),
        # and comes first: the card is the biggest of the matches.
        dev.tap(max(dev.find_all(card) or [dev.wait_for(card)], key=_area))
    except WaitTimeout:
        cards = dev.find_all(Sel(desc_regex=r"^[^,]+, .+", clickable=True))
        if len(cards) != 1:
            raise
        ctx.note(f"no card named {name!r} on Home; opened the only child's card ({cards[0].desc!r})")
        dev.tap(cards[0])
    dev.wait_for(CHILD_PAGE_BACK)
    return dev


# The floating Menu pill covers the foot of the screen: what is tapped must end above this share of it.
MENU_CLEAR = 0.8


def scroll_clear(dev: Device, target: str | Sel, max_swipes: int = 8) -> Node:
    """[Device.scroll_to], then on until [target] stands clear of the floating Menu pill
    (a tap on something under the pill opens the Menu instead). At the end of a page,
    where it can't come up any further, it is returned where it is."""
    node = dev.scroll_to(target, max_swipes)
    _, height = dev.screen_size()
    for _ in range(3):
        if node.bounds[3] <= height * MENU_CLEAR:
            break
        dev.swipe(up=True)
        node = dev.scroll_to(target, max_swipes)
    return node


def open_bell(ctx: Context) -> Device:
    """Opens the Inbox of the child shown last (W/feature/alerts/AlertsScreen.kt).

    The Inbox has no Back arrow: leave it with the phone's Back key or the Menu.
    """
    open_parent(ctx)
    dev = parent_tab(ctx, "Inbox")
    dev.wait_for(INBOX_TITLE)
    return dev


def open_parent_settings(ctx: Context, to_account: bool = True) -> Device:
    """Opens Settings from Home's round button (W/feature/settings/SettingsScreen.kt).

    The account rows ("Two-step sign-in", "Change password", ...) come after
    Appearance, Map and Language: with [to_account] they are scrolled into view.
    """
    dev = open_parent(ctx)
    dev.tap(SETTINGS_BUTTON)
    dev.wait_for(Sel(text="Settings"))
    if to_account:
        dev.scroll_to(TWO_STEP_ROW)
    return dev


def select_child(ctx: Context, name: str) -> None:
    """Makes [name] the child Okiddo's pages are about, by opening their page from Home.

    The Menu's Apps, Rules, Inbox and History then open for that child (there is no
    "Switch child" button any more). Ends on the child's own page.
    """
    open_child_page(ctx, name)


# ---- Okiddo Kids (child) -------------------------------------------------------------

# S/feature/kid/KidShell.kt (KidTab) - the pages of the kid's Menu, each with the line
# under its label; a menu entry's content-desc is "label, line" (S/feature/kid/KidMenu.kt).
CHILD_MENU: dict[str, str] = {
    "Home": "Time and apps",
    "My time": "Today and this week",
    "My apps": "Open and closed",
    "Me": "My picture and rules",
}
CHILD_TABS = tuple(CHILD_MENU)
# S/feature/kid/KidMenu.kt - the pill reads "Menu", and "Close" while its card is open.
CHILD_MENU_PILL = Sel(text="Menu")
CHILD_MENU_OPEN = Sel(text="Close")


def open_shield(ctx: Context) -> Device:
    """Brings Okiddo Kids to its Home page. Never force-stops it (that kills enforcement)."""
    dev = ctx.child
    dev.launch(CHILD_PACKAGE)
    for _ in range(6):
        try:
            i, _node = dev.wait_any([CHILD_MENU_OPEN, CHILD_MENU_PILL, Sel(desc="Back"), Sel(text="Done"),
                                     PERMISSION_PROMPT], timeout=10)
        except WaitTimeout:
            front = dev.focused_package()
            if front != CHILD_PACKAGE:
                # Okiddo Kids isn't in front (the launch didn't take): open it again, not Back.
                ctx.note(f"Okiddo Kids wasn't in front after opening it ({front or 'nothing focused'}); opening again")
                dev.launch(CHILD_PACKAGE)
            else:
                # A sub-screen scrolled past its top bar hides its Back button: use the system key.
                dev.back()
            continue
        if i == 1:
            break
        if i == 0:
            dev.back()  # the Menu was left open: Back closes it
        else:
            dev.tap(Sel(desc="Back") if i == 2 else Sel(text="Done") if i == 3 else PERMISSION_PROMPT)
    else:
        dev.wait_for(CHILD_MENU_PILL)
    child_tab(ctx, "Home")
    return dev


# Set once the kid Menu was seen with words in another language (see _kid_menu_entry).
_kid_menu_stale = False


def _kid_menu_entry(ctx: Context, tab: str) -> Node:
    """[tab]'s entry in the open kid Menu.

    Found by its content-desc ("Home, Time and apps"). The entries' words are read
    once per app process (S/feature/kid/KidShell.kt KidTab), so after the app's
    language changed they stay in the old language until Okiddo Kids restarts, which
    the suite must never force. Then the entry is taken by its place in the Menu
    (Home, My time, My apps, Me) and that is noted.
    """
    dev = ctx.child
    entry = Sel(desc=f"{tab}, {CHILD_MENU[tab]}")
    global _kid_menu_stale
    try:
        return dev.wait_for(entry, timeout=0 if _kid_menu_stale else 4)
    except WaitTimeout:
        pill = dev.find(CHILD_MENU_OPEN)
        tiles = [n for n in dev.find_all(Sel(desc_regex=r"^[^,]+, [^,]+$")) if pill and n.bounds[3] <= pill.bounds[1]]
        if len(tiles) < len(CHILD_TABS):
            raise
        tiles = tiles[-len(CHILD_TABS):]  # the Menu is drawn over the page: its tiles come last
        _kid_menu_stale = True  # don't wait for the English words again in this run
        note = f"kid Menu entries are not in English ({tiles[0].desc!r}); its pages were picked by their place"
        if note not in ctx.notes:
            ctx.note(note)
        return tiles[CHILD_TABS.index(tab)]


def child_tab(ctx: Context, tab: str) -> Device:
    """Opens one of [CHILD_TABS]: the "Menu" pill, then the page's entry."""
    dev = ctx.child
    if not dev.exists(CHILD_MENU_OPEN):
        dev.tap(CHILD_MENU_PILL)
    dev.wait_for(CHILD_MENU_OPEN)
    dev.tap(_kid_menu_entry(ctx, tab))
    dev.wait_for(CHILD_MENU_PILL)  # the menu closed again
    return dev


def open_child_rules(ctx: Context) -> Device:
    """Me -> "All my rules" (S/feature/kid/KidMeTab.kt) -> Rules screen."""
    dev = open_shield(ctx)
    child_tab(ctx, "Me")
    dev.tap(dev.scroll_to(Sel(text="All my rules")))
    dev.wait_for(Sel(text="Rules"))
    return dev


def open_child_setup(ctx: Context) -> Device:
    """Me -> "Setup" under PROTECTION SETUP (S/feature/kid/KidMeTab.kt) -> the Setup page."""
    dev = open_shield(ctx)
    child_tab(ctx, "Me")
    dev.tap(dev.scroll_to(Sel(text="Setup")))
    dev.wait_for(Sel(desc="Back"))
    return dev


def open_add_restriction(ctx: Context) -> Device:
    """Rules -> "Add a restriction" (S/feature/rules/AddRestrictionScreen.kt)."""
    dev = open_child_rules(ctx)
    dev.tap(dev.scroll_to(Sel(text="Add a restriction")))
    dev.wait_for(Sel(text="Block an app"))
    return dev


# ---- target apps on the child phone --------------------------------------------------

# Launchable, non-exempt apps on stock Google-APIs emulator images (package, label).
# Clock is last: it keeps a small pop-up window open, so Shield covers it with an
# overlay (WindowGuard) instead of opening BlockActivity.
CANDIDATE_APPS = (
    ("com.google.android.calendar", "Calendar"),
    ("com.android.chrome", "Chrome"),
    ("com.google.android.youtube", "YouTube"),
    ("com.google.android.apps.maps", "Maps"),
    ("com.android.camera2", "Camera"),
    ("com.google.android.apps.photos", "Photos"),
    ("com.google.android.deskclock", "Clock"),
)


def pick_apps(ctx: Context, count: int = 2) -> list[tuple[str, str]]:
    """Installed candidate apps on the child, configured ones first (fails if none)."""
    chosen: list[tuple[str, str]] = []
    configured = [(ctx.cfg.target_app, ctx.cfg.target_label), (ctx.cfg.attempt_app, ctx.cfg.attempt_label)]
    for pkg, label in configured + list(CANDIDATE_APPS):
        if pkg and all(pkg != c[0] for c in chosen) and ctx.child.launcher_activity(pkg):
            chosen.append((pkg, label or pkg))
        if len(chosen) == count:
            return chosen
    if not chosen:
        ctx.skip("no launchable target app on the child; set E2E_TARGET_APP / E2E_TARGET_LABEL")
    return chosen


def target_app(ctx: Context) -> tuple[str, str]:
    """(package, label) of the app the blocking tests open."""
    return pick_apps(ctx, 1)[0]


BLOCK_ACTIVITY = "BlockActivity"  # S/enforcement/BlockActivity.kt


def shield_cover_shown(dev: Device) -> bool:
    """Whether Shield has a cover over most of the screen.

    With more than one app window on screen (a pop-up, split screen, or an app's
    own small pop-up window), Shield covers a blocked app with an accessibility
    overlay instead of BlockActivity (S/enforcement/WindowGuard.kt ``scan``).
    uiautomator can't read another app's overlay, so it's found in the window list.
    """
    width, height = dev.screen_size()
    out = dev.adb.shell("dumpsys window windows")
    for block in re.split(r"\n\s*Window #\d+ ", out):
        header = block.split("\n", 1)[0]
        if f"u0 {CHILD_PACKAGE}}}" not in header or "ty=ACCESSIBILITY_OVERLAY" not in block:
            continue
        if "mViewVisibility=0x0" not in block:
            continue
        size = re.search(r"\((\d+)x(\d+)\)", block)
        if size and int(size.group(1)) * int(size.group(2)) >= width * height // 2:
            return True
    return False


def expect_blocked(ctx: Context, package: str, text: str | Sel, timeout: float = 45) -> None:
    """Opens [package] until Shield blocks it (rules take a moment to sync).

    Shield shows BlockActivity with [text], or (when the app has more than one
    window) a cover over it; the cover's text can't be read, so that is noted.
    """
    dev = ctx.child
    covered = False

    def attempt() -> bool:
        nonlocal covered
        dev.launch(package)
        try:
            dev.wait_for(text, timeout=6)
            return True
        except WaitTimeout:
            if dev.top_component()[0] == package and shield_cover_shown(dev):
                covered = True
                return True
            dev.home()
            return False
    wait_until(attempt, ctx.t(timeout), 0.5, lambda: f"block screen with {text}\n{dev.describe_screen()}")
    if covered:
        ctx.note(f"{package} was covered by Shield's overlay (it has more than one window), not BlockActivity")
        return
    pkg, act = dev.top_component()
    assert pkg == CHILD_PACKAGE and act.endswith(BLOCK_ACTIVITY), f"expected Shield's BlockActivity on top, got {pkg}/{act}"


def expect_opens(ctx: Context, package: str, hold: float = 4.0, timeout: float = 45) -> None:
    """Opens [package] until it is in front and stays there for [hold] seconds unblocked."""
    dev = ctx.child

    def stays_open() -> bool:
        dev.home()
        dev.launch(package)
        try:
            dev.wait_top(package, timeout=8)
        except WaitTimeout:
            return False
        try:  # the block screen or a cover hides a blocked app within a second
            wait_until(lambda: dev.top_component()[0] != package or shield_cover_shown(dev), hold, 0.4)
            return False
        except WaitTimeout:
            return True
    wait_until(stays_open, ctx.t(timeout), 0.5, lambda: f"{package} to open unblocked (top: {dev.top_component()})")
