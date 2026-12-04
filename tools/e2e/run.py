"""Runs the Watch Dog / Shield end-to-end suite.

    python tools/e2e/run.py [--list] [-k PATTERN] [--parent SERIAL] [--child SERIAL]

Exit code: 0 all passed/skipped, 1 a test failed, 2 the environment isn't ready.
See tools/e2e/README.md.
"""
from __future__ import annotations

import argparse
import os
import sys
import time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))

from harness import progress  # noqa: E402
from harness.adb import Adb  # noqa: E402
from harness.config import CHILD_PACKAGE, PARENT_PACKAGE, Config, load_config  # noqa: E402
from harness.device import Device  # noqa: E402
from harness.firestore import Firestore, FirestoreError  # noqa: E402
from harness.runner import REGISTRY, Result, TestCase, run_one, select, write_report  # noqa: E402
from scenarios import load_all  # noqa: E402


def parse_args(argv: list[str]) -> argparse.Namespace:
    p = argparse.ArgumentParser(description="Watch Dog / Shield end-to-end tests")
    p.add_argument("--list", action="store_true", help="list the tests and exit (no devices needed)")
    p.add_argument("-k", dest="pattern", help="run tests whose name contains PATTERN (or matches the glob); comma-separate several")
    p.add_argument("--parent", help="parent (Watch Dog) serial, default emulator-5556 / $E2E_PARENT_SERIAL")
    p.add_argument("--child", help="child (Shield) serial, default emulator-5560 / $E2E_CHILD_SERIAL")
    p.add_argument("--push", action="store_true", help="also run tests that need FCM pushes (= E2E_PUSH=1)")
    p.add_argument("--keep-going", action="store_true", help="run even if the pre-flight check fails")
    return p.parse_args(argv)


def preflight(cfg: Config, fs: Firestore, tests: list[TestCase]) -> tuple[dict[str, Device], list[str]]:
    """Checks Firestore, devices and installed apps; returns usable devices + problems."""
    problems: list[str] = []
    try:
        fs.ping()
    except FirestoreError as e:
        problems.append(str(e))
    roles = {r for t in tests for r in t.needs}
    wanted = {"parent": (cfg.parent_serial, PARENT_PACKAGE), "child": (cfg.child_serial, CHILD_PACKAGE)}
    devices: dict[str, Device] = {}
    for role in sorted(roles):
        serial, package = wanted[role]
        dev = Device(Adb(cfg.adb, serial), role, cfg.timeout_scale)
        state = dev.adb.state()
        if state != "device":
            problems.append(f"{role} {serial}: adb state '{state}'")
            continue
        if not dev.is_installed(package):
            problems.append(f"{role} {serial}: {package} is not installed")
            continue
        devices[role] = dev
    return devices, problems


def main(argv: list[str]) -> int:
    for stream in (sys.stdout, sys.stderr):  # app texts contain "·", "—", "…"
        if hasattr(stream, "reconfigure"):
            stream.reconfigure(errors="replace")
    args = parse_args(argv)
    load_all()
    tests = select(REGISTRY, args.pattern)
    if args.list:
        for t in tests:
            print(f"{t.name:<45} [{','.join(t.needs) or '-'}] {t.doc}")
        print(f"{len(tests)} tests")
        return 0
    if not tests:
        print(f"no test matches {args.pattern!r}", file=sys.stderr)
        return 2
    cfg = load_config({"parent_serial": args.parent, "child_serial": args.child})
    if args.push:
        cfg.push = True
    fs = Firestore(cfg.firestore_base)
    out_dir = cfg.out_root / time.strftime("%Y%m%d-%H%M%S")
    out_dir.mkdir(parents=True, exist_ok=True)
    progress.start(out_dir)
    progress.emit("run_start", parent=cfg.parent_serial, child=cfg.child_serial, pid=os.getpid(),
                  tests=[{"name": t.name, "needs": list(t.needs), "doc": t.doc} for t in tests])
    devices, problems = preflight(cfg, fs, tests)
    for p in problems:
        print(f"PRE-FLIGHT: {p}", file=sys.stderr)
    progress.emit("preflight", problems=problems)
    if problems and not args.keep_going:
        print("Environment not ready (see tools/e2e/README.md); use --keep-going to run anyway.", file=sys.stderr)
        progress.emit("run_end", aborted="environment not ready", passed=0, failed=0, skipped=0)
        return 2
    print(f"Running {len(tests)} tests; artifacts in {out_dir}")
    results: list[Result] = []
    stopped = False
    for t in tests:
        if progress.stop_requested():
            stopped = True
            print("  stop requested: the remaining tests were not run", flush=True)
            break
        print(f"  {t.name} ...", flush=True)
        progress.emit("test_start", test=t.name)
        r = run_one(t, cfg, fs, devices, out_dir)
        results.append(r)
        first = r.detail.strip().splitlines()[0] if r.detail.strip() else ""
        print(f"  {r.status:<4} {t.name} ({r.seconds:.1f}s){'  ' + first if first else ''}", flush=True)
        progress.emit("test_end", test=t.name, status=r.status, seconds=round(r.seconds, 1),
                      detail=r.detail, notes=r.notes, artifacts=r.artifacts)
    report = write_report(results, out_dir, cfg)
    failed = sum(r.status == "FAIL" for r in results)
    skipped = sum(r.status == "SKIP" for r in results)
    print(f"\n{len(results) - failed} ok / {failed} failed. Report: {report}")
    progress.emit("run_end", passed=len(results) - failed - skipped, failed=failed, skipped=skipped,
                  stopped=stopped, report=report.name)
    return 1 if failed else 0

if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
