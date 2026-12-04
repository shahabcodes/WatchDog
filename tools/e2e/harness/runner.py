"""Test registry, per-test context with cleanup, the run loop and the report."""
from __future__ import annotations

import fnmatch
import json
import time
import traceback
from dataclasses import dataclass, field
from pathlib import Path
from typing import Any, Callable

from . import progress
from .config import CHILD_PACKAGE, PARENT_PACKAGE, Config
from .device import Device
from .firestore import Firestore
from .paths import ChildPaths


class SkipTest(Exception):
    """Raised (via ctx.skip) when a test can't run here; the reason is reported."""


@dataclass
class TestCase:
    """A registered scenario."""

    name: str
    func: Callable[["Context"], None]
    needs: tuple[str, ...]
    doc: str


REGISTRY: list[TestCase] = []


def test(name: str, needs: tuple[str, ...] = ("parent", "child")) -> Callable[[Callable[["Context"], None]], Callable[["Context"], None]]:
    """Registers a scenario. [needs] names the devices it drives ("parent", "child")."""
    def register(func: Callable[["Context"], None]) -> Callable[["Context"], None]:
        if any(t.name == name for t in REGISTRY):
            raise ValueError(f"duplicate test name: {name}")
        doc = (func.__doc__ or "").strip().splitlines()[0] if func.__doc__ else ""
        REGISTRY.append(TestCase(name, func, needs, doc))
        return func
    return register


def select(tests: list[TestCase], pattern: str | None) -> list[TestCase]:
    """Tests whose name contains [pattern] (or matches it as a glob); a comma
    separates several patterns (the dashboard sends the picked names that way)."""
    parts = [p.strip() for p in (pattern or "").split(",") if p.strip()]
    if not parts:
        return list(tests)
    return [t for t in tests if any(p in t.name or fnmatch.fnmatch(t.name, p) for p in parts)]


class Context:
    """What a test gets: config, Firestore, devices, paths and a cleanup stack."""

    def __init__(self, cfg: Config, fs: Firestore, devices: dict[str, Device], out_dir: Path, name: str) -> None:
        self.cfg = cfg
        self.fs = fs
        self.devices = devices
        self.out_dir = out_dir
        self.name = name
        self.paths = ChildPaths(cfg.child_uid)
        self.notes: list[str] = []
        self._cleanups: list[tuple[str, Callable[[], Any]]] = []
        self.state_file = cfg.out_root / ".state.json"

    @property
    def parent(self) -> Device:
        """The Watch Dog phone."""
        return self.devices["parent"]

    @property
    def child(self) -> Device:
        """The Shield phone."""
        return self.devices["child"]

    def t(self, seconds: float) -> float:
        """A timeout scaled by E2E_TIMEOUT_SCALE (for non-UI waits)."""
        return seconds * self.cfg.timeout_scale

    def cleanup(self, label: str, fn: Callable[[], Any]) -> None:
        """Registers [fn] to run after the test, pass or fail (LIFO)."""
        self._cleanups.append((label, fn))

    def run_cleanups(self) -> list[str]:
        """Runs the cleanup stack; returns the errors (if any)."""
        errors = []
        while self._cleanups:
            label, fn = self._cleanups.pop()
            try:
                fn()
            except Exception as e:  # keep cleaning up
                errors.append(f"cleanup '{label}': {e}")
        return errors

    def skip(self, reason: str) -> None:
        """Ends the test as SKIP with [reason]."""
        raise SkipTest(reason)

    def note(self, text: str) -> None:
        """Adds a line to the report (measurements, observations)."""
        self.notes.append(text)
        progress.emit("note", test=self.name, text=text)
        print(f"      . {text}", flush=True)

    def remember(self, key: str, value: Any) -> None:
        """Persists a small value across runs (tools/e2e/out/.state.json)."""
        data = self.recall_all()
        data[key] = value
        self.state_file.parent.mkdir(parents=True, exist_ok=True)
        self.state_file.write_text(json.dumps(data, indent=1), encoding="utf-8")

    def recall_all(self) -> dict[str, Any]:
        """Everything [remember] stored."""
        try:
            return json.loads(self.state_file.read_text(encoding="utf-8"))
        except (OSError, ValueError):
            return {}


@dataclass
class Result:
    """One test's outcome."""

    name: str
    status: str  # PASS / FAIL / SKIP
    seconds: float
    detail: str = ""
    notes: list[str] = field(default_factory=list)
    artifacts: list[str] = field(default_factory=list)


def _save_artifacts(ctx: Context, used: list[str]) -> list[str]:
    saved = []
    for role in used:
        dev = ctx.devices[role]
        base = ctx.out_dir / f"{ctx.name}__{role}"
        for suffix, action in (
            (".png", lambda p, d=dev: d.screenshot(p)),
            (".xml", lambda p, d=dev: d.save_dump(p)),
            (".logcat.txt", lambda p, d=dev: p.write_text(d.logcat_tail(), encoding="utf-8")),
        ):
            path = base.with_name(base.name + suffix)
            try:
                action(path)
                saved.append(path.name)
            except Exception as e:  # artifacts are best effort
                saved.append(f"{path.name} (failed: {e})")
    return saved


def run_one(tc: TestCase, cfg: Config, fs: Firestore, devices: dict[str, Device], out_dir: Path) -> Result:
    """Runs [tc] with setup (Home, clean crash log), cleanup and crash checks."""
    missing = [r for r in tc.needs if r not in devices]
    if missing:
        return Result(tc.name, "SKIP", 0.0, f"device(s) not available: {', '.join(missing)}")
    ctx = Context(cfg, fs, devices, out_dir, tc.name)
    used = list(tc.needs)
    start = time.monotonic()
    status, detail = "PASS", ""
    try:
        for role in used:
            devices[role].wake()
            devices[role].home()
            devices[role].clear_crashes()
        tc.func(ctx)
    except SkipTest as e:
        status, detail = "SKIP", str(e)
    except AssertionError as e:
        status, detail = "FAIL", str(e) or "assertion failed"
    except Exception as e:
        status, detail = "FAIL", f"{type(e).__name__}: {e}\n{traceback.format_exc(limit=6)}"
    artifacts = _save_artifacts(ctx, used) if status == "FAIL" else []
    errors = ctx.run_cleanups()
    for role in used:
        try:
            crash = devices[role].crashes((PARENT_PACKAGE, CHILD_PACKAGE))
        except Exception:
            crash = ""
        if crash:
            (out_dir / f"{tc.name}__{role}.crash.txt").write_text(crash, encoding="utf-8")
            status = "FAIL"
            detail = (detail + "\n" if detail else "") + f"app crash on {role}: see {tc.name}__{role}.crash.txt"
    if errors and status != "FAIL":
        status, detail = "FAIL", "; ".join(errors)
    elif errors:
        detail += "\n" + "; ".join(errors)
    return Result(tc.name, status, time.monotonic() - start, detail, ctx.notes, artifacts)


def write_report(results: list[Result], out_dir: Path, cfg: Config) -> Path:
    """Writes report.md (summary table + details) and returns its path."""
    counts = {s: sum(r.status == s for r in results) for s in ("PASS", "FAIL", "SKIP")}
    lines = [
        "# Watch Dog / Shield E2E report", "",
        f"- When: {time.strftime('%Y-%m-%d %H:%M:%S')}",
        f"- Parent: `{cfg.parent_serial}`  Child: `{cfg.child_serial}`  Firestore: `{cfg.firestore_host}`",
        f"- Result: **{counts['PASS']} passed, {counts['FAIL']} failed, {counts['SKIP']} skipped**", "",
        "| Test | Result | Time |", "|---|---|---|",
    ]
    lines += [f"| {r.name} | {r.status} | {r.seconds:.1f}s |" for r in results]
    for r in results:
        if r.status == "PASS" and not r.notes:
            continue
        lines += ["", f"## {r.name}: {r.status}", ""]
        if r.detail:
            lines += ["```", r.detail.strip(), "```"]
        lines += [f"- {n}" for n in r.notes]
        lines += [f"- artifact: `{a}`" for a in r.artifacts]
    path = out_dir / "report.md"
    path.write_text("\n".join(lines) + "\n", encoding="utf-8")
    return path
