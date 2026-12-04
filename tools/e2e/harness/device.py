"""One phone, driven through adb + uiautomator dumps."""
from __future__ import annotations

import re
import shlex
from pathlib import Path

from .adb import Adb, AdbError
from .uitree import Node, Sel, as_sel, find_all, find_first, parse_dump, summarize
from .waits import WaitTimeout, wait_until

_TOP = re.compile(r"(?:topResumedActivity|mResumedActivity|ResumedActivity)[=:].*?\s([\w.]+)/([\w.$]+)")
_FOCUS = re.compile(r"mCurrentFocus=Window\{\S+ \S+ ([\w.]+)/([\w.$]+)")


class Device:
    """A named phone ("parent" / "child") with UI and system helpers."""

    def __init__(self, adb: Adb, name: str, timeout_scale: float = 1.0) -> None:
        self.adb = adb
        self.name = name
        self.scale = timeout_scale
        self.last_xml = ""

    # ---- UI tree ---------------------------------------------------------

    def dump(self) -> list[Node]:
        """The current UI hierarchy (retried: dumps fail while the UI animates)."""
        last_error = ""
        for _ in range(4):
            raw = self.adb.text("exec-out", "uiautomator", "dump", "/dev/tty", timeout=20)
            if "<hierarchy" not in raw:
                self.adb.shell("uiautomator dump /sdcard/e2e_ui.xml", timeout=20)
                raw = self.adb.text("exec-out", "cat", "/sdcard/e2e_ui.xml", timeout=10)
            if "<hierarchy" in raw:
                try:
                    nodes = parse_dump(raw)
                    self.last_xml = raw
                    return nodes
                except Exception as e:  # malformed partial dump: retry
                    last_error = str(e)
            else:
                last_error = raw.strip()[:200]
        raise AdbError(f"[{self.name}] uiautomator dump failed: {last_error}")

    def find(self, target: str | Sel) -> Node | None:
        """The first node matching [target] now, or None."""
        return find_first(self.dump(), target)

    def find_all(self, target: str | Sel) -> list[Node]:
        """Every node matching [target] now."""
        return find_all(self.dump(), target)

    def exists(self, target: str | Sel) -> bool:
        """Whether [target] is on screen now."""
        return self.find(target) is not None

    def describe_screen(self) -> str:
        """Labels on screen now, for failure messages."""
        try:
            return summarize(self.dump(), limit=40)
        except AdbError as e:
            return str(e)

    def wait_for(self, target: str | Sel, timeout: float = 15, interval: float = 0.4) -> Node:
        """Waits until [target] is on screen; fails with what IS on screen."""
        try:
            return wait_until(lambda: self.find(target), timeout * self.scale, interval, f"[{self.name}] {as_sel(target)}")
        except WaitTimeout as e:
            raise WaitTimeout(f"{e}\n--- {self.name} screen ---\n{self.describe_screen()}") from None

    def wait_any(self, targets: list[str | Sel], timeout: float = 15) -> tuple[int, Node]:
        """Waits until one of [targets] shows; returns (index, node)."""
        def probe() -> tuple[int, Node] | None:
            nodes = self.dump()
            for i, t in enumerate(targets):
                n = find_first(nodes, t)
                if n:
                    return i, n
            return None
        try:
            return wait_until(probe, timeout * self.scale, 0.4, f"[{self.name}] any of {[str(as_sel(t)) for t in targets]}")
        except WaitTimeout as e:
            raise WaitTimeout(f"{e}\n--- {self.name} screen ---\n{self.describe_screen()}") from None

    def wait_gone(self, target: str | Sel, timeout: float = 15) -> None:
        """Waits until [target] is no longer on screen."""
        wait_until(lambda: not self.exists(target), timeout * self.scale, 0.4, f"[{self.name}] {as_sel(target)} to go away")

    def scroll_to(self, target: str | Sel, max_swipes: int = 8, up: bool = True) -> Node:
        """Swipes the content until [target] shows (fails after [max_swipes])."""
        for _ in range(max_swipes + 1):
            node = self.find(target)
            if node:
                return node
            self.swipe(up=up)
        raise WaitTimeout(f"[{self.name}] {as_sel(target)} not found after {max_swipes} swipes\n{self.describe_screen()}")

    # ---- input -------------------------------------------------------------

    def tap(self, target: str | Sel | Node, timeout: float = 15) -> Node:
        """Taps a node (waiting for it first when given a selector)."""
        node = target if isinstance(target, Node) else self.wait_for(target, timeout)
        self.tap_xy(*node.center)
        return node

    def tap_xy(self, x: int, y: int) -> None:
        """Taps a screen coordinate."""
        self.adb.shell(f"input tap {x} {y}")

    def type_text(self, text: str) -> None:
        """Types into the focused field (spaces become %s for `input text`)."""
        self.adb.shell("input text " + shlex.quote(text.replace(" ", "%s")))

    def key(self, keycode: str | int) -> None:
        """Sends one key event, e.g. "KEYCODE_BACK" or 4."""
        self.adb.shell(f"input keyevent {keycode}")

    def back(self) -> None:
        """Presses Back."""
        self.key("KEYCODE_BACK")

    def home(self) -> None:
        """Presses Home."""
        self.key("KEYCODE_HOME")

    def wake(self) -> None:
        """Turns the screen on and dismisses a swipe keyguard."""
        self.key("KEYCODE_WAKEUP")
        self.adb.shell("wm dismiss-keyguard")

    def screen_size(self) -> tuple[int, int]:
        """Physical (or override) screen size in pixels."""
        out = self.adb.shell("wm size")
        sizes = re.findall(r"(\d+)x(\d+)", out)
        w, h = sizes[-1] if sizes else ("1080", "2400")
        return int(w), int(h)

    def swipe(self, up: bool = True) -> None:
        """Scrolls content: [up] moves the finger up (shows content further down)."""
        w, h = self.screen_size()
        x, low, high = w // 2, int(h * 0.75), int(h * 0.30)
        start, end = (low, high) if up else (high, low)
        self.adb.shell(f"input swipe {x} {start} {x} {end} 350")

    # ---- apps --------------------------------------------------------------

    def launcher_activity(self, package: str) -> str | None:
        """``pkg/.Activity`` of [package]'s launcher entry, if it has one."""
        out = self.adb.shell(f"cmd package resolve-activity --brief -c android.intent.category.LAUNCHER {package}")
        lines = [ln.strip() for ln in out.splitlines() if "/" in ln]
        return lines[-1] if lines else None

    def launch(self, package: str) -> None:
        """Starts [package]'s launcher activity (brings an existing task forward)."""
        component = self.launcher_activity(package)
        if component:
            self.adb.shell(f"am start -n {component}")
        else:
            self.adb.shell(f"monkey -p {package} -c android.intent.category.LAUNCHER 1")

    def start_intent(self, args: str) -> str:
        """``am start`` with raw [args] (e.g. an action and a data URI)."""
        return self.adb.shell(f"am start {args}")

    def force_stop(self, package: str) -> None:
        """Force-stops [package]. Never use on Shield: it kills its accessibility service."""
        self.adb.shell(f"am force-stop {package}")

    def is_installed(self, package: str) -> bool:
        """Whether [package] is installed for user 0."""
        return f"package:{package}" in self.adb.shell(f"pm list packages {package}").split()

    def top_component(self) -> tuple[str, str]:
        """(package, activity) of the resumed activity, ("", "") if unknown."""
        out = self.adb.shell("dumpsys activity activities | grep -E 'topResumedActivity|ResumedActivity'")
        m = _TOP.search(out)
        if not m:
            m = _FOCUS.search(self.adb.shell("dumpsys window | grep mCurrentFocus"))
        return (m.group(1), m.group(2)) if m else ("", "")

    def focused_package(self) -> str:
        """The package owning the focused window (cheaper than a UI dump)."""
        m = _FOCUS.search(self.adb.shell("dumpsys window | grep mCurrentFocus"))
        return m.group(1) if m else ""

    def wait_top(self, package: str, activity_suffix: str = "", timeout: float = 15) -> None:
        """Waits until [package] (optionally its [activity_suffix]) is in front."""
        def probe() -> bool:
            pkg, act = self.top_component()
            return pkg == package and act.endswith(activity_suffix)
        wait_until(probe, timeout * self.scale, 0.5,
                   lambda: f"[{self.name}] {package}{activity_suffix} on top (top is {self.top_component()})")

    # ---- artifacts & health ---------------------------------------------------

    def screenshot(self, path: Path) -> None:
        """Saves a PNG of the screen."""
        path.write_bytes(self.adb.run("exec-out", "screencap", "-p", timeout=30))

    def save_dump(self, path: Path) -> None:
        """Saves the latest UI hierarchy XML (dumping now if possible)."""
        try:
            self.dump()
        except AdbError:
            pass
        path.write_text(self.last_xml or "<!-- no dump -->", encoding="utf-8")

    def clear_crashes(self) -> None:
        """Empties the crash log buffer, so [crashes] only sees new ones."""
        self.adb.shell("logcat -b crash -c")

    def crashes(self, packages: tuple[str, ...]) -> str:
        """Crash-buffer entries that mention any of [packages] ("" when clean)."""
        log = self.adb.shell("logcat -b crash -d", timeout=20)
        return log if any(p in log for p in packages) else ""

    def logcat_tail(self, lines: int = 400) -> str:
        """The last [lines] of the main log."""
        return self.adb.shell(f"logcat -d -t {lines}", timeout=30)

    def notifications(self, package: str) -> list[str]:
        """Posted notification records of [package] (raw dumpsys blocks)."""
        out = self.adb.shell("dumpsys notification --noredact", timeout=30)
        blocks = re.split(r"\n\s*NotificationRecord\(", out)
        return [b for b in blocks[1:] if f"pkg={package}" in b]

    def has_notification(self, package: str, text: str) -> bool:
        """Whether a notification of [package] contains [text]."""
        return any(text in b for b in self.notifications(package))

    def file_exists(self, path: str) -> bool:
        """Whether a path exists on the device."""
        return "yes" in self.adb.shell(f"[ -e {shlex.quote(path)} ] && echo yes || echo no")
