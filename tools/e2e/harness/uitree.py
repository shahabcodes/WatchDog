"""uiautomator dump parsing and node selection (pure: no device needed).

Compose exposes `Text(...)` as a node's ``text`` and ``contentDescription`` as
its ``content-desc``. Neither app sets ``testTagsAsResourceId``, so Compose
nodes have no resource-id: select by text / content-desc.
"""
from __future__ import annotations

import re
import xml.etree.ElementTree as ET
from dataclasses import dataclass

_BOUNDS = re.compile(r"\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]")


@dataclass(frozen=True)
class Node:
    """One element of the UI hierarchy."""

    text: str
    desc: str
    res_id: str
    cls: str
    package: str
    bounds: tuple[int, int, int, int]
    clickable: bool = False
    enabled: bool = True
    checked: bool = False
    selected: bool = False
    scrollable: bool = False

    @property
    def center(self) -> tuple[int, int]:
        """The point a tap should hit."""
        x1, y1, x2, y2 = self.bounds
        return (x1 + x2) // 2, (y1 + y2) // 2

    @property
    def label(self) -> str:
        """Text, else content-desc (for logs)."""
        return self.text or self.desc

    @property
    def visible(self) -> bool:
        """Non-empty on-screen area."""
        x1, y1, x2, y2 = self.bounds
        return x2 > x1 and y2 > y1


def _xml_start(raw: str) -> str:
    i = raw.find("<?xml")
    if i < 0:
        i = raw.find("<hierarchy")
    if i < 0:
        raise ValueError("no <hierarchy> in uiautomator output")
    end = raw.rfind("</hierarchy>")
    return raw[i:end + len("</hierarchy>")] if end >= 0 else raw[i:]


def parse_dump(raw: str) -> list[Node]:
    """Parses ``uiautomator dump`` output (extra text around the XML is ignored)."""
    root = ET.fromstring(_xml_start(raw))
    nodes: list[Node] = []
    for el in root.iter("node"):
        m = _BOUNDS.match(el.get("bounds") or "")
        bounds = tuple(int(g) for g in m.groups()) if m else (0, 0, 0, 0)
        nodes.append(Node(
            text=el.get("text") or "",
            desc=el.get("content-desc") or "",
            res_id=el.get("resource-id") or "",
            cls=el.get("class") or "",
            package=el.get("package") or "",
            bounds=bounds,  # type: ignore[arg-type]
            clickable=el.get("clickable") == "true",
            enabled=el.get("enabled") != "false",
            checked=el.get("checked") == "true",
            selected=el.get("selected") == "true",
            scrollable=el.get("scrollable") == "true",
        ))
    return nodes


@dataclass(frozen=True)
class Sel:
    """A node selector; every given criterion must hold.

    ``text``/``desc`` match exactly, ``*_contains`` case-insensitively,
    ``*_regex`` with ``re.search``. ``any_text`` matches text OR desc exactly,
    ``any_contains`` text OR desc case-insensitively.
    """

    text: str | None = None
    text_contains: str | None = None
    text_regex: str | None = None
    desc: str | None = None
    desc_contains: str | None = None
    desc_regex: str | None = None
    any_text: str | None = None
    any_contains: str | None = None
    res_id: str | None = None
    cls: str | None = None
    package: str | None = None
    clickable: bool | None = None

    def matches(self, n: Node) -> bool:
        """Whether [n] satisfies every criterion."""
        checks = (
            self.text is None or n.text == self.text,
            self.text_contains is None or self.text_contains.lower() in n.text.lower(),
            self.text_regex is None or re.search(self.text_regex, n.text) is not None,
            self.desc is None or n.desc == self.desc,
            self.desc_contains is None or self.desc_contains.lower() in n.desc.lower(),
            self.desc_regex is None or re.search(self.desc_regex, n.desc) is not None,
            self.any_text is None or self.any_text in (n.text, n.desc),
            self.any_contains is None
            or self.any_contains.lower() in n.text.lower()
            or self.any_contains.lower() in n.desc.lower(),
            self.res_id is None or n.res_id == self.res_id or n.res_id.endswith("/" + self.res_id),
            self.cls is None or n.cls.endswith(self.cls),
            self.package is None or n.package == self.package,
            self.clickable is None or n.clickable == self.clickable,
        )
        return all(checks) and n.visible

    def __str__(self) -> str:
        parts = [f"{k}={v!r}" for k, v in self.__dict__.items() if v is not None]
        return "Sel(" + ", ".join(parts) + ")"


def as_sel(target: str | Sel) -> Sel:
    """A bare string means 'text or content-desc equals it'."""
    return target if isinstance(target, Sel) else Sel(any_text=target)


def find_all(nodes: list[Node], target: str | Sel) -> list[Node]:
    """All matching nodes in document order."""
    sel = as_sel(target)
    return [n for n in nodes if sel.matches(n)]


def find_first(nodes: list[Node], target: str | Sel) -> Node | None:
    """The first match, or None. A bare string falls back to 'contains'."""
    hits = find_all(nodes, target)
    if hits or not isinstance(target, str):
        return hits[0] if hits else None
    loose = find_all(nodes, Sel(any_contains=target))
    return loose[0] if loose else None


def summarize(nodes: list[Node], limit: int = 80) -> str:
    """A readable list of labelled nodes, for failure messages and logs."""
    lines = []
    for n in nodes:
        if not n.label:
            continue
        x, y = n.center
        flags = "".join(f for f, on in (("C", n.clickable), ("X", n.checked), ("S", n.selected)) if on)
        lines.append(f"{x:>4},{y:>4} {flags:<3} {n.label[:90]!r}")
        if len(lines) >= limit:
            lines.append("...")
            break
    return "\n".join(lines)


def nearest_below(candidates: list[Node], anchor: Node) -> Node | None:
    """The candidate closest below [anchor] (e.g. a card's button under its title)."""
    ay = anchor.center[1]
    below = [c for c in candidates if c.center[1] > ay]
    return min(below, key=lambda c: c.center[1] - ay) if below else None
