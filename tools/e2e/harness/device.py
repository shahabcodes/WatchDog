"""One phone, driven through adb + uiautomator dumps."""
from __future__ import annotations

import hashlib
import re
import shlex
import struct
import zlib
from pathlib import Path

from . import progress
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

    def step(self, text: str) -> None:
        """Reports what this phone is being asked to do (dashboard live view)."""
        progress.step(self.name, text)

    # ---- UI tree ---------------------------------------------------------

    def dump(self) -> list[Node]:
        """The current UI hierarchy (retried: dumps fail while the UI animates)."""
        last_error = ""
        for _ in range(4):
            try:
                raw = self._dump_once()
            except AdbError as e:  # a dump can hang while the screen changes: try again
                last_error = str(e)
                continue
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

    def _dump_once(self) -> str:
        raw = self.adb.text("exec-out", "uiautomator", "dump", "/dev/tty", timeout=20)
        if "could not get idle state" in raw:
            return self._dump_without_animations()
        if "<hierarchy" not in raw:
            # Remove the previous file first: a failed dump leaves it in place, and
            # reading it back showed an old screen as if it were the current one.
            self.adb.shell("rm -f /sdcard/e2e_ui.xml; uiautomator dump /sdcard/e2e_ui.xml", timeout=20)
            raw = self.adb.text("exec-out", "cat", "/sdcard/e2e_ui.xml", timeout=10)
        return raw

    def _dump_without_animations(self) -> str:
        """A dump of a screen that never goes idle (an endless animation, like the
        ring screen): animations are switched off just for the dump, then restored."""
        old = self.adb.shell("settings get global animator_duration_scale").strip()
        self.adb.shell("settings put global animator_duration_scale 0")
        try:
            return self.adb.text("exec-out", "uiautomator", "dump", "/dev/tty", timeout=20)
        finally:
            restore = "settings delete global animator_duration_scale" if old in ("", "null") else                 f"settings put global animator_duration_scale {old}"
            self.adb.shell(restore)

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
        self.step(f"wait for {as_sel(target)}")
        try:
            return wait_until(lambda: self._readable(lambda: self.find(target)), timeout * self.scale, interval,
                              f"[{self.name}] {as_sel(target)}")
        except WaitTimeout as e:
            raise WaitTimeout(f"{e}\n--- {self.name} screen ---\n{self.describe_screen()}") from None

    def wait_any(self, targets: list[str | Sel], timeout: float = 15) -> tuple[int, Node]:
        """Waits until one of [targets] shows; returns (index, node)."""
        self.step("wait for any of " + ", ".join(str(as_sel(t)) for t in targets))
        def probe() -> tuple[int, Node] | None:
            try:
                nodes = self.dump()
            except AdbError:  # no window to read yet (an app still starting): keep waiting
                return None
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
        wait_until(lambda: self._readable(lambda: not self.exists(target)), timeout * self.scale, 0.4,
                   f"[{self.name}] {as_sel(target)} to go away")

    @staticmethod
    def _readable(probe):  # type: ignore[no-untyped-def]
        """[probe]'s value, or None while the screen can't be read at all: an app that is
        still starting (slowly, on a slow connection) has no window for uiautomator yet,
        and a wait should go on until its own time is up instead of ending in an adb error."""
        try:
            return probe()
        except AdbError:
            return None

    def scroll_to(self, target: str | Sel, max_swipes: int = 8, up: bool = True) -> Node:
        """Swipes the content until [target] shows, then the other way if a list kept
        an earlier scroll position (fails after [max_swipes] each way)."""
        self.step(f"scroll to {as_sel(target)}")
        for direction in (up, not up):
            for _ in range(max_swipes + 1):
                node = self.find(target)
                if node:
                    return node
                self.swipe(up=direction)
        raise WaitTimeout(f"[{self.name}] {as_sel(target)} not found after {max_swipes} swipes\n{self.describe_screen()}")

    # ---- input -------------------------------------------------------------

    def tap(self, target: str | Sel | Node, timeout: float = 15) -> Node:
        """Taps a node (waiting for it first when given a selector)."""
        node = target if isinstance(target, Node) else self.wait_for(target, timeout)
        self.step(f"tap '{node.text or node.desc or node.res_id}'")
        self.tap_xy(*node.center)
        return node

    def tap_xy(self, x: int, y: int) -> None:
        """Taps a screen coordinate."""
        self.adb.shell(f"input tap {x} {y}")

    def type_text(self, text: str) -> None:
        """Types into the focused field (spaces become %s for `input text`)."""
        self.step(f"type {len(text)} characters")  # never the text: it may be a password
        self.adb.shell("input text " + shlex.quote(text.replace(" ", "%s")))

    def key(self, keycode: str | int) -> None:
        """Sends one key event, e.g. "KEYCODE_BACK" or 4."""
        self.adb.shell(f"input keyevent {keycode}")

    def back(self) -> None:
        """Presses Back."""
        self.step("press Back")
        self.key("KEYCODE_BACK")

    def leave(self, arrow: str | Sel = Sel(desc="Back")) -> None:
        """Leaves a sub-screen: its Back [arrow] when it is on screen, else the phone's
        Back key (a screen scrolled down has scrolled its own arrow out of view)."""
        node = self.find(arrow)
        if node:
            self.tap(node)
        else:
            self.back()

    def home(self) -> None:
        """Presses Home."""
        self.step("press Home")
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
        # Both ways stay in the lower part: a fixed header (Apps tab filters) ends
        # around 40% down, and a swipe starting on it scrolls nothing.
        x, low, high = w // 2, int(h * 0.80), int(h * 0.45)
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
        self.step(f"open {package}")
        component = self.launcher_activity(package)
        if component:
            self.adb.shell(f"am start -n {component}")
        else:
            self.adb.shell(f"monkey -p {package} -c android.intent.category.LAUNCHER 1")

    def start_intent(self, args: str) -> str:
        """``am start`` with raw [args] (e.g. an action and a data URI)."""
        self.step(f"start {args}")
        return self.adb.shell(f"am start {args}")

    def force_stop(self, package: str) -> None:
        """Force-stops [package]. Never use on Shield: it kills its accessibility service."""
        self.step(f"force-stop {package}")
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

    def screenshot_raw(self) -> bytes:
        """The screen as raw RGBA (``screencap`` without ``-p``: no PNG to decode)."""
        return self.adb.run("exec-out", "screencap", timeout=30)

    def screen_look(self) -> tuple[str, bytes]:
        """(fingerprint, raw screenshot) of the screen now. The fingerprint leaves out the
        status bar (its clock changes by itself): two equal ones mean the screen looked
        the same. A screenshot takes a fraction of the time of a UI dump, so this can
        time what a dump is too slow for."""
        raw = self.screenshot_raw()
        width, height = struct.unpack_from("<II", raw, 0)
        header = len(raw) - width * height * 4
        if header < 0 or header > 64:
            raise AdbError(f"[{self.name}] unexpected screencap size ({len(raw)} bytes for {width}x{height})")
        return hashlib.sha1(raw[header + int(height * 0.05) * width * 4:]).hexdigest(), raw

    @staticmethod
    def save_raw_png(raw: bytes, path: Path) -> None:
        """Writes a raw screenshot ([screenshot_raw]) as a PNG (evidence for a report)."""
        width, height = struct.unpack_from("<II", raw, 0)
        pixels = raw[len(raw) - width * height * 4:]
        row = width * 4
        lines = b"".join(b"\x00" + pixels[y * row:(y + 1) * row] for y in range(height))

        def chunk(kind: bytes, data: bytes) -> bytes:
            return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))
        path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0))
                         + chunk(b"IDAT", zlib.compress(lines, 3)) + chunk(b"IEND", b""))

    def density(self) -> float:
        """Pixels per dp (``wm density`` / 160), override first."""
        found = re.findall(r"(\d+)", self.adb.shell("wm density"))
        return int(found[-1]) / 160 if found else 2.625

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
