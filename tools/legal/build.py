"""Turns docs/legal/*.md into plain web pages: python tools/legal/build.py [--draft]

The app names, the company, the country, the contact address, the date and the site's
address come from docs/legal/details.json, so a new name is one edit. Without --draft it
refuses while anything there is empty, so an unfinished page can't be published.
The pages go to build/legal (not in git).
"""
from __future__ import annotations

import html
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SOURCE = ROOT / "docs" / "legal"
OUT = ROOT / "build" / "legal"
PAGES = ("privacy-policy", "terms", "delete-account")
STYLE = """
:root{color-scheme:light dark;--bg:#f6f9ff;--ink:#14213d;--line:#d5deec;--link:#1f5fe0}
@media(prefers-color-scheme:dark){:root{--bg:#0e1730;--ink:#edf2ff;--line:#33415f;--link:#8db4ff}}
body{margin:0;background:var(--bg);color:var(--ink);font:17px/1.6 system-ui,sans-serif}
main{max-width:44rem;margin:auto;padding:2rem 1.25rem 4rem}
h1{font-size:1.9rem;line-height:1.2}h2{margin-top:2.2rem;font-size:1.3rem}h3{margin-top:1.6rem;font-size:1.08rem}
a{color:var(--link)}li{margin:.35rem 0}.wide{overflow-x:auto}table{border-collapse:collapse;width:100%}
th,td{border-bottom:1px solid var(--line);padding:.6rem .5rem;text-align:start;vertical-align:top}
.draft{border:2px solid #c2410c;padding:.7rem 1rem;border-radius:.6rem;font-weight:600}
"""


def inline(text: str) -> str:
    text = html.escape(text)
    text = re.sub(r"\*\*(.+?)\*\*", r"<strong>\1</strong>", text)
    return re.sub(r"\[([^\]]+)\]\(([^)]+)\)", r'<a href="\2">\1</a>', text)


def table(lines: list[str]) -> str:
    rows = [[inline(c.strip()) for c in line.strip("|").split("|")] for line in lines]
    head = "".join(f"<th>{c}</th>" for c in rows[0])
    body = "".join("<tr>" + "".join(f"<td>{c}</td>" for c in row) + "</tr>" for row in rows[2:])
    return f'<div class="wide"><table><thead><tr>{head}</tr></thead><tbody>{body}</tbody></table></div>'


def to_html(text: str) -> str:
    """Headings, paragraphs, lists and tables: all these pages use."""
    parts = []
    for block in re.split(r"\n\s*\n", text.strip()):
        lines = block.splitlines()
        heading = re.match(r"(#{1,3}) (.+)", lines[0])
        if heading:
            size = len(heading[1])
            parts.append(f"<h{size}>{inline(heading[2])}</h{size}>")
        elif lines[0].startswith("|"):
            parts.append(table(lines))
        elif re.match(r"(- |\d+\. )", lines[0]):
            tag = "ul" if lines[0].startswith("- ") else "ol"
            items = "".join(f"<li>{inline(re.sub(r'^(- |[0-9]+[.] )', '', line))}</li>" for line in lines)
            parts.append(f"<{tag}>{items}</{tag}>")
        else:
            parts.append(f"<p>{inline(' '.join(lines))}</p>")
    return "\n".join(parts)


def main() -> int:
    draft = "--draft" in sys.argv[1:]
    details = json.loads((SOURCE / "details.json").read_text(encoding="utf-8"))
    missing = [key for key, value in details.items() if not value.strip()]
    if missing and not draft:
        print("Fill these in docs/legal/details.json first: " + ", ".join(missing))
        return 1
    OUT.mkdir(parents=True, exist_ok=True)
    for page in PAGES:
        text = (SOURCE / f"{page}.md").read_text(encoding="utf-8")
        for key, value in details.items():
            shown = value.strip() or ("." if key == "site" else f"[{key.upper().replace('_', ' ')}]")
            text = text.replace("{" + key + "}", shown)
        left = re.findall(r"\{[a-z_]+\}", text)
        if left:
            print(f"{page}: unknown words {left}")
            return 1
        title = html.escape(text.splitlines()[0].lstrip("# "))
        note = '<p class="draft">Draft: not published and not yet in force.</p>' if draft else ""
        (OUT / f"{page}.html").write_text(
            f'<!doctype html>\n<html lang="en"><head><meta charset="utf-8">'
            f'<meta name="viewport" content="width=device-width,initial-scale=1"><title>{title}</title>'
            f"<style>{STYLE}</style></head><body><main>{note}\n{to_html(text)}\n</main></body></html>\n",
            encoding="utf-8", newline="\n")
        print(OUT / f"{page}.html")
    return 0


if __name__ == "__main__":
    sys.exit(main())
