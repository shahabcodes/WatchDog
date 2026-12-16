"""Firestore seeding helpers. Each registers the cleanup that undoes it.

Field names follow the plaintext branches of the repositories (see paths.py):
rules  - rules/FirebaseAppRulesRepository.kt saveOne (else branch) / plainAppRule
focus  - focus/FirebaseFocusRepository.kt toMap / window()
asks   - request/RequestRepository.kt create / respond / toRequest
guard  - installguard/FirebaseInstallGuardRepository.kt setOne (else branch)
places - geofence/FirebaseGeofenceRepository.kt saveGeofence (else branch)
"""
from __future__ import annotations

from typing import Any

from .runner import Context
from .waits import now_ms

ALL_DAYS = [1, 2, 3, 4, 5, 6, 7]  # ISO 1=Mon..7=Sun (core/model IsoDays)

# Time-zone independent windows. Shield evaluates schedules in the child's home
# zone (shield/enforcement/ChildZone.kt), which the suite can't know for sure,
# so instead of "now +- 1h" it uses windows that hold at every minute but 00:00:
#  - TimeWindow.contains / FocusWindow.activeAt with start > end run overnight:
#    start=1, end=0 is active for minute >= 1, i.e. all day except 00:00.
#  - start=0, end=1 is only 00:00-00:01.
ALMOST_ALL_DAY = (1, 0)
ONLY_MIDNIGHT = (0, 1)


def window(start_end: tuple[int, int], days: list[int] | None = None) -> dict[str, Any]:
    """A rule schedule window (plaintext shape)."""
    return {"startMinuteOfDay": start_end[0], "endMinuteOfDay": start_end[1], "daysOfWeek": days or ALL_DAYS}


def keep_doc(ctx: Context, path: str) -> dict[str, Any] | None:
    """Snapshots a document now and restores it exactly after the test."""
    raw = ctx.fs.get_raw(path)

    def restore() -> None:
        if raw is None:
            ctx.fs.delete(path)
        else:
            ctx.fs.set_raw(path, raw)
    ctx.cleanup(f"restore {path}", restore)
    return raw


def delete_new_docs(ctx: Context, collection: str) -> set[str]:
    """Remembers a collection's ids; deletes any doc added during the test."""
    before = ctx.fs.ids(collection)

    def purge() -> None:
        for doc_id in ctx.fs.ids(collection) - before:
            ctx.fs.delete(f"{collection}/{doc_id}")
    ctx.cleanup(f"delete new docs in {collection}", purge)
    return before


def new_docs(ctx: Context, collection: str, before: set[str]) -> list[tuple[str, dict[str, Any]]]:
    """Docs of [collection] whose id isn't in [before]."""
    return [(i, d) for i, d in ctx.fs.list(collection) if i not in before]


def seed_rule(
    ctx: Context,
    package: str,
    label: str,
    *,
    blocked: bool = False,
    daily_limit: int | None = None,
    schedule: list[dict[str, Any]] | None = None,
    schedule_blocks: bool = False,
    watch_every: int = 0,
    no_floating: bool = False,
    check_pictures: bool = False,
    picture_level: int = 0,
    picture_hold: int = 1,
    close_when_hidden: bool = False,
) -> None:
    """Writes a plaintext app rule; the app's previous rule docs come back afterwards.

    Any encrypted (hashed-id) rule for the package is removed for the test, so
    Shield's dedupe-by-package can't pick the old one.
    """
    plain, hashed = ctx.paths.app_rule(package), ctx.paths.app_rule_hashed(package)
    keep_doc(ctx, hashed)
    keep_doc(ctx, plain)
    ctx.fs.delete(hashed)
    ctx.fs.set(plain, {
        "packageName": package,
        "appLabel": label,
        "dailyLimitMinutes": daily_limit,
        "blocked": blocked,
        "watchEverySeconds": watch_every,
        "scheduleBlocks": schedule_blocks,
        "noFloating": no_floating,
        "checkPictures": check_pictures,
        "pictureLevel": picture_level,
        "pictureHoldMinutes": picture_hold,
        "closeWhenHidden": close_when_hidden,
        "updatedAtMillis": now_ms(),
        "schedule": schedule or [],
    })


def focus_window(enabled: bool, start_end: tuple[int, int] = ALMOST_ALL_DAY, allowed: list[str] | None = None) -> dict[str, Any]:
    """A Bedtime/School window (plaintext shape)."""
    return {
        "enabled": enabled,
        "startMinute": start_end[0],
        "endMinute": start_end[1],
        "days": ALL_DAYS,
        "allowedPackages": allowed or [],
    }


def seed_focus(ctx: Context, bedtime: dict[str, Any], school: dict[str, Any]) -> None:
    """Replaces settings/focus for the test (restored afterwards)."""
    keep_doc(ctx, ctx.paths.focus)
    ctx.fs.set(ctx.paths.focus, {"bedtime": bedtime, "school": school, "updatedAtMillis": now_ms()})


def seed_install_guard(ctx: Context, packages: list[str], enabled: bool = True, allowlist: bool = False) -> None:
    """Replaces settings/installGuard for the test (restored afterwards)."""
    keep_doc(ctx, ctx.paths.install_guard)
    ctx.fs.set(ctx.paths.install_guard, {
        "enabled": enabled, "allowlist": allowlist, "packages": packages, "updatedAtMillis": now_ms(),
    })


def seed_protection(ctx: Context, **fields: Any) -> None:
    """Patches settings/protection (only [fields]; PIN fields untouched), restored afterwards."""
    keep_doc(ctx, ctx.paths.protection)
    ctx.fs.patch(ctx.paths.protection, {**fields, "updatedAtMillis": now_ms()})


def seed_ask(ctx: Context, kind: str, package: str = "", label: str = "", minutes: int = 0,
             status: str = "PENDING", grant_until: int = 0) -> str:
    """Creates a request doc as Shield would (and approves it when [status] says so)."""
    now = now_ms()
    data: dict[str, Any] = {
        "kind": kind, "appPackage": package, "appLabel": label, "minutes": minutes,
        "status": status, "createdAtMillis": now,
        "respondedAtMillis": now + 1 if status != "PENDING" else 0,
    }
    if grant_until:
        data["grantUntilMillis"] = grant_until
    doc_id = ctx.fs.create(ctx.paths.requests, data)
    ctx.cleanup(f"delete ask {doc_id}", lambda: ctx.fs.delete(f"{ctx.paths.requests}/{doc_id}"))
    return doc_id


def seed_place(ctx: Context, name: str, lat: float, lng: float, radius: float = 150.0) -> str:
    """Adds a plaintext circular place (geofence) for the test."""
    doc_id = ctx.fs.create(ctx.paths.geofences, {
        "name": name, "latitude": lat, "longitude": lng, "points": [],
        "radiusMeters": radius, "trigger": "ENTER_EXIT", "active": True, "shape": "CIRCLE", "icon": "place",
    })
    ctx.cleanup(f"delete place {doc_id}", lambda: ctx.fs.delete(f"{ctx.paths.geofences}/{doc_id}"))
    return doc_id
