"""Install guard: sideloaded (unknown-source) installs/updates stopped when restricted.

Needs an APK: E2E_APK=<path> and E2E_APK_PACKAGE=<its package> (E2E_APK_LABEL
optional). Mechanisms (S/install/ApkInstallGuard.kt, S/enforcement/InstallGuardController.kt,
S/enforcement/BlockDecider.installGuardBlock).
"""
from __future__ import annotations

import time
from pathlib import Path

from harness.apps import expect_blocked
from harness.config import CHILD_PACKAGE
from harness.runner import Context, test
from harness.seed import seed_install_guard
from harness.uitree import Sel
from harness.waits import WaitTimeout, wait_until

DOWNLOADS = "/sdcard/Download"
BLOCKED_SUFFIX = ".blocked_by_shield"  # S/install/ApkInstallGuard.kt


def _apk(ctx: Context) -> tuple[Path, str]:
    path, pkg = ctx.cfg.apk_path, ctx.cfg.apk_package
    if not path or not pkg:
        ctx.skip("no test APK: set E2E_APK=<path to an .apk> and E2E_APK_PACKAGE=<its package name>")
    apk = Path(path)
    if not apk.is_file():
        ctx.skip(f"E2E_APK not found: {apk}")
    if pkg in (CHILD_PACKAGE, "com.shahaabapps.watchdog"):
        ctx.skip("E2E_APK must be some other app, not Shield or Watch Dog")
    return apk, pkg


@test("install_guard_quarantines_download", needs=("child",))
def quarantine(ctx: Context) -> None:
    """A blocked app's APK saved to Downloads is renamed *.blocked_by_shield and the child is told."""
    apk, pkg = _apk(ctx)
    seed_install_guard(ctx, [pkg])
    dev = ctx.child
    # The guard's policy arrives over a Firestore listener; push a fresh copy a few
    # times so one lands after the policy did.
    for attempt in range(3):
        name = f"{DOWNLOADS}/e2e-guard-{int(time.time())}-{attempt}.apk"
        ctx.cleanup(f"rm {name}", lambda n=name: dev.adb.shell(f"rm -f '{n}' '{n}{BLOCKED_SUFFIX}'"))
        dev.adb.run("push", str(apk), name, timeout=120, check=True)
        try:
            wait_until(lambda n=name: dev.file_exists(n + BLOCKED_SUFFIX) or not dev.file_exists(n),
                       ctx.t(15), 1.0, "the APK to be quarantined")
            break
        except WaitTimeout:
            continue
    else:
        raise AssertionError(
            "the pushed APK was never renamed/removed: is Shield's 'All files access' granted "
            "(the Downloads watcher needs it) and is E2E_APK_PACKAGE the APK's real package?")
    wait_until(lambda: dev.has_notification(CHILD_PACKAGE, "Install blocked"), ctx.t(15), 1.0,
               "Shield's 'Install blocked' notification")


@test("install_guard_blocks_sideloaded_app", needs=("child",))
def sideloaded_open(ctx: Context) -> None:
    """Blocklist mode: a listed app installed outside the Play Store won't open."""
    apk, pkg = _apk(ctx)
    dev = ctx.child
    if not dev.is_installed(pkg):
        out = dev.adb.text("install", "-r", str(apk), timeout=180)
        assert "Success" in out, f"adb install failed: {out.strip()}"
        ctx.cleanup(f"uninstall {pkg}", lambda: dev.adb.text("uninstall", pkg, timeout=60))
    if not dev.launcher_activity(pkg):
        ctx.skip(f"{pkg} has no launcher activity to open")
    seed_install_guard(ctx, [pkg])
    # S/enforcement/BlockText.kt blockMessage (install guard)
    expect_blocked(ctx, pkg, Sel(text_contains="didn't come from the Play Store"))
    dev.wait_for(Sel(text="Ask to allow it"))


@test("install_guard_blocks_update_in_installer", needs=())
def installer_update(ctx: Context) -> None:
    """SKIP by design: an update through the system package installer."""
    ctx.skip("needs the system package installer opened on a content:// APK by a file manager that holds "
             "'Install unknown apps'; adb can't open that flow reliably (adb install bypasses the installer UI). "
             "The same InstallGuardController decision is covered by install_guard_blocks_sideloaded_app.")
