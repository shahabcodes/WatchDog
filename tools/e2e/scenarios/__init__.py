"""Scenario modules, imported in run order (each registers its tests)."""
from __future__ import annotations

import importlib

MODULES = (
    "smoke",
    "ui_audit",
    "real_world",
    "blocking",
    "focus",
    "ask",
    "messages",
    "install_guard",
    "settings_lock",
    "screenshots",
    "location",
    "child_locks",
    "one_rule",
    "subscription",
    "offline",
    "two_phones",
    "upgrade",
    "push_widgets",
    "parent_account",
    "pairing",
)


def load_all() -> None:
    """Imports every scenario module so its @test functions register."""
    for name in MODULES:
        importlib.import_module(f"{__name__}.{name}")
