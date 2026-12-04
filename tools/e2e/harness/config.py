"""Suite configuration: CLI flags > environment > tools/e2e/.env > defaults.

Nothing secret is hard-coded. Test-account credentials (only needed by a test
that signs in; none does today) are read from E2E_PARENT_EMAIL /
E2E_PARENT_PASSWORD in the environment or the untracked tools/e2e/.env.
"""
from __future__ import annotations

import os
from dataclasses import dataclass, field
from pathlib import Path

E2E_DIR = Path(__file__).resolve().parent.parent
ENV_FILE = E2E_DIR / ".env"

PARENT_PACKAGE = "com.shahaabapps.watchdog"
CHILD_PACKAGE = "com.shahaabapps.shield"
PROJECT_ID = "watch-dog-13d09"


def parse_env_file(text: str) -> dict[str, str]:
    """Parses KEY=VALUE lines (``#`` comments, optional quotes, optional ``export``)."""
    values: dict[str, str] = {}
    for raw in text.splitlines():
        line = raw.strip()
        if not line or line.startswith("#") or "=" not in line:
            continue
        if line.startswith("export "):
            line = line[len("export "):]
        key, _, value = line.partition("=")
        value = value.strip()
        if len(value) >= 2 and value[0] == value[-1] and value[0] in "\"'":
            value = value[1:-1]
        values[key.strip()] = value
    return values


def default_adb() -> str:
    """adb from $ADB, else the Android SDK under %LOCALAPPDATA% (Windows), else PATH."""
    if os.environ.get("ADB"):
        return os.environ["ADB"]
    local = os.environ.get("LOCALAPPDATA")
    if local:
        candidate = Path(local) / "Android" / "Sdk" / "platform-tools" / "adb.exe"
        if candidate.exists():
            return str(candidate)
    home = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT")
    if home:
        for name in ("adb", "adb.exe"):
            candidate = Path(home) / "platform-tools" / name
            if candidate.exists():
                return str(candidate)
    return "adb"


@dataclass
class Config:
    """Everything a test may need to know about the environment."""

    adb: str = "adb"
    parent_serial: str = "emulator-5556"
    child_serial: str = "emulator-5560"
    child2_serial: str = "emulator-5562"
    parent_uid: str = "HpGJRLrQ6qzpFh23dxmdeqaRHfvV"
    child_uid: str = "a5CpKKmrInQABmIr88kIqcAygVSz"
    child2_uid: str = "JsLG31lKBSb02JG0cjOc4XKsgUlC"
    child_name: str = "Leo"
    child2_name: str = "Emma"
    firestore_host: str = "127.0.0.1:8080"
    project_id: str = PROJECT_ID
    # The app the blocking tests open on the child (auto-picked when blank).
    target_app: str = ""
    target_label: str = ""
    # A second app, used only by the block-attempt test (attempts are throttled per app).
    attempt_app: str = ""
    attempt_label: str = ""
    # Install guard: a sideloadable APK and its true package name.
    apk_path: str = ""
    apk_package: str = ""
    apk_label: str = ""
    # Whether FCM pushes reach the emulators (needs real credentials in the Functions emulator).
    push: bool = False
    # Multiplies every wait timeout (slow machines).
    timeout_scale: float = 1.0
    out_root: Path = field(default_factory=lambda: E2E_DIR / "out")
    secrets: dict[str, str] = field(default_factory=dict)

    @property
    def firestore_base(self) -> str:
        """REST base for documents in the emulator's default database."""
        return f"http://{self.firestore_host}/v1/projects/{self.project_id}/databases/(default)/documents"

    def secret(self, key: str) -> str | None:
        """A credential from the environment or .env; never logged."""
        return self.secrets.get(key)


def _env(values: dict[str, str], key: str, default: str) -> str:
    return os.environ.get(key) or values.get(key) or default


def load_config(overrides: dict[str, str | None] | None = None) -> Config:
    """Builds a [Config]; non-empty [overrides] (from CLI flags) win."""
    file_values = parse_env_file(ENV_FILE.read_text(encoding="utf-8")) if ENV_FILE.exists() else {}
    d = Config()
    cfg = Config(
        adb=_env(file_values, "ADB", "") or default_adb(),
        parent_serial=_env(file_values, "E2E_PARENT_SERIAL", d.parent_serial),
        child_serial=_env(file_values, "E2E_CHILD_SERIAL", d.child_serial),
        child2_serial=_env(file_values, "E2E_CHILD2_SERIAL", d.child2_serial),
        parent_uid=_env(file_values, "E2E_PARENT_UID", d.parent_uid),
        child_uid=_env(file_values, "E2E_CHILD_UID", d.child_uid),
        child2_uid=_env(file_values, "E2E_CHILD2_UID", d.child2_uid),
        child_name=_env(file_values, "E2E_CHILD_NAME", d.child_name),
        child2_name=_env(file_values, "E2E_CHILD2_NAME", d.child2_name),
        firestore_host=_env(file_values, "E2E_FIRESTORE_HOST", d.firestore_host),
        project_id=_env(file_values, "E2E_PROJECT_ID", d.project_id),
        target_app=_env(file_values, "E2E_TARGET_APP", ""),
        target_label=_env(file_values, "E2E_TARGET_LABEL", ""),
        attempt_app=_env(file_values, "E2E_ATTEMPT_APP", ""),
        attempt_label=_env(file_values, "E2E_ATTEMPT_LABEL", ""),
        apk_path=_env(file_values, "E2E_APK", ""),
        apk_package=_env(file_values, "E2E_APK_PACKAGE", ""),
        apk_label=_env(file_values, "E2E_APK_LABEL", ""),
        push=_env(file_values, "E2E_PUSH", "0").lower() in ("1", "true", "yes"),
        timeout_scale=float(_env(file_values, "E2E_TIMEOUT_SCALE", "1.0")),
        secrets={
            k: v for k in ("E2E_PARENT_EMAIL", "E2E_PARENT_PASSWORD")
            if (v := _env(file_values, k, ""))
        },
    )
    out = _env(file_values, "E2E_OUT", "")
    if out:
        cfg.out_root = Path(out)
    for key, value in (overrides or {}).items():
        if value not in (None, ""):
            setattr(cfg, key, value)
    return cfg
