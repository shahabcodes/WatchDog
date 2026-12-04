"""Live progress for the dashboard (tools/e2e/dashboard.py).

Each run appends JSON lines to ``<out dir>/progress.jsonl``: run_start, test_start,
step (what a phone is being asked to do), note, test_end, run_end. Nothing is
written until [start] is called, so the harness works the same without it.
A ``STOP`` file in the out dir asks the run to stop after the current test.
"""
from __future__ import annotations

import json
import threading
import time
from pathlib import Path
from typing import Any

FILE_NAME = "progress.jsonl"
STOP_FILE = "STOP"

_path: Path | None = None
_lock = threading.Lock()


def start(out_dir: Path) -> None:
    """Starts writing events for the run whose artifacts go to [out_dir]."""
    global _path
    _path = out_dir / FILE_NAME


def emit(kind: str, **fields: Any) -> None:
    """Appends one event (best effort: progress never fails a test)."""
    if _path is None:
        return
    record = {"t": round(time.time(), 3), "kind": kind, **fields}
    try:
        with _lock, _path.open("a", encoding="utf-8") as f:
            f.write(json.dumps(record, ensure_ascii=False, default=str) + "\n")
    except OSError:
        pass


def step(role: str, text: str) -> None:
    """One action on a phone (or "data" for Firestore), shown as the live step."""
    emit("step", role=role, text=text)


def stop_requested() -> bool:
    """Whether the dashboard asked this run to stop after the current test."""
    return _path is not None and (_path.parent / STOP_FILE).exists()
