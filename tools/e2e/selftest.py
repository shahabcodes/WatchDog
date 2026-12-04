"""Self-test of the harness's pure parts (no devices, no Firebase).

    python tools/e2e/selftest.py
"""
from __future__ import annotations

import json
import subprocess
import sys
import tempfile
import threading
import unittest
from datetime import datetime, timezone
from http.server import BaseHTTPRequestHandler, HTTPServer
from pathlib import Path
from urllib.parse import parse_qs, unquote, urlparse

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

from harness.config import Config, parse_env_file  # noqa: E402
from harness.firestore import Firestore, from_fields, from_value, to_fields, to_value  # noqa: E402
from harness.paths import ChildPaths, rule_doc_id  # noqa: E402
from harness.runner import TestCase, run_one, select, write_report  # noqa: E402
from harness.uitree import Sel, find_all, find_first, nearest_below, parse_dump, summarize  # noqa: E402

SAMPLE = (HERE / "samples" / "block_screen.xml").read_text(encoding="utf-8")


class UiTreeTest(unittest.TestCase):
    def setUp(self) -> None:
        self.nodes = parse_dump(SAMPLE)

    def test_parses_all_nodes_and_ignores_trailer(self) -> None:
        self.assertEqual(len(self.nodes), 12)

    def test_bounds_and_center(self) -> None:
        n = find_first(self.nodes, "Clock is off for now")
        assert n is not None
        self.assertEqual(n.bounds, (120, 1010, 960, 1090))
        self.assertEqual(n.center, (540, 1050))

    def test_exact_then_contains_fallback(self) -> None:
        self.assertEqual(find_first(self.nodes, "Ask to allow it").text, "Ask to allow it")  # type: ignore[union-attr]
        self.assertEqual(find_first(self.nodes, "ask them").text[:18], "Your parent turned")  # type: ignore[index,union-attr]
        self.assertIsNone(find_first(self.nodes, Sel(text="ask them")))

    def test_selectors(self) -> None:
        self.assertEqual(len(find_all(self.nodes, Sel(text_regex=r"^Ask "))), 2)
        self.assertEqual(find_first(self.nodes, Sel(desc="Home")).selected, True)  # type: ignore[union-attr]
        self.assertEqual(len(find_all(self.nodes, Sel(res_id="content"))), 1)
        self.assertEqual(len(find_all(self.nodes, Sel(any_contains="HOME SCREEN", clickable=True))), 1)
        self.assertEqual(len(find_all(self.nodes, Sel(cls="TextView", package="com.shahaabapps.shield"))), 5)

    def test_zero_size_nodes_are_invisible(self) -> None:
        self.assertIsNone(find_first(self.nodes, Sel(text="Hidden")))

    def test_nearest_below(self) -> None:
        title = find_first(self.nodes, "Clock is off for now")
        asks = find_all(self.nodes, Sel(text_regex=r"^Ask "))
        self.assertEqual(nearest_below(asks, title).text, "Ask to allow it")  # type: ignore[arg-type,union-attr]
        self.assertIsNone(nearest_below([title], asks[-1]))  # type: ignore[list-item]

    def test_summarize_and_bad_input(self) -> None:
        self.assertIn("'Go to home screen'", summarize(self.nodes))
        with self.assertRaises(ValueError):
            parse_dump("ERROR: could not get idle state.")


class FirestoreValueTest(unittest.TestCase):
    def test_round_trip(self) -> None:
        data = {
            "s": "x", "i": 42, "big": 1_733_000_000_000, "f": 1.5, "b": True, "n": None,
            "l": [1, "a", [2]], "m": {"k": {"deep": False}}, "raw": b"\x00\x01",
            "t": datetime(2026, 12, 5, 10, 30, 0, 123456, tzinfo=timezone.utc),
        }
        self.assertEqual(from_fields(to_fields(data)), data)

    def test_wire_shapes(self) -> None:
        self.assertEqual(to_value(7), {"integerValue": "7"})
        self.assertEqual(to_value(True), {"booleanValue": True})  # bool is not int here
        self.assertEqual(to_value({3, 1}), {"arrayValue": {"values": [{"integerValue": "1"}, {"integerValue": "3"}]}})
        self.assertEqual(to_value([]), {"arrayValue": {"values": []}})
        self.assertEqual(from_value({"arrayValue": {}}), [])
        self.assertEqual(from_value({"mapValue": {}}), {})

    def test_nanosecond_timestamp(self) -> None:
        ts = from_value({"timestampValue": "2026-12-05T10:30:00.123456789Z"})
        self.assertEqual(ts, datetime(2026, 12, 5, 10, 30, 0, 123456, tzinfo=timezone.utc))
        self.assertEqual(from_value({"timestampValue": "2026-12-05T10:30:00Z"}).second, 0)

    def test_unsupported(self) -> None:
        with self.assertRaises(TypeError):
            to_value(object())


class _FakeFirestore(BaseHTTPRequestHandler):
    """A tiny in-memory stand-in for the emulator's REST API."""

    docs: dict[str, dict] = {}
    auth_seen: list[str] = []

    def log_message(self, *args: object) -> None:  # quiet
        pass

    def _path(self) -> tuple[str, dict[str, list[str]]]:
        u = urlparse(self.path)
        rel = unquote(u.path.split("/documents/", 1)[1])
        return rel, parse_qs(u.query)

    def _send(self, code: int, body: dict | None = None) -> None:
        raw = json.dumps(body or {}).encode()
        self.send_response(code)
        self.send_header("Content-Length", str(len(raw)))
        self.end_headers()
        self.wfile.write(raw)

    def do_GET(self) -> None:
        self.auth_seen.append(self.headers.get("Authorization", ""))
        rel, _q = self._path()
        if rel in self.docs:
            return self._send(200, {"name": "x/" + rel, "fields": self.docs[rel]})
        children = [{"name": "x/" + k, "fields": v} for k, v in self.docs.items()
                    if k.rsplit("/", 1)[0] == rel]
        return self._send(200, {"documents": children}) if children else self._send(404)

    def do_PATCH(self) -> None:
        rel, q = self._path()
        fields = json.loads(self.rfile.read(int(self.headers["Content-Length"])))["fields"]
        mask = q.get("updateMask.fieldPaths")
        self.docs[rel] = {**self.docs.get(rel, {}), **fields} if mask else fields
        self._send(200, {"name": "x/" + rel, "fields": self.docs[rel]})

    def do_POST(self) -> None:
        rel, _q = self._path()
        fields = json.loads(self.rfile.read(int(self.headers["Content-Length"])))["fields"]
        doc = f"{rel}/auto{len(self.docs)}"
        self.docs[doc] = fields
        self._send(200, {"name": "x/" + doc})

    def do_DELETE(self) -> None:
        rel, _q = self._path()
        self.docs.pop(rel, None)
        self._send(200)


class FirestoreClientTest(unittest.TestCase):
    def setUp(self) -> None:
        _FakeFirestore.docs = {}
        self.server = HTTPServer(("127.0.0.1", 0), _FakeFirestore)
        threading.Thread(target=self.server.serve_forever, daemon=True).start()
        base = f"http://127.0.0.1:{self.server.server_port}/v1/projects/p/databases/(default)/documents"
        self.fs = Firestore(base)

    def tearDown(self) -> None:
        self.server.shutdown()
        self.server.server_close()

    def test_crud(self) -> None:
        p = ChildPaths("kid1")
        self.assertIsNone(self.fs.get(p.focus))
        self.fs.set(p.focus, {"bedtime": {"enabled": True}, "x": 1})
        self.fs.patch(p.focus, {"x": 2})
        self.assertEqual(self.fs.get(p.focus), {"bedtime": {"enabled": True}, "x": 2})
        new_id = self.fs.create(p.requests, {"status": "PENDING"})
        self.assertEqual(self.fs.ids(p.requests), {new_id})
        self.assertEqual(self.fs.list(p.requests), [(new_id, {"status": "PENDING"})])
        raw = self.fs.get_raw(p.focus)
        self.fs.delete(p.focus)
        self.assertIsNone(self.fs.get(p.focus))
        self.fs.set_raw(p.focus, raw or {})
        self.assertEqual(self.fs.get(p.focus)["x"], 2)  # type: ignore[index]
        self.assertIn("Bearer owner", _FakeFirestore.auth_seen)


class ConfigAndPathsTest(unittest.TestCase):
    def test_env_file(self) -> None:
        text = "# c\nexport A=1\nB = 'two words'\nC=\"x=y\"\nbad line\n"
        self.assertEqual(parse_env_file(text), {"A": "1", "B": "two words", "C": "x=y"})

    def test_rule_doc_id_matches_kotlin_sha256(self) -> None:
        # FirebaseAppRulesRepository.ruleDocId: lowercase hex SHA-256 of the package.
        self.assertEqual(rule_doc_id("abc"), "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad")
        self.assertEqual(ChildPaths("k").app_rule_hashed("abc").split("/")[-1], rule_doc_id("abc"))


class RunnerTest(unittest.TestCase):
    def test_cleanup_skip_fail_and_report(self) -> None:
        calls: list[str] = []

        def passes(ctx):  # type: ignore[no-untyped-def]
            ctx.cleanup("a", lambda: calls.append("a"))
            ctx.cleanup("b", lambda: calls.append("b"))
            ctx.note("measured")

        def skips(ctx):  # type: ignore[no-untyped-def]
            ctx.skip("because")

        def fails(ctx):  # type: ignore[no-untyped-def]
            ctx.cleanup("c", lambda: calls.append("c"))
            raise AssertionError("boom")

        with tempfile.TemporaryDirectory() as tmp:
            cfg = Config(out_root=Path(tmp))
            out = Path(tmp)
            results = [run_one(TestCase(n, f, (), ""), cfg, None, {}, out)  # type: ignore[arg-type]
                       for n, f in (("p", passes), ("s", skips), ("f", fails))]
            self.assertEqual([r.status for r in results], ["PASS", "SKIP", "FAIL"])
            self.assertEqual(calls, ["b", "a", "c"])  # LIFO, and cleanup runs on failure
            needs_dev = run_one(TestCase("d", passes, ("child",), ""), cfg, None, {}, out)  # type: ignore[arg-type]
            self.assertEqual(needs_dev.status, "SKIP")
            report = write_report(results, out, cfg).read_text(encoding="utf-8")
            self.assertIn("1 passed, 1 failed, 1 skipped", report)
            self.assertIn("boom", report)

    def test_select(self) -> None:
        tests = [TestCase(n, lambda c: None, (), "") for n in ("smoke_a", "block_b", "smoke_c")]
        self.assertEqual([t.name for t in select(tests, "smoke")], ["smoke_a", "smoke_c"])
        self.assertEqual([t.name for t in select(tests, "*_b")], ["block_b"])
        self.assertEqual(len(select(tests, None)), 3)
        self.assertEqual([t.name for t in select(tests, "block_b, smoke_c")], ["block_b", "smoke_c"])


class ListOutputTest(unittest.TestCase):
    def test_list_needs_no_devices(self) -> None:
        proc = subprocess.run([sys.executable, str(HERE / "run.py"), "--list"], capture_output=True, text=True, timeout=60)
        self.assertEqual(proc.returncode, 0, proc.stderr)
        lines = proc.stdout.strip().splitlines()
        names = [ln.split()[0] for ln in lines[:-1]]
        self.assertEqual(lines[-1], f"{len(names)} tests")
        self.assertEqual(len(names), len(set(names)))
        for expected in ("smoke_parent_launch", "block_rule_shows_block_screen", "ask_approve_opens_app_until_grant_ends",
                         "settings_lock_app_info", "geofence_arrive_and_leave_alerts", "child_secure_code_shows_qr"):
            self.assertIn(expected, names)
        filtered = subprocess.run([sys.executable, str(HERE / "run.py"), "--list", "-k", "smoke"],
                                  capture_output=True, text=True, timeout=60)
        self.assertTrue(all(ln.startswith("smoke_") for ln in filtered.stdout.splitlines()[:-1]))


if __name__ == "__main__":
    unittest.main(verbosity=2)
