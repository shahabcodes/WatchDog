"""A local web dashboard for the end-to-end suite: pick tests, run them, and watch
each test, the current step and both phones' screens live.

    python tools/e2e/dashboard.py [--port 8765] [--no-open]

It only listens on 127.0.0.1. Runs started from the command line (run.py) show up
too: the dashboard reads each run's ``progress.jsonl`` in tools/e2e/out/.
See tools/e2e/README.md ("Dashboard").
"""
from __future__ import annotations

import argparse
import json
import os
import subprocess
import sys
import threading
import time
import webbrowser
from http import HTTPStatus
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from typing import Any
from urllib.parse import parse_qs, urlparse

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

from harness import progress  # noqa: E402
from harness.adb import Adb, AdbError  # noqa: E402
from harness.config import load_config  # noqa: E402
from harness.firestore import Firestore, FirestoreError  # noqa: E402
from harness.runner import REGISTRY  # noqa: E402
from scenarios import load_all  # noqa: E402

PAGE = HERE / "dashboard" / "index.html"
SCREEN_CACHE_S = 1.0
# A run with no event for this long and no live process is shown as interrupted.
STALE_S = 600
ARTIFACT_TYPES = {".png": "image/png", ".xml": "text/xml; charset=utf-8", ".txt": "text/plain; charset=utf-8",
                  ".md": "text/plain; charset=utf-8", ".jsonl": "text/plain; charset=utf-8"}


def pid_alive(pid: int) -> bool:
    """Whether process [pid] is still running (os.kill(pid, 0) would kill it on Windows)."""
    if pid <= 0:
        return False
    if os.name == "nt":
        import ctypes
        kernel = ctypes.windll.kernel32
        handle = kernel.OpenProcess(0x1000, False, pid)  # PROCESS_QUERY_LIMITED_INFORMATION
        if not handle:
            return False
        code = ctypes.c_ulong()
        ok = kernel.GetExitCodeProcess(handle, ctypes.byref(code))
        kernel.CloseHandle(handle)
        return bool(ok) and code.value == 259  # STILL_ACTIVE
    try:
        os.kill(pid, 0)
    except OSError:
        return False
    return True


def read_events(run_dir: Path, after: int = 0) -> list[dict[str, Any]]:
    """Events of a run from line [after] on (a half-written last line is left for later)."""
    path = run_dir / progress.FILE_NAME
    try:
        lines = path.read_text(encoding="utf-8").splitlines()
    except OSError:
        return []
    out = []
    for line in lines[after:]:
        try:
            out.append(json.loads(line))
        except ValueError:
            break
    return out


class Runs:
    """The run folders under out/, and the run this dashboard started (if any)."""

    def __init__(self, out_root: Path) -> None:
        self.out_root = out_root
        self.proc: subprocess.Popen[bytes] | None = None
        self.lock = threading.Lock()

    @property
    def console_log(self) -> Path:
        return self.out_root / ".dashboard-console.log"

    def dirs(self) -> list[Path]:
        if not self.out_root.exists():
            return []
        found = [d for d in self.out_root.iterdir() if d.is_dir() and ((d / progress.FILE_NAME).exists() or (d / "report.md").exists())]
        return sorted(found, key=lambda d: d.name, reverse=True)

    def summary(self, run_dir: Path) -> dict[str, Any]:
        events = read_events(run_dir)
        info: dict[str, Any] = {"id": run_dir.name, "total": 0, "passed": 0, "failed": 0, "skipped": 0, "state": "done"}
        if not events:  # a run from before progress events: the report has the counts
            report = run_dir / "report.md"
            text = report.read_text(encoding="utf-8", errors="replace") if report.exists() else ""
            for line in text.splitlines():
                if line.startswith("- Result:"):
                    nums = [int(w) for w in line.replace("*", " ").split() if w.isdigit()]
                    if len(nums) == 3:
                        info.update(passed=nums[0], failed=nums[1], skipped=nums[2], total=sum(nums))
            return info
        start = next((e for e in events if e["kind"] == "run_start"), {})
        info["total"] = len(start.get("tests", []))
        for e in events:
            if e["kind"] == "test_end":
                key = {"PASS": "passed", "FAIL": "failed", "SKIP": "skipped"}.get(e.get("status", ""), "")
                if key:
                    info[key] += 1
        end = next((e for e in events if e["kind"] == "run_end"), None)
        if end:
            info["state"] = "aborted" if end.get("aborted") else "stopped" if end.get("stopped") else "done"
            info["aborted"] = end.get("aborted", "")
        elif self.alive(start.get("pid", 0)) or time.time() - events[-1]["t"] < 30:
            info["state"] = "running"
        else:
            info["state"] = "interrupted"
        return info

    def alive(self, pid: int) -> bool:
        if self.proc is not None and self.proc.pid == pid:
            return self.proc.poll() is None
        return pid_alive(pid)

    def current(self) -> dict[str, Any] | None:
        """The running run, if any (started here or from the command line)."""
        for d in self.dirs()[:3]:
            s = self.summary(d)
            if s["state"] == "running":
                return s
        if self.proc is not None and self.proc.poll() is None:
            return {"id": "", "state": "starting"}
        return None

    def start(self, tests: list[str] | None, push: bool, keep_going: bool) -> str:
        with self.lock:
            if self.current():
                raise RuntimeError("a run is already going")
            args = [sys.executable, str(HERE / "run.py")]
            if tests:
                args += ["-k", ",".join(tests)]
            if push:
                args.append("--push")
            if keep_going:
                args.append("--keep-going")
            self.out_root.mkdir(parents=True, exist_ok=True)
            log = self.console_log.open("wb")
            env = dict(os.environ, PYTHONUNBUFFERED="1", PYTHONIOENCODING="utf-8")
            flags = subprocess.CREATE_NEW_PROCESS_GROUP if os.name == "nt" else 0
            self.proc = subprocess.Popen(args, cwd=str(HERE.parent.parent), stdout=log, stderr=subprocess.STDOUT,
                                         env=env, creationflags=flags)
            log.close()
            return " ".join(args[1:])

    def stop(self, now: bool) -> str:
        cur = self.current()
        if not cur:
            return "nothing is running"
        run_dir = self.out_root / cur["id"] if cur.get("id") else None
        if not now:
            if run_dir is None:
                return "the run hasn't started yet"
            (run_dir / progress.STOP_FILE).write_text("stop", encoding="utf-8")
            return "stopping after the current test"
        pid = self.proc.pid if self.proc is not None and self.proc.poll() is None else 0
        if not pid and run_dir is not None:
            start = next((e for e in read_events(run_dir) if e["kind"] == "run_start"), {})
            pid = int(start.get("pid", 0))
        if not pid:
            return "couldn't find the run's process"
        if self.proc is not None and self.proc.pid == pid:
            self.proc.kill()
        elif os.name == "nt":
            subprocess.run(["taskkill", "/PID", str(pid), "/T", "/F"], capture_output=True, check=False)
        else:
            os.kill(pid, 9)
        if run_dir is not None:
            progress_file = run_dir / progress.FILE_NAME
            with progress_file.open("a", encoding="utf-8") as f:
                f.write(json.dumps({"t": time.time(), "kind": "run_end", "aborted": "killed from the dashboard",
                                    "passed": 0, "failed": 0, "skipped": 0}) + "\n")
        return "killed: this test's cleanup did not run, so check the seeded data (README)"


class Screens:
    """Phone screenshots, cached briefly so several viewers don't hammer adb."""

    def __init__(self, adb: str, serials: dict[str, str]) -> None:
        self.adbs = {role: Adb(adb, serial) for role, serial in serials.items()}
        self.cache: dict[str, tuple[float, bytes]] = {}
        self.lock = threading.Lock()

    def png(self, role: str) -> bytes:
        adb = self.adbs[role]
        with self.lock:
            hit = self.cache.get(role)
            if hit and time.time() - hit[0] < SCREEN_CACHE_S:
                return hit[1]
        data = adb.run("exec-out", "screencap", "-p", timeout=15)
        if not data.startswith(b"\x89PNG"):
            raise AdbError(f"{role}: no screenshot")
        with self.lock:
            self.cache[role] = (time.time(), data)
        return data


class App:
    def __init__(self) -> None:
        load_all()
        self.cfg = load_config({})
        self.runs = Runs(self.cfg.out_root)
        self.screens = Screens(self.cfg.adb, {"parent": self.cfg.parent_serial, "child": self.cfg.child_serial})
        self.fs = Firestore(self.cfg.firestore_base)

    def tests(self) -> list[dict[str, Any]]:
        return [{"name": t.name, "needs": list(t.needs), "doc": t.doc, "group": t.func.__module__.rsplit(".", 1)[-1]}
                for t in REGISTRY]

    def environment(self) -> dict[str, Any]:
        env: dict[str, Any] = {}
        try:
            self.fs.ping()
            env["firestore"] = {"ok": True, "text": self.cfg.firestore_host}
        except FirestoreError as e:
            env["firestore"] = {"ok": False, "text": str(e).splitlines()[0][:120]}
        for role, adb in self.screens.adbs.items():
            try:
                state = adb.state()
            except Exception as e:  # adb missing, etc.
                state = str(e)[:80]
            env[role] = {"ok": state == "device", "text": f"{adb.serial}: {state}"}
        return env


def make_handler(app: App, port: int) -> type[BaseHTTPRequestHandler]:
    allowed_origins = {f"http://127.0.0.1:{port}", f"http://localhost:{port}"}

    class Handler(BaseHTTPRequestHandler):
        def log_message(self, fmt: str, *args: Any) -> None:  # quiet: the page polls every second
            pass

        def send(self, code: int, body: bytes, ctype: str) -> None:
            self.send_response(code)
            self.send_header("Content-Type", ctype)
            self.send_header("Content-Length", str(len(body)))
            self.send_header("Cache-Control", "no-store")
            self.end_headers()
            self.wfile.write(body)

        def json(self, data: Any, code: int = 200) -> None:
            self.send(code, json.dumps(data, ensure_ascii=False).encode("utf-8"), "application/json; charset=utf-8")

        def do_GET(self) -> None:
            url = urlparse(self.path)
            parts = [p for p in url.path.split("/") if p]
            query = parse_qs(url.query)
            try:
                if not parts:
                    self.send(200, PAGE.read_bytes(), "text/html; charset=utf-8")
                elif parts == ["api", "tests"]:
                    self.json(app.tests())
                elif parts == ["api", "runs"]:
                    self.json([app.runs.summary(d) for d in app.runs.dirs()[:40]])
                elif parts == ["api", "status"]:
                    self.json({"current": app.runs.current(), "console": self.console_tail()})
                elif parts == ["api", "environment"]:
                    self.json(app.environment())
                elif len(parts) == 4 and parts[:2] == ["api", "runs"] and parts[3] == "events":
                    run_dir = self.run_dir(parts[2])
                    after = int(query.get("after", ["0"])[0])
                    events = read_events(run_dir, after)
                    self.json({"events": events, "next": after + len(events), "summary": app.runs.summary(run_dir)})
                elif len(parts) == 5 and parts[:2] == ["api", "runs"] and parts[3] == "files":
                    self.artifact(self.run_dir(parts[2]), parts[4])
                elif len(parts) == 3 and parts[:2] == ["api", "screen"] and parts[2] in ("parent", "child"):
                    self.send(200, app.screens.png(parts[2]), "image/png")
                else:
                    self.json({"error": "not found"}, 404)
            except (AdbError, OSError, subprocess.SubprocessError) as e:
                self.json({"error": str(e)[:300]}, 503)
            except ValueError as e:
                self.json({"error": str(e)}, 400)

        def do_POST(self) -> None:
            origin = self.headers.get("Origin", "")
            if origin and origin not in allowed_origins:
                self.json({"error": "cross-site request refused"}, 403)
                return
            if "application/json" not in self.headers.get("Content-Type", ""):
                self.json({"error": "send JSON"}, 415)
                return
            length = int(self.headers.get("Content-Length", "0") or 0)
            body = json.loads(self.rfile.read(length) or b"{}")
            path = urlparse(self.path).path
            try:
                if path == "/api/run":
                    names = {t.name for t in REGISTRY}
                    tests = [t for t in body.get("tests") or [] if t in names]
                    cmd = app.runs.start(tests or None, bool(body.get("push")), bool(body.get("keepGoing")))
                    self.json({"ok": True, "text": f"started: {cmd}"})
                elif path == "/api/stop":
                    self.json({"ok": True, "text": app.runs.stop(bool(body.get("now")))})
                else:
                    self.json({"error": "not found"}, 404)
            except RuntimeError as e:
                self.json({"error": str(e)}, 409)

        def run_dir(self, run_id: str) -> Path:
            if not run_id.replace("-", "").isdigit():
                raise ValueError("bad run id")
            path = app.runs.out_root / run_id
            if not path.is_dir():
                raise ValueError("no such run")
            return path

        def artifact(self, run_dir: Path, name: str) -> None:
            path = (run_dir / name).resolve()
            ctype = ARTIFACT_TYPES.get(path.suffix.lower())
            if path.parent != run_dir.resolve() or ctype is None or not path.is_file():
                self.json({"error": "not found"}, 404)
                return
            self.send(200, path.read_bytes(), ctype)

        def console_tail(self) -> str:
            try:
                text = app.runs.console_log.read_text(encoding="utf-8", errors="replace")
            except OSError:
                return ""
            return "\n".join(text.splitlines()[-40:])

    return Handler


def main(argv: list[str]) -> int:
    p = argparse.ArgumentParser(description="Live dashboard for the Watch Dog / Shield E2E suite")
    p.add_argument("--port", type=int, default=int(os.environ.get("E2E_DASH_PORT", "8765")))
    p.add_argument("--no-open", action="store_true", help="don't open the browser")
    args = p.parse_args(argv)
    app = App()
    server = ThreadingHTTPServer(("127.0.0.1", args.port), make_handler(app, args.port))
    url = f"http://127.0.0.1:{args.port}/"
    print(f"E2E dashboard on {url}  (Ctrl+C to quit; a run it started keeps going)", flush=True)
    if not args.no_open:
        threading.Timer(0.5, lambda: webbrowser.open(url)).start()
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        pass
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
