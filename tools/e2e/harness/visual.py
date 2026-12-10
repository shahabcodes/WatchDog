"""Visual audit: checks a screen by its pixels and layout, not only its text.

The rest of the suite reads the accessibility tree, which has the words but not
how they look. That let white text on a light map, a list cut off above the tab
bar and an off-centre tab pill all pass. These checks read the screenshot (raw
``screencap``, no PNG decoding, standard library only) together with the node
bounds and report each problem as a [Finding].

Pure: no device needed (selftest.py drives it with drawn images).
"""
from __future__ import annotations

import struct
from dataclasses import dataclass

from .uitree import Node

FAIL = "FAIL"
WARN = "WARN"

# WCAG: 4.5:1 for body text, 3:1 for large text (and as the hard floor here,
# since anti-aliased edges make a measured ratio read a little low).
CONTRAST_FAIL = 3.0
CONTRAST_BODY = 4.5
LARGE_TEXT_DP = 24  # a line this tall or taller counts as large text

# How close a pixel must be to the bar colour to count as bar (dark mode bars sit
# on backgrounds only a few levels away).
RUN_TOLERANCE = 8


@dataclass(frozen=True)
class Finding:
    """One visual problem on one screen."""

    severity: str  # FAIL / WARN
    kind: str
    label: str
    bounds: tuple[int, int, int, int]
    detail: str

    def __str__(self) -> str:
        return f"{self.severity} {self.kind}: {self.label!r} at {list(self.bounds)}: {self.detail}"


class Image:
    """An RGBA screenshot: ``screencap`` without ``-p`` (a small header, then pixels)."""

    def __init__(self, width: int, height: int, pixels: bytes) -> None:
        if len(pixels) < width * height * 4:
            raise ValueError(f"screenshot too short: {len(pixels)} bytes for {width}x{height}")
        self.width = width
        self.height = height
        self.pixels = pixels

    @staticmethod
    def from_screencap(raw: bytes) -> "Image":
        """Parses raw ``screencap`` output (12- or 16-byte header, RGBA_8888)."""
        width, height = struct.unpack_from("<II", raw, 0)
        header = len(raw) - width * height * 4
        if header not in (12, 16):
            raise ValueError(f"unexpected screencap layout: {len(raw)} bytes for {width}x{height}")
        return Image(width, height, raw[header:])

    @staticmethod
    def filled(width: int, height: int, rgb: tuple[int, int, int]) -> "Image":
        """A plain image (for tests)."""
        return Image(width, height, bytes((*rgb, 255)) * (width * height))

    def rgb(self, x: int, y: int) -> tuple[int, int, int]:
        """The colour at (x, y), clamped to the image."""
        x = min(max(x, 0), self.width - 1)
        y = min(max(y, 0), self.height - 1)
        i = (y * self.width + x) * 4
        p = self.pixels
        return p[i], p[i + 1], p[i + 2]

    def draw_rect(self, bounds: tuple[int, int, int, int], rgb: tuple[int, int, int]) -> "Image":
        """A copy with [bounds] filled (for tests)."""
        x1, y1, x2, y2 = bounds
        buf = bytearray(self.pixels)
        px = bytes((*rgb, 255))
        for y in range(max(y1, 0), min(y2, self.height)):
            start = (y * self.width + max(x1, 0)) * 4
            end = (y * self.width + min(x2, self.width)) * 4
            buf[start:end] = px * ((end - start) // 4)
        return Image(self.width, self.height, bytes(buf))


# ---- colour maths ---------------------------------------------------------------

def _channel(c: int) -> float:
    s = c / 255
    return s / 12.92 if s <= 0.03928 else ((s + 0.055) / 1.055) ** 2.4


def luminance(rgb: tuple[int, int, int]) -> float:
    """WCAG relative luminance, 0 (black) to 1 (white)."""
    r, g, b = rgb
    return 0.2126 * _channel(r) + 0.7152 * _channel(g) + 0.0722 * _channel(b)


def contrast(a: tuple[int, int, int], b: tuple[int, int, int]) -> float:
    """WCAG contrast ratio, 1 to 21."""
    la, lb = sorted((luminance(a), luminance(b)), reverse=True)
    return (la + 0.05) / (lb + 0.05)


def _close(a: tuple[int, int, int], b: tuple[int, int, int], tol: int = 24) -> bool:
    return all(abs(x - y) <= tol for x, y in zip(a, b))


def text_contrast(img: Image, bounds: tuple[int, int, int, int]) -> tuple[float, tuple[int, int, int], tuple[int, int, int]] | None:
    """(ratio, text colour, background colour) inside a text node's bounds.

    The pixels are split in two by brightness (Otsu): the larger group is the
    background, the smaller the glyphs. The glyph colour is taken from the far end
    of its group, so anti-aliased edges don't drag the ratio down. None when the
    area is too small or a single colour (nothing drawn).
    """
    x1, y1, x2, y2 = bounds
    w, h = x2 - x1, y2 - y1
    if w < 6 or h < 6:
        return None
    step = max(1, min(w, h) // 24)
    samples = [img.rgb(x, y) for y in range(y1, y2, step) for x in range(x1, x2, step)]
    lums = [luminance(p) for p in samples]
    order = sorted(range(len(samples)), key=lambda i: lums[i])
    threshold = _otsu([lums[i] for i in order])
    if threshold is None:
        return None
    dark = [i for i in order if lums[i] <= threshold]
    light = [i for i in order if lums[i] > threshold]
    if not dark or not light:
        return None
    if len(dark) >= len(light):
        bg, fg = dark[len(dark) // 2], light[min(len(light) - 1, int(len(light) * 0.9))]
    else:
        bg, fg = light[len(light) // 2], dark[int(len(dark) * 0.1)]
    return contrast(samples[fg], samples[bg]), samples[fg], samples[bg]


def _otsu(sorted_lums: list[float]) -> float | None:
    """The brightness that best splits the values in two (None if all alike)."""
    n = len(sorted_lums)
    if n < 2 or sorted_lums[-1] - sorted_lums[0] < 0.02:
        return None
    total = sum(sorted_lums)
    best, best_t, left = -1.0, None, 0.0
    for i in range(n - 1):
        left += sorted_lums[i]
        if sorted_lums[i + 1] == sorted_lums[i]:
            continue
        w0, w1 = i + 1, n - i - 1
        m0, m1 = left / w0, (total - left) / w1
        between = w0 * w1 * (m0 - m1) ** 2
        if between > best:
            best, best_t = between, sorted_lums[i]
    return best_t


# ---- the tab bar ----------------------------------------------------------------------

@dataclass(frozen=True)
class Pill:
    """A selected tab drawn as a filled pill, and its gaps to the bar's edges (px)."""

    bounds: tuple[int, int, int, int]
    top: int
    bottom: int
    left: int
    right: int
    bar: tuple[int, int, int, int]
    floating: bool


def _run(img: Image, x: int, y: int, dx: int, dy: int, colour: tuple[int, int, int], limit: int) -> int:
    """How many pixels from (x, y) in direction (dx, dy) stay [colour]."""
    n = 0
    while n < limit:
        px, py = x + dx * (n + 1), y + dy * (n + 1)
        if not (0 <= px < img.width and 0 <= py < img.height) or not _close(img.rgb(px, py), colour, RUN_TOLERANCE):
            break
        n += 1
    return n


def measure_pill(img: Image, node: Node, density: float) -> Pill | None:
    """The gaps between a selected tab's pill and its bar, or None when the tab
    isn't a filled pill set in a differently coloured bar (Shield's tabs, say)."""
    x1, y1, x2, y2 = node.bounds
    cx, cy = (x1 + x2) // 2, (y1 + y2) // 2
    edge = int(2 * density)
    radius = (y2 - y1) // 2
    # Sample the fill just inside each edge (past the rounded ends).
    inner = [img.rgb(cx, y1 + edge), img.rgb(cx, y2 - 1 - edge),
             img.rgb(x1 + radius, cy - radius // 2), img.rgb(x2 - 1 - radius, cy - radius // 2)]
    fill = inner[0]
    if not all(_close(p, fill, 30) for p in inner):
        return None
    # The bar colour: just outside the pill, on the side with more room.
    side_x = x2 + edge * 2 if img.width - x2 > x1 else x1 - edge * 2
    bar_rgb = img.rgb(side_x, cy)
    if _close(bar_rgb, fill, 40):
        return None
    limit = int(80 * density)
    def gap(x: int, y: int, dx: int, dy: int, lim: int) -> int:
        return _run(img, x, y, dx, dy, bar_rgb, lim) + (1 if _close(img.rgb(x, y), bar_rgb, RUN_TOLERANCE) else 0)
    top = gap(cx, y1 - 1, 0, -1, limit)
    bottom = gap(cx, y2, 0, 1, limit)
    left = gap(x1 - 1, cy, -1, 0, img.width)
    right = gap(x2, cy, 1, 0, img.width)
    # The bar's ends, along a row clear of the other tabs' icons (in the gap above
    # the pill, or below it when the pill touches the top).
    row = y1 - (top + 1) // 2 if top > 1 else y2 + (bottom + 1) // 2
    bar_left = x1 - gap(x1 - 1, row, -1, 0, img.width) if top > 1 or bottom > 1 else x1 - left
    bar_right = x2 + gap(x2, row, 1, 0, img.width) if top > 1 or bottom > 1 else x2 + right
    bar = (bar_left, y1 - top, bar_right, y2 + bottom)
    floating = bar[0] > 4 * density and img.width - bar[2] > 4 * density
    return Pill(node.bounds, top, bottom, left, right, bar, floating)


def find_selected_tab(nodes: list[Node], screen_h: int) -> Node | None:
    """The selected tab of a bottom bar (a selected node in the bottom 20%)."""
    tabs = [n for n in nodes if n.selected and n.visible and n.bounds[1] > screen_h * 0.8]
    return min(tabs, key=lambda n: (n.bounds[2] - n.bounds[0]) * (n.bounds[3] - n.bounds[1])) if tabs else None


def check_pill(pill: Pill, nodes: list[Node], density: float) -> list[Finding]:
    """The pill sits in the middle of its bar: same gap above and below, and an
    end tab as far from the bar's end as from its top."""
    out: list[Finding] = []
    tol = 3 * density
    label = "selected tab"
    if abs(pill.top - pill.bottom) > tol:
        out.append(Finding(FAIL, "tab_pill_off_centre", label, pill.bounds,
                           f"{pill.top}px above but {pill.bottom}px below (bar {list(pill.bar)})"))
    x1, _, x2, _ = pill.bounds
    bar_tabs = [n for n in nodes if n.clickable and n.bounds[1] >= pill.bar[1] and n.bounds[3] <= pill.bar[3]
                and n.bounds != pill.bounds]
    vertical = min(pill.top, pill.bottom)
    for side, gap, others in (("left", pill.left, [n for n in bar_tabs if n.bounds[2] <= x1]),
                              ("right", pill.right, [n for n in bar_tabs if n.bounds[0] >= x2])):
        if not others and abs(gap - vertical) > tol:
            out.append(Finding(FAIL, "tab_pill_off_centre", label, pill.bounds,
                               f"{gap}px from the bar's {side} end but {vertical}px from its top/bottom"))
    return out


# ---- whole-screen audit ---------------------------------------------------------

def _inside(inner: tuple[int, int, int, int], outer: tuple[int, int, int, int]) -> bool:
    return outer[0] <= inner[0] and outer[1] <= inner[1] and inner[2] <= outer[2] and inner[3] <= outer[3]


def audit(nodes: list[Node], img: Image, density: float, bar_top_hint: int | None = None) -> tuple[list[Finding], Pill | None]:
    """Every check on one screen. Returns the findings and the tab pill (if any)."""
    out: list[Finding] = []
    dp = density
    pill = None
    tab = find_selected_tab(nodes, img.height)
    if tab:
        pill = measure_pill(img, tab, density)
        if pill:
            out += check_pill(pill, nodes, density)
    bar_top = pill.bar[1] if pill else bar_top_hint

    for n in nodes:
        if not n.visible or not n.enabled:
            continue
        x1, y1, x2, y2 = n.bounds
        # Text that's hard to read against what's behind it.
        if n.text.strip() and not n.cls.endswith("EditText"):
            in_bar = pill is not None and _inside(n.bounds, pill.bar)
            if bar_top is not None and y2 > bar_top and not in_bar:
                continue  # scrolled under the floating bar: covered on purpose
            measured = text_contrast(img, n.bounds)
            if measured:
                ratio, fg, bg = measured
                large = (y2 - y1) >= LARGE_TEXT_DP * dp
                if ratio < CONTRAST_FAIL:
                    out.append(Finding(FAIL, "low_contrast", n.text[:60], n.bounds,
                                       f"{ratio:.1f}:1 (text {fg} on {bg})"))
                elif ratio < CONTRAST_BODY and not large:
                    out.append(Finding(WARN, "low_contrast", n.text[:60], n.bounds,
                                       f"{ratio:.1f}:1, under 4.5:1 for body text (text {fg} on {bg})"))
        # Small tap targets (not ones cut off by the bar or a screen edge: their
        # bounds are only the part still showing).
        clipped = y1 <= 0 or y2 >= img.height or (bar_top is not None and y2 >= bar_top
                                                  and not (pill and _inside(n.bounds, pill.bar)))
        # ... or a list row only partly showing at its list's top or bottom edge.
        clipped = clipped or any(
            s.scrollable and s is not n and _inside(n.bounds, s.bounds)
            and (y1 <= s.bounds[1] + 1 or y2 >= s.bounds[3] - 1)
            for s in nodes)
        if n.clickable and not clipped and ((x2 - x1) < 40 * dp or (y2 - y1) < 40 * dp):
            out.append(Finding(WARN, "small_tap_target", n.label[:60] or n.cls, n.bounds,
                               f"{(x2 - x1) / dp:.0f}x{(y2 - y1) / dp:.0f} dp (48 dp recommended)"))

    # With a floating bar, lists run on behind it; one that stops short leaves a band
    # of background above the bar and cuts its content off in a hard line.
    if pill and pill.floating:
        for n in nodes:
            x1, y1, x2, y2 = n.bounds
            tall = (y2 - y1) > img.height * 0.3
            if n.scrollable and tall and y2 < pill.bar[1] + 2 * dp:
                out.append(Finding(FAIL, "list_stops_above_floating_bar", n.cls.split(".")[-1], n.bounds,
                                   f"ends at y={y2}, above the floating bar's top y={pill.bar[1]}: "
                                   "content is cut off in a band around the bar"))

    # Text drawn over other text.
    texts = [n for n in nodes if n.text.strip() and n.visible and (bar_top is None or n.bounds[3] <= bar_top)]
    for i, a in enumerate(texts):
        for b in texts[i + 1:]:
            if _inside(a.bounds, b.bounds) or _inside(b.bounds, a.bounds):
                continue
            ix = min(a.bounds[2], b.bounds[2]) - max(a.bounds[0], b.bounds[0])
            iy = min(a.bounds[3], b.bounds[3]) - max(a.bounds[1], b.bounds[1])
            if ix > 4 * dp and iy > 4 * dp:
                area = min((a.bounds[2] - a.bounds[0]) * (a.bounds[3] - a.bounds[1]),
                           (b.bounds[2] - b.bounds[0]) * (b.bounds[3] - b.bounds[1]))
                if ix * iy > 0.2 * area:
                    out.append(Finding(WARN, "text_overlaps_text", f"{a.text[:30]} / {b.text[:30]}",
                                       a.bounds, f"overlaps {list(b.bounds)}"))
    return out, pill


def list_end_clear(nodes: list[Node], pill: Pill) -> Finding | None:
    """At the end of a list under a floating bar, its last item ends above the bar."""
    lists = [n for n in nodes if n.scrollable and (n.bounds[3] - n.bounds[1]) > 300]
    if not lists:
        return None
    area = max(lists, key=lambda n: n.bounds[3] - n.bounds[1])
    items = [n for n in nodes if n is not area and n.label and _inside(n.bounds, area.bounds)
             and not _inside(n.bounds, pill.bar)]
    if not items:
        return None
    last = max(items, key=lambda n: n.bounds[3])
    if last.bounds[3] > pill.bar[1]:
        return Finding(FAIL, "last_item_under_bar", last.label[:60], last.bounds,
                       f"the list's last item ends at y={last.bounds[3]}, under the bar's top y={pill.bar[1]}")
    return None
