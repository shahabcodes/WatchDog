"""A small adb wrapper bound to one device serial."""
from __future__ import annotations

import shlex
import subprocess
from dataclasses import dataclass


class AdbError(RuntimeError):
    """adb exited non-zero or timed out."""


@dataclass
class Adb:
    """Runs adb commands against [serial] with the adb binary at [path]."""

    path: str
    serial: str
    default_timeout: float = 30.0

    def run(self, *args: str, timeout: float | None = None, check: bool = False) -> bytes:
        """Runs ``adb -s SERIAL args...`` and returns raw stdout."""
        cmd = [self.path, "-s", self.serial, *args]
        try:
            proc = subprocess.run(cmd, capture_output=True, timeout=timeout or self.default_timeout)
        except subprocess.TimeoutExpired as e:
            raise AdbError(f"timeout: {' '.join(args)}") from e
        except FileNotFoundError as e:
            raise AdbError(f"adb not found at {self.path!r} (set ADB)") from e
        if check and proc.returncode != 0:
            err = proc.stderr.decode("utf-8", "replace").strip()
            raise AdbError(f"adb {' '.join(args)} failed ({proc.returncode}): {err}")
        return proc.stdout

    def text(self, *args: str, timeout: float | None = None, check: bool = False) -> str:
        """Like [run] but decoded as UTF-8."""
        return self.run(*args, timeout=timeout, check=check).decode("utf-8", "replace")

    def shell(self, command: str, timeout: float | None = None, check: bool = False) -> str:
        """Runs one shell command line on the device (already quoted by the caller)."""
        return self.text("shell", command, timeout=timeout, check=check)

    def shell_args(self, *args: str, timeout: float | None = None) -> str:
        """Runs a device shell command, quoting each argument."""
        return self.shell(" ".join(shlex.quote(a) for a in args), timeout=timeout)

    def state(self) -> str:
        """``device`` when online; ``offline``/``unknown`` otherwise."""
        try:
            return self.text("get-state", timeout=10).strip() or "unknown"
        except AdbError:
            return "unknown"
