"""Polling helpers: wait on a condition instead of sleeping a fixed time."""
from __future__ import annotations

import time
from typing import Callable, TypeVar

T = TypeVar("T")


class WaitTimeout(AssertionError):
    """A condition did not hold in time (a test failure, not an error)."""


def wait_until(
    probe: Callable[[], T | None],
    timeout: float,
    interval: float = 0.5,
    message: str | Callable[[], str] = "condition",
) -> T:
    """Calls [probe] until it returns something truthy; returns that value.

    Raises [WaitTimeout] after [timeout] seconds. Exceptions from the probe
    propagate (a broken probe should fail loudly, not be retried forever).
    """
    deadline = time.monotonic() + timeout
    while True:
        value = probe()
        if value:
            return value
        if time.monotonic() >= deadline:
            text = message() if callable(message) else message
            raise WaitTimeout(f"timed out after {timeout:.0f}s waiting for {text}")
        time.sleep(interval)


def pause(seconds: float) -> None:
    """A deliberate, documented settle delay (only where no observable state exists)."""
    time.sleep(seconds)


def now_ms() -> int:
    """Host wall-clock time in epoch millis."""
    return int(time.time() * 1000)
