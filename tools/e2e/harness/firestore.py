"""Firestore emulator REST client (admin: ``Authorization: Bearer owner``).

The emulator treats the ``owner`` bearer token as an admin credential, so these
calls bypass the security rules: tests can seed parent-only and child-only data.
"""
from __future__ import annotations

import base64
import json
import re
import urllib.error
import urllib.parse
import urllib.request
from datetime import datetime, timezone
from typing import Any

from . import progress

# ---- typed-value conversion (pure) -------------------------------------------


def to_value(v: Any) -> dict[str, Any]:
    """Python value -> Firestore REST typed value."""
    if v is None:
        return {"nullValue": None}
    if isinstance(v, bool):
        return {"booleanValue": v}
    if isinstance(v, int):
        return {"integerValue": str(v)}
    if isinstance(v, float):
        return {"doubleValue": v}
    if isinstance(v, str):
        return {"stringValue": v}
    if isinstance(v, bytes):
        return {"bytesValue": base64.b64encode(v).decode("ascii")}
    if isinstance(v, datetime):
        ts = v if v.tzinfo else v.replace(tzinfo=timezone.utc)
        return {"timestampValue": ts.astimezone(timezone.utc).isoformat().replace("+00:00", "Z")}
    if isinstance(v, (list, tuple, set)):
        items = sorted(v) if isinstance(v, set) else list(v)
        return {"arrayValue": {"values": [to_value(i) for i in items]}}
    if isinstance(v, dict):
        return {"mapValue": {"fields": to_fields(v)}}
    raise TypeError(f"unsupported Firestore value: {type(v).__name__}")


def to_fields(data: dict[str, Any]) -> dict[str, Any]:
    """A Python dict -> a REST ``fields`` object."""
    return {str(k): to_value(v) for k, v in data.items()}


def _parse_ts(s: str) -> datetime:
    """RFC 3339 (nanosecond precision allowed) -> aware datetime."""
    m = re.fullmatch(r"(.+?)(?:\.(\d+))?(Z|[+-]\d\d:\d\d)", s)
    if not m:
        raise ValueError(f"bad timestamp: {s!r}")
    head, frac, tz = m.groups()
    micros = (frac or "0")[:6].ljust(6, "0")
    return datetime.fromisoformat(f"{head}.{micros}{'+00:00' if tz == 'Z' else tz}")


def from_value(v: dict[str, Any]) -> Any:
    """Firestore REST typed value -> Python value."""
    if "nullValue" in v:
        return None
    if "booleanValue" in v:
        return bool(v["booleanValue"])
    if "integerValue" in v:
        return int(v["integerValue"])
    if "doubleValue" in v:
        return float(v["doubleValue"])
    if "stringValue" in v:
        return v["stringValue"]
    if "bytesValue" in v:
        return base64.b64decode(v["bytesValue"])
    if "timestampValue" in v:
        return _parse_ts(v["timestampValue"])
    if "referenceValue" in v:
        return v["referenceValue"]
    if "geoPointValue" in v:
        g = v["geoPointValue"]
        return (float(g.get("latitude", 0.0)), float(g.get("longitude", 0.0)))
    if "arrayValue" in v:
        return [from_value(i) for i in v["arrayValue"].get("values", [])]
    if "mapValue" in v:
        return from_fields(v["mapValue"].get("fields", {}))
    raise ValueError(f"unknown Firestore value: {v!r}")


def from_fields(fields: dict[str, Any]) -> dict[str, Any]:
    """A REST ``fields`` object -> a Python dict."""
    return {k: from_value(v) for k, v in fields.items()}


def _field_path(key: str) -> str:
    """Quotes a top-level field name for an update mask when needed."""
    if key.replace("_", "a").isalnum() and not key[0].isdigit():
        return key
    return "`" + key.replace("\\", "\\\\").replace("`", "\\`") + "`"


# ---- client --------------------------------------------------------------------


class FirestoreError(RuntimeError):
    """A REST call failed (other than 404 on a read)."""


class Firestore:
    """Admin client for the Firestore emulator's REST API."""

    def __init__(self, base_url: str, timeout: float = 15.0) -> None:
        self.base = base_url.rstrip("/")
        self.timeout = timeout

    def _request(self, method: str, url: str, body: dict[str, Any] | None = None) -> dict[str, Any] | None:
        data = json.dumps(body).encode("utf-8") if body is not None else None
        req = urllib.request.Request(url, data=data, method=method, headers={
            "Authorization": "Bearer owner",
            "Content-Type": "application/json",
        })
        try:
            with urllib.request.urlopen(req, timeout=self.timeout) as resp:
                raw = resp.read()
        except urllib.error.HTTPError as e:
            if e.code == 404 and method in ("GET", "DELETE"):
                return None
            detail = e.read().decode("utf-8", "replace")[:500]
            raise FirestoreError(f"{method} {url} -> {e.code}: {detail}") from None
        except urllib.error.URLError as e:
            raise FirestoreError(f"{method} {url}: {e.reason} (is the Firestore emulator running?)") from None
        return json.loads(raw) if raw else {}

    def _url(self, path: str, query: list[tuple[str, str]] | None = None) -> str:
        quoted = "/".join(urllib.parse.quote(p, safe="") for p in path.strip("/").split("/"))
        url = f"{self.base}/{quoted}"
        return url + ("?" + urllib.parse.urlencode(query) if query else "")

    # Documents

    def get_raw(self, path: str) -> dict[str, Any] | None:
        """The raw REST ``fields`` of a document, or None if it doesn't exist."""
        doc = self._request("GET", self._url(path))
        return None if doc is None else doc.get("fields", {})

    def get(self, path: str) -> dict[str, Any] | None:
        """A document as a Python dict, or None."""
        raw = self.get_raw(path)
        return None if raw is None else from_fields(raw)

    def set_raw(self, path: str, fields: dict[str, Any]) -> None:
        """Replaces a document with raw REST [fields] (creates it if missing)."""
        progress.step("data", f"write {_short(path)}")
        self._request("PATCH", self._url(path), {"fields": fields})

    def set(self, path: str, data: dict[str, Any]) -> None:
        """Replaces a document with [data] (creates it if missing)."""
        self.set_raw(path, to_fields(data))

    def patch(self, path: str, data: dict[str, Any]) -> None:
        """Updates only the top-level keys in [data] (creates the doc if missing)."""
        progress.step("data", f"update {_short(path)} ({', '.join(data)})")
        query = [("updateMask.fieldPaths", _field_path(k)) for k in data]
        self._request("PATCH", self._url(path, query), {"fields": to_fields(data)})

    def delete_field(self, path: str, key: str) -> None:
        """Removes one top-level field from a document."""
        progress.step("data", f"remove {key} from {_short(path)}")
        self._request("PATCH", self._url(path, [("updateMask.fieldPaths", _field_path(key))]), {"fields": {}})

    def delete(self, path: str) -> None:
        """Deletes a document (no error if it doesn't exist)."""
        progress.step("data", f"delete {_short(path)}")
        self._request("DELETE", self._url(path))

    def create(self, collection: str, data: dict[str, Any]) -> str:
        """Adds a document with an auto id; returns the id."""
        progress.step("data", f"add to {_short(collection)}")
        doc = self._request("POST", self._url(collection), {"fields": to_fields(data)}) or {}
        return str(doc.get("name", "")).rsplit("/", 1)[-1]

    def list(self, collection: str, page_size: int = 300) -> list[tuple[str, dict[str, Any]]]:
        """Every document of a collection as (id, data)."""
        out: list[tuple[str, dict[str, Any]]] = []
        token = ""
        while True:
            query = [("pageSize", str(page_size))] + ([("pageToken", token)] if token else [])
            page = self._request("GET", self._url(collection, query)) or {}
            for doc in page.get("documents", []):
                out.append((doc["name"].rsplit("/", 1)[-1], from_fields(doc.get("fields", {}))))
            token = page.get("nextPageToken", "")
            if not token:
                return out

    def query_since(self, collection: str, field: str, since: int) -> list[tuple[str, dict[str, Any]]]:
        """Top-level [collection] docs whose integer [field] is greater than [since]."""
        body = {"structuredQuery": {
            "from": [{"collectionId": collection}],
            "where": {"fieldFilter": {"field": {"fieldPath": field}, "op": "GREATER_THAN",
                                      "value": {"integerValue": str(since)}}},
        }}
        rows = self._request("POST", self.base + ":runQuery", body) or []
        return [(r["document"]["name"].rsplit("/", 1)[-1], from_fields(r["document"].get("fields", {})))
                for r in rows if isinstance(r, dict) and "document" in r]

    def ids(self, collection: str) -> set[str]:
        """The document ids of a collection."""
        return {doc_id for doc_id, _ in self.list(collection)}

    def ping(self) -> None:
        """Raises [FirestoreError] if the emulator isn't reachable."""
        # A missing doc answers 404, which is fine; __names__ are reserved and refused.
        self._request("GET", self._url("e2ePing/x"))


def _short(path: str) -> str:
    """A document path without the ``children/<uid>/`` prefix, for progress lines."""
    return re.sub(r"^children/[^/]+/", "", path)
