"""Install guard: sideloaded (unknown-source) installs/updates stopped when restricted.

Needs an APK: E2E_APK=<path> and E2E_APK_PACKAGE=<its package> (E2E_APK_LABEL
optional). Mechanisms (S/enforcement/InstallGuardController.kt, S/enforcement/InstallGuardLaunch.kt,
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
from harness.waits import wait_until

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


def _install(ctx: Context, apk: Path, pkg: str) -> None:
    """Sideloads the test APK now (adb install counts as outside the Play Store)."""
    dev = ctx.child
    if dev.is_installed(pkg):
        dev.adb.text("uninstall", pkg, timeout=60)
    out = dev.adb.text("install", "-r", str(apk), timeout=180)
    assert "Success" in out, f"adb install failed: {out.strip()}"
    ctx.cleanup(f"uninstall {pkg}", lambda: dev.adb.text("uninstall", pkg, timeout=60))


@test("install_guard_new_sideload_is_reported", needs=("child",))
def new_sideload(ctx: Context) -> None:
    """A blocked app sideloaded while the guard is on: the child is told at once and it won't open.

    No file access is involved (S/install/InstallNotices.kt, InstallGuardController.onPackageAdded).
    """
    apk, pkg = _apk(ctx)
    seed_install_guard(ctx, [pkg])
    dev = ctx.child
    time.sleep(ctx.t(5))  # the policy reaches Shield over a Firestore listener
    _install(ctx, apk, pkg)
    wait_until(lambda: dev.has_notification(CHILD_PACKAGE, "Install blocked"), ctx.t(20), 1.0,
               "Shield's 'Install blocked' notification")
    if dev.launcher_activity(pkg):
        expect_blocked(ctx, pkg, Sel(text="It was installed from outside the Play Store. Ask a parent to allow it."))


@test("install_guard_only_listed_closes_new_sideloads", needs=("child",))
def only_listed(ctx: Context) -> None:
    """"Only listed apps": an app sideloaded after that came on stays closed; no app is listed here.

    S/enforcement/InstallGuardLaunch.kt. Apps the phone already had keep working.
    """
    apk, pkg = _apk(ctx)
    dev = ctx.child
    if not dev.launcher_activity(pkg) and dev.is_installed(pkg):
        ctx.skip(f"{pkg} has no launcher activity to open")
    seed_install_guard(ctx, [], allowlist=True)
    time.sleep(ctx.t(5))
    _install(ctx, apk, pkg)
    if not dev.launcher_activity(pkg):
        ctx.skip(f"{pkg} has no launcher activity to open")
    expect_blocked(ctx, pkg, Sel(text="It was installed from outside the Play Store. Ask a parent to allow it."))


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
    expect_blocked(ctx, pkg, Sel(text="It was installed from outside the Play Store. Ask a parent to allow it."))
    dev.wait_for(Sel(text_regex=r"^.+ stays closed$"))  # S/enforcement/BlockText.kt closedTitle
    dev.wait_for(Sel(text="Ask to open it"))


@test("install_guard_blocks_update_in_installer", needs=())
def installer_update(ctx: Context) -> None:
    """SKIP by design: an update through the system package installer."""
    ctx.skip("needs the system package installer opened on a content:// APK by a file manager that holds "
             "'Install unknown apps'; adb can't open that flow reliably (adb install bypasses the installer UI). "
             "The same InstallGuardController decision is covered by install_guard_blocks_sideloaded_app.")
