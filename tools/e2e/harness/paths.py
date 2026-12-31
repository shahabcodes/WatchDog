"""Firestore paths and field shapes, taken from the app code (not guessed).

Source files are relative to core/firebase/src/main/kotlin/com/shahaabapps/core/firebase/
unless noted. Readers in both apps accept the legacy PLAINTEXT form of every
E2EE document below (they only decrypt when ``enc == true``), and the admin
REST client bypasses the rules' ``encWriteOk`` check, so tests seed plaintext.
"""
from __future__ import annotations

import hashlib
from dataclasses import dataclass


def rule_doc_id(package: str) -> str:
    """The hashed id an encrypted rule is stored under.

    rules/FirebaseAppRulesRepository.kt ``ruleDocId``: SHA-256 hex of the package.
    """
    return hashlib.sha256(package.encode("utf-8")).hexdigest()


@dataclass(frozen=True)
class ChildPaths:
    """Every path under ``children/{childId}`` the suite touches."""

    child_id: str

    @property
    def doc(self) -> str:
        """The child doc: ``linkedParents``, ``profile``, ``device`` map, ``encActive``.

        child/FirebaseChildRepository.kt (FIELD_PROFILE / FIELD_LINKED_PARENTS) and
        child/ChildDeviceStatus.kt (``device.lastSeenMillis``, ``device.online``).
        """
        return f"children/{self.child_id}"

    def app_rule(self, package: str) -> str:
        """Plaintext rule doc, id = package (FirebaseAppRulesRepository.saveOne, else branch)."""
        return f"{self.doc}/appRules/{package}"

    def app_rule_hashed(self, package: str) -> str:
        """Encrypted rule doc, id = sha256(package) (FirebaseAppRulesRepository.saveOne)."""
        return f"{self.doc}/appRules/{rule_doc_id(package)}"

    @property
    def focus(self) -> str:
        """Bedtime/School: focus/FirebaseFocusRepository.kt ``doc()`` = settings/focus."""
        return f"{self.doc}/settings/focus"

    @property
    def install_guard(self) -> str:
        """installguard/FirebaseInstallGuardRepository.kt ``doc()`` = settings/installGuard."""
        return f"{self.doc}/settings/installGuard"

    @property
    def protection(self) -> str:
        """protection/ProtectionRepository.kt:218 = settings/protection (lockSettings, ...)."""
        return f"{self.doc}/settings/protection"

    @property
    def requests(self) -> str:
        """Asks + approvals (grants): request/RequestRepository.kt ``requests()``."""
        return f"{self.doc}/requests"

    @property
    def messages(self) -> str:
        """"Message home" and "I need help": message/MessageRepository.kt ``messages()``."""
        return f"{self.doc}/messages"

    @property
    def block_attempts(self) -> str:
        """Sealed {enc, e, atMillis}: blockattempt/FirebaseBlockAttemptRepository.kt:68."""
        return f"{self.doc}/blockAttempts"

    @property
    def child_locks(self) -> str:
        """Restrictions added on the phone {kind, enc, e, createdAtMillis}: childlock/ChildLockRepository.kt:87."""
        return f"{self.doc}/childLocks"

    @property
    def screenshot_command(self) -> str:
        """{nonce: epochMillis}: screenshot/ScreenshotRepository.kt:232."""
        return f"{self.doc}/commands/screenshot"

    @property
    def screenshot_status(self) -> str:
        """{status, atMillis}, status "capturing" / "ok <n>b" / errors: ScreenshotRepository.kt:211."""
        return f"{self.doc}/commands/screenshotStatus"

    @property
    def screenshots(self) -> str:
        """Captured shots; the parent deletes each after download: ScreenshotRepository.kt:240."""
        return f"{self.doc}/screenshots"

    @property
    def watch_shots(self) -> str:
        """Supervised-app shots {enc, e, data, capturedAtMillis, expireAt}: watch/FirebaseWatchShotRepository.kt:109."""
        return f"{self.doc}/watchShots"

    @property
    def location(self) -> str:
        """{latitude, longitude | e, enc} + accuracyMeters, timestampMillis: device/FirebaseDeviceRepository.kt:31-50."""
        return f"{self.doc}/live/location"

    @property
    def ring(self) -> str:
        """{active, message, nonce, requestedAtMillis}: FirebaseDeviceRepository.sendRing."""
        return f"{self.doc}/live/ring"

    @property
    def locate_command(self) -> str:
        """{nonce: epochMillis}: FirebaseDeviceRepository.requestLocation."""
        return f"{self.doc}/commands/location"

    @property
    def geofences(self) -> str:
        """Places: geofence/FirebaseGeofenceRepository.kt:182."""
        return f"{self.doc}/geofences"

    @property
    def geofence_events(self) -> str:
        """{geofenceId, transition ENTER|EXIT, timestampMillis, ...}: FirebaseGeofenceRepository.kt:114-141,185."""
        return f"{self.doc}/geofenceEvents"
