"""Makes ui/made.js: the wording and icons the window uses, taken from the phone app.

Run it after changing either:  python windows/crates/okiddo-window/make_ui.py
ui/computer.json holds what a computer says differently, and the words only it has.
"""
import html, json, pathlib, re

HERE = pathlib.Path(__file__).parent
REPO = HERE.parents[2]
KEY = re.compile(r'"((?:k|kc|kv|kw|kx|kt|kz|kl|kq|ky|ks|ke|kf|kr|ui|pc|msg|kc2|kc3|kw3)_[a-z0-9_]+)"')
ICON = re.compile(r'val (\w+): ImageVector by lazy \{\s*okIcon\(\s*"\w+",(.*?)\n        \)\n    \}', re.S)
SHAPE = re.compile(r'(Line|Soft|Solid|Dot|Fill)\(\s*((?:"[^"]*"\s*\+?\s*)+)', re.S)


def words(path):
    text = path.read_text(encoding="utf-8")
    found = re.findall(r'<string name="([^"]+)"[^>]*>(.*?)</string>', text, re.S)
    return {k: html.unescape(re.sub(r"\s*\n\s*", " ", v)).replace("\\'", "'").replace('\\"', '"').replace("\\n", "\n") for k, v in found}


def icons():
    made = {}
    for path in sorted((REPO / "core/ui/src/main/kotlin/com/shahaabapps/core/ui/icons").glob("OkIcons*.kt")):
        for name, body in ICON.findall(path.read_text(encoding="utf-8")):
            shapes = [(kind, "".join(re.findall(r'"([^"]*)"', d))) for kind, d in SHAPE.findall(body)]
            made[name] = "".join(f'<path{"" if kind == "Line" else " class=" + chr(34) + kind.lower() + chr(34)} d="{d}"/>' for kind, d in shapes)
    return made


ui = "".join((HERE / "ui" / f).read_text(encoding="utf-8") for f in ("words.js", "pages.js", "app.js"))
rust = "".join(p.read_text(encoding="utf-8") for p in (HERE / "src").glob("*.rs"))
used = sorted(set(KEY.findall(ui + rust)) | {"app_name"})
computer = json.loads((HERE / "ui/computer.json").read_text(encoding="utf-8"))
made = {"words": {}, "icons": {}}
for lang, folder in (("en", "values"), ("ar", "values-ar")):
    phone = words(REPO / f"core/ui/src/main/res/{folder}/strings.xml") | words(REPO / f"child-app/src/main/res/{folder}/strings.xml")
    all_words = {"app_name": "Okiddo Kids"} | phone | computer[lang]
    missing = [k for k in used if k not in all_words]
    assert not missing, f"no {lang} words for {missing}"
    made["words"][lang] = {k: all_words[k] for k in used}
    for k in used:
        if k not in computer[lang] and re.search("this phone|هذا الهاتف|[Cc]alls", all_words[k]):
            raise SystemExit(f"{lang} {k} still speaks of a phone: {all_words[k]}")
drawn = icons()
wanted = sorted(set(re.findall(r'"([A-Z][a-zA-Z]+)"', ui)) & set(drawn))
made["icons"] = {name: drawn[name] for name in wanted}
(HERE / "ui/made.js").write_text("const MADE = " + json.dumps(made, ensure_ascii=False, separators=(",", ":")) + ";\n", encoding="utf-8", newline="\n")
print(len(used), "words,", len(wanted), "icons")
