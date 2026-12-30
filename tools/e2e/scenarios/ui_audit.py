"""Visual audit: every main screen of both apps, checked by its pixels and layout.

The other scenarios check behaviour through the accessibility tree, which has the
words but not how they look, so a screen could pass with unreadable text or a
broken layout. These tests open each main screen in light mode, with large text
and in dark mode, and run harness/visual.py on it:

- text contrast against what's actually behind it (WCAG: under 3:1 fails, under
  4.5:1 for body text warns);
- the selected tab pill centred in the bottom bar;
- lists running on behind the floating bar, and their last item scrolling clear of it;
- small tap targets and text over text (warnings).

TODO(redesign): neither app has a bottom tab bar any more; a floating "Menu" pill took its
place. harness/visual.py finds the bar by its selected tab (find_selected_tab), so on the
current screens the three bar checks above (pill centred, lists behind the bar, last item
clear of it) find no bar and do not run; contrast, tap-target and overlap checks still do.
They need a Menu-pill version, written against real screenshots of the pill.

A screen with findings is saved as ``ui_audit__<app>__<mode>__<screen>.png`` next to
the report; FAIL findings fail the test, WARN findings are listed as notes.
"""
from __future__ import annotations

import time
from typing import Callable

from harness.apps import child_tab, open_bell, open_child_page, open_parent, open_parent_settings, open_shield, parent_tab
from harness.device import Device
from harness.runner import Context, test
from harness.uitree import Node, Sel
from harness.visual import FAIL, Finding, Image, audit, list_end_clear

# (name, font scale, night mode)
MODES = (("light", "1.0", "no"), ("large-text", "1.3", "no"), ("dark", "1.0", "yes"))


def _settle(dev: Device, timeout: float = 8.0) -> list[Node]:
    """The screen once two dumps in a row agree (animations and loading done)."""
    def key(nodes: list[Node]) -> list[tuple[str, tuple[int, int, int, int]]]:
        return [(n.label, n.bounds) for n in nodes]
    last = dev.dump()
    end = time.monotonic() + timeout
    while time.monotonic() < end:
        time.sleep(0.8)
        now = dev.dump()
        if key(now) == key(last):
            return now
        last = now
    return last


def _set_mode(ctx: Context, dev: Device, font: str, night: str) -> None:
    dev.step(f"font scale {font}, night mode {night}")
    dev.adb.shell(f"settings put system font_scale {font}")
    dev.adb.shell(f"cmd uimode night {night}")
    time.sleep(2.5)  # the app recreates its activity for the new configuration


def _restore_mode(dev: Device) -> Callable[[], None]:
    font = dev.adb.shell("settings get system font_scale").strip()
    night = dev.adb.shell("cmd uimode night").strip().lower()
    night = "yes" if "yes" in night else "auto" if "auto" in night else "no"

    def restore() -> None:
        dev.adb.shell(f"settings put system font_scale {font if font not in ('', 'null') else '1.0'}")
        dev.adb.shell(f"cmd uimode night {night}")
    return restore


class _Audit:
    """Collects findings across screens and modes for one app."""

    def __init__(self, ctx: Context, dev: Device, app: str) -> None:
        self.ctx = ctx
        self.dev = dev
        self.app = app
        self.density = dev.density()
        self.failures: list[str] = []
        self.warnings: set[str] = set()

    def screen(self, mode: str, name: str, wait: float = 0.0, to_end: bool = False) -> None:
        """Audits the screen now showing; with [to_end], also its list scrolled to the end."""
        if wait:
            time.sleep(wait)
        nodes = _settle(self.dev)
        img = Image.from_screencap(self.dev.screenshot_raw())
        findings, pill = audit(nodes, img, self.density)
        if to_end and pill and pill.floating:
            for _ in range(12):
                self.dev.swipe(up=True)
                again = _settle(self.dev, 3.0)
                if [n.bounds for n in again] == [n.bounds for n in nodes]:
                    break
                nodes = again
            end = list_end_clear(nodes, pill)
            if end:
                findings.append(end)
            for _ in range(12):
                self.dev.swipe(up=False)
        self._record(mode, name, findings)

    def _record(self, mode: str, name: str, findings: list[Finding]) -> None:
        if not findings:
            return
        shot = f"{self.ctx.name}__{self.app}__{mode}__{name}.png"
        try:
            self.dev.screenshot(self.ctx.out_dir / shot)
        except Exception:  # the PNG is evidence only
            shot = "(screenshot failed)"
        for f in findings:
            line = f"{self.app} {mode} {name}: {f}"
            if f.severity == FAIL:
                self.failures.append(f"{line} [{shot}]")
            elif line not in self.warnings:
                self.warnings.add(line)
                self.ctx.note(line)

    def finish(self) -> None:
        for f in self.failures:
            self.ctx.note(f)
        assert not self.failures, (
            f"{len(self.failures)} visual problem(s) on {self.app}:\n" + "\n".join(self.failures))


@test("ui_audit_parent", needs=("parent",))
def ui_audit_parent(ctx: Context) -> None:
    """Okiddo's main screens pass the visual audit in light, large-text and dark mode."""
    dev = ctx.parent
    ctx.cleanup("restore display settings", _restore_mode(dev))
    run = _Audit(ctx, dev, "watchdog")
    for mode, font, night in MODES:
        _set_mode(ctx, dev, font, night)
        open_parent(ctx)
        dev.wait_for(Sel(text="Ring"), timeout=30)
        run.screen(mode, "home", wait=4.0, to_end=True)  # the map on Home loads a moment late
        # The child's own page (what the Dashboard was); "Places" took the place of "Locate".
        open_child_page(ctx)
        dev.wait_for(Sel(text="Places"), timeout=30)
        run.screen(mode, "dashboard", wait=4.0, to_end=True)
        parent_tab(ctx, "History")
        dev.wait_any([Sel(text="Live"), Sel(desc_regex=r"^Places(,|$)")], timeout=20)
        run.screen(mode, "map", wait=4.0)
        parent_tab(ctx, "Apps")
        dev.wait_any([Sel(desc_regex=r"^Screen time today"), Sel(desc=f"{ctx.cfg.child_name}'s apps")], timeout=20)
        run.screen(mode, "apps", to_end=True)
        open_bell(ctx)
        run.screen(mode, "bell")
        dev.back()  # the Inbox has no Back arrow
        open_parent_settings(ctx, to_account=False)  # audited from its top
        run.screen(mode, "settings")
        dev.tap(Sel(desc="Back"))
    run.finish()


@test("ui_audit_child", needs=("child",))
def ui_audit_child(ctx: Context) -> None:
    """Okiddo Kids' pages (Home, My time, My apps, Me) pass the visual audit in light, large-text and dark mode."""
    dev = ctx.child
    ctx.cleanup("restore display settings", _restore_mode(dev))
    run = _Audit(ctx, dev, "shield")
    for mode, font, night in MODES:
        _set_mode(ctx, dev, font, night)
        open_shield(ctx)
        for tab, name in (("Home", "home"), ("My time", "my_time"), ("My apps", "my_apps"), ("Me", "me")):
            child_tab(ctx, tab)
            run.screen(mode, name, wait=1.0, to_end=True)
    run.finish()
