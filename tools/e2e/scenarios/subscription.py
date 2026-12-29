"""The subscription lock (W/billing/Subscription.kt, PaywallScreen.kt).

Needs a Watch Dog built with -Psubscription=true; any other build never locks and
the test skips. What Play "says" is set through the debug-only setting
W/billing/SubscriptionDebug reads.
"""
from __future__ import annotations

from harness.apps import HOME_MARKERS, MENU_PILL, open_parent
from harness.config import PARENT_PACKAGE
from harness.runner import Context, test
from harness.uitree import Sel
from harness.waits import WaitTimeout

SETTING = "watchdog_debug_subscription"


@test("subscription_locks_and_unlocks", needs=("parent",))
def lock_and_unlock(ctx: Context) -> None:
    """No subscription: the subscribe screen replaces Home and its Menu. Active again: Home is back."""
    dev = ctx.parent
    ctx.cleanup("clear the subscription setting", lambda: dev.adb.shell(f"settings delete global {SETTING}"))
    dev.adb.shell(f"settings put global {SETTING} none")
    dev.force_stop(PARENT_PACKAGE)
    dev.launch(PARENT_PACKAGE)
    try:
        dev.wait_for(Sel(text="Subscribe to Okiddo"), timeout=ctx.t(25))
    except WaitTimeout:
        dev.adb.shell(f"settings delete global {SETTING}")
        ctx.skip("this Watch Dog doesn't ask for a subscription (build it with -Psubscription=true)")
    # Shield is unaffected, and the ways out are all there.
    dev.wait_for(Sel(text_contains="Okiddo Kids keeps applying the rules"))
    for label in ("Restore purchase", "Manage in Google Play", "Sign out", "Delete account"):
        dev.wait_for(dev.scroll_to(Sel(text=label)) and Sel(text=label))
    # (It checked for the "Dashboard" tab: the way into the app is the "Menu" pill and Home's tiles now.)
    for way_in in (MENU_PILL, *HOME_MARKERS):
        assert not dev.find_all(way_in), f"the app is reachable without a subscription: {way_in} is on screen"

    # Leave it unlocked: the last answer is remembered when Play doesn't reply.
    dev.adb.shell(f"settings put global {SETTING} active")
    open_parent(ctx, fresh=True)
    assert not dev.find_all(Sel(text="Subscribe to Okiddo"))
