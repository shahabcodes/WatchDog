"""Records the startup profiles shipped in Watch Dog and Shield.

A startup (baseline) profile lists the classes and methods an app uses when it
opens and on its main screens. Android compiles that code when the app is
installed or updated instead of interpreting it until it has seen it used, which
is what makes the first launch after an update slow.

How it is recorded: the usage Android has noted for each app is cleared, the
end-to-end smoke tests walk both apps through their main screens on the test
phones, and Android's own record of what ran is dumped (`pm dump-profiles`) and
saved as `<app>/src/main/baseline-prof.txt`. The Android Gradle Plugin packs that
file into every non-debuggable build, and R8 renames its entries for shrunk ones.

Needs the same setup as tools/e2e (emulators running, apps installed and paired).
Run it after large changes to startup or the main screens:

    python tools/profile/make_profiles.py
"""

from __future__ import annotations

import re
import subprocess
import sys
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent.parent
sys.path.insert(0, str(ROOT / "tools" / "e2e"))

from harness.config import CHILD_PACKAGE, PARENT_PACKAGE, default_adb, load_config  # noqa: E402

# The screens most launches go through. Each test starts its app, so every launch adds to the record.
JOURNEYS = (
    "smoke_parent_launch,smoke_parent_tabs,apps_list_opens_on_most_used,parent_two_factor_screen,"
    "smoke_child_launch,smoke_child_tabs"
)
# A profile line: optional flags (H hot, S used at startup, P used after startup), then a class or method.
RULE = re.compile(r"^([HSP]*)L[\w/$-]+;(->.*)?$")


def adb(serial: str, *args: str) -> str:
    done = subprocess.run([default_adb(), "-s", serial, *args], capture_output=True, text=True, check=False)
    return done.stdout


def keep(line: str) -> bool:
    """Classes, and methods that are hot or used at startup; code only touched later is left to Android."""
    match = RULE.match(line)
    if match is None:
        return False
    flags, method = match.group(1), match.group(2)
    return method is None or "H" in flags or "S" in flags


def record(serial: str, package: str, module: str) -> None:
    adb(serial, "shell", f"killall -s SIGUSR1 {package}")  # asks the app to write down what it has used
    time.sleep(5)
    adb(serial, "shell", f"pm dump-profiles --dump-classes-and-methods {package}")
    dumped = adb(serial, "shell", f"cat /data/misc/profman/{package}-primary.prof.txt")
    rules = sorted({line.strip() for line in dumped.splitlines() if keep(line.strip())})
    if not rules:
        raise SystemExit(f"No profile came back for {package} on {serial}")
    target = ROOT / module / "src" / "main" / "baseline-prof.txt"
    target.write_text("\n".join(rules) + "\n", encoding="utf-8", newline="\n")
    print(f"{module}: {len(rules)} entries -> {target.relative_to(ROOT)}")


def main() -> None:
    config = load_config()
    apps = ((config.parent_serial, PARENT_PACKAGE, "parent-app"), (config.child_serial, CHILD_PACKAGE, "child-app"))
    for serial, package, _module in apps:
        adb(serial, "shell", f"cmd package compile --reset {package}")
    ran = subprocess.run([sys.executable, "run.py", "-k", JOURNEYS], cwd=ROOT / "tools" / "e2e", check=False)
    if ran.returncode != 0:
        raise SystemExit("The journeys failed; no profile was written")
    for serial, package, module in apps:
        record(serial, package, module)


if __name__ == "__main__":
    main()
