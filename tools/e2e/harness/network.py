"""A slow connection on an emulator, as on a weak mobile signal.

The emulator console's ``network delay`` doesn't reach the Wi-Fi the system images
use, so this adds the delay inside the phone with ``tc netem`` (needs ``adb root``,
which the Google APIs images allow). The Firebase emulators are reached through
the same interface, so every read and write waits.
"""
from __future__ import annotations

import re
import time

from .device import Device
from .runner import Context

FIREBASE_HOST = "10.0.2.2"  # the host PC, as the emulator sees it


def slow_network(ctx: Context, dev: Device, delay_ms: int) -> None:
    """Delays every packet [dev] sends by [delay_ms] until the test's cleanup."""
    out = dev.adb.text("root", timeout=30)
    if "cannot run as root" in out:
        ctx.skip("needs adb root (a Google APIs emulator image) to slow the network with tc")
    dev.adb.text("wait-for-device", timeout=60)
    deadline = time.time() + 30
    while dev.adb.shell("id -u").strip() != "0":
        if time.time() > deadline:
            ctx.skip("adb root didn't take effect")
        time.sleep(1)
    route = dev.adb.shell(f"ip route get {FIREBASE_HOST}")
    m = re.search(r"\bdev (\S+)", route)
    if not m:
        ctx.skip(f"no route to {FIREBASE_HOST}: {route.strip()}")
    iface = m.group(1)
    dev.adb.shell(f"tc qdisc replace dev {iface} root netem delay {delay_ms}ms", check=True)
    ctx.cleanup(f"normal network on {dev.name}", lambda: dev.adb.shell(f"tc qdisc del dev {iface} root"))
