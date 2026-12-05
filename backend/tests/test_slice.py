import concurrent.futures
import hashlib
import json
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

from fastapi.routing import APIRoute
from fastapi.testclient import TestClient
from jsonschema import Draft202012Validator, FormatChecker
from openapi_spec_validator import validate
from sqlalchemy import inspect, select

from backend.nexus.bootstrap import OPENAPI, ROOT, Runtime
from backend.nexus.intelligence.classifier import Decision
from backend.nexus.main import make_app

SPEC = json.loads(OPENAPI.read_text())


def contract_response(client, method, path, expected=200, **kwargs):
    response = client.request(method, path, **kwargs)
    if response.status_code != expected:
        raise AssertionError((path, response.status_code, response.text, expected))
    schema = SPEC["paths"][path][method.lower()]["responses"][str(expected)]["content"][
        "application/json"
    ]["schema"]
    Draft202012Validator(
        {"components": SPEC["components"], **schema}, format_checker=FormatChecker()
    ).validate(response.json())
    return response.json()


class LocalSlice(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.runtime = Runtime(Path(self.temp.name))
        self.addCleanup(self.runtime.close)
        self.runtime.initialize()

    def test_shared_classifier_gates_and_model(self):
        classifier = self.runtime.router.classifier
        for words, label in [
            ("SECURITY ALERT", "security"),
            ("interview", "jobs"),
            ("invoice", "finance"),
            ("deadline", "work"),
            ("model release", "ai-tech"),
        ]:
            self.assertEqual(classifier.decide(words).category, label)
        self.assertEqual(
            [Decision("other", n).lane for n in [49, 50, 79, 80]],
            ["quiet", "grouped", "grouped", "priority"],
        )
        self.assertEqual(classifier.decide("no match", True).score, 100)
        self.assertEqual(
            classifier.decide("candidate portfolio screening"), Decision("jobs", 55)
        )
        self.assertEqual(
            classifier.decide("transformer quantization benchmark"),
            Decision("ai-tech", 55),
        )
        self.assertEqual(classifier.decide("portfolio"), Decision("other", 30))

    def test_python_export_is_reproducible(self):
        subprocess.run([sys.executable, "ai/train.py", "--check"], cwd=ROOT, check=True)

    def test_outbox_recovery_after_commit_before_ack(self):
        with patch.object(
            self.runtime.inbox, "acknowledge", side_effect=RuntimeError("lost ack")
        ):
            with self.assertRaises(RuntimeError):
                self.runtime.router.dispatch()
        self.assertEqual(self.runtime.analytics.metrics()["total"], 1)
        self.assertEqual(self.runtime.inbox.snapshot()["pending"], 7)
        self.runtime.router.dispatch()
        metrics = self.runtime.analytics.metrics()
        self.assertEqual(metrics["lanes"], {"priority": 4, "grouped": 2, "quiet": 1})
        self.assertEqual(
            [r["status"] for r in self.runtime.inbox.snapshot()["runs"]],
            ["delivered", "retry"],
        )

    def test_atomic_insert_rollback(self):
        with self.runtime.databases[0].engine.begin() as c:
            c.exec_driver_sql(
                "CREATE TRIGGER reject_event BEFORE INSERT ON outbox BEGIN SELECT RAISE(ABORT, 'injected'); END"
            )
        with self.assertRaises(Exception):
            self.runtime.inbox.record({"id": "atomic-test"}, {"eventId": "atomic-test"})
        with self.runtime.databases[0].engine.connect() as c:
            self.assertEqual(
                c.exec_driver_sql(
                    "SELECT count(*) FROM inbox WHERE id='atomic-test'"
                ).scalar(),
                0,
            )

    def test_concurrent_replay_restart_and_schema_ownership(self):
        with concurrent.futures.ThreadPoolExecutor(max_workers=3) as pool:
            replies = list(pool.map(lambda _: self.runtime.router.replay(), range(3)))
        self.assertEqual([r["inserted"] for r in replies], [0, 0, 0])
        self.runtime.router.dispatch()
        restarted = Runtime(Path(self.temp.name))
        self.addCleanup(restarted.close)
        restarted.initialize()
        snapshot = restarted.inbox.snapshot()
        sms = [r for r in snapshot["items"] if r["channel"] == "sms"]
        self.assertEqual(len(sms), 2)
        self.assertEqual(sms[0]["thread"], sms[1]["thread"])
        self.assertEqual(restarted.analytics.metrics()["total"], 7)
        self.assertEqual(
            [set(inspect(db.engine).get_table_names()) for db in restarted.databases],
            [{"inbox", "outbox", "runs"}, {"receipts"}, {"mailboxes"}],
        )

    def test_relay_expiry_limit_and_digest(self):
        token = self.runtime.pairing.create()["token"]
        boxes = self.runtime.mailboxes
        with boxes.db.engine.begin() as c:
            self.assertEqual(
                c.scalar(select(boxes.rows.c.address)),
                hashlib.sha256(token.encode()).hexdigest(),
            )
            c.exec_driver_sql("UPDATE mailboxes SET expires='2000-01-01'")
        self.assertIsNone(self.runtime.pairing.read(token))
        boxes.expire()
        with concurrent.futures.ThreadPoolExecutor(max_workers=8) as pool:
            slots = list(pool.map(lambda _: self.runtime.pairing.create(), range(65)))
        self.assertEqual(sum(slot is not None for slot in slots), 64)

    def test_openapi_and_actual_http(self):
        validate(SPEC)
        with TestClient(make_app(Path(self.temp.name))) as client:
            self.assertEqual(client.get("/openapi.json").json(), SPEC)
            implemented = {
                (r.path, m.lower())
                for r in client.app.routes
                if isinstance(r, APIRoute)
                for m in r.methods
            }
            published = {
                (p, m) for p, methods in SPEC["paths"].items() for m in methods
            }
            self.assertEqual(implemented, published)
            self.assertEqual(
                len(contract_response(client, "GET", "/v1/inbox")["items"]), 7
            )
            contract_response(client, "POST", "/v1/demo/replay", 201)
            contract_response(
                client, "POST", "/v1/demo/replay", 400, json={"body": "private"}
            )
            good = {
                "version": 1,
                "eventId": "interview",
                "category": "jobs",
                "lane": "priority",
            }
            contract_response(client, "PUT", "/internal/v1/routed", json=good)
            for extra in [
                {"body": "private"},
                {"version": True},
                {"eventId": "real-phone-id"},
                {"lane": "urgent"},
            ]:
                contract_response(
                    client, "PUT", "/internal/v1/routed", 400, json={**good, **extra}
                )
            contract_response(client, "GET", "/v1/analytics")
            groups = contract_response(client, "GET", "/v1/briefing")["groups"]
            work = next(group for group in groups if group["category"] == "work")
            self.assertEqual(work["headline"], "Deadline confirmed")
            self.assertEqual(work["eventIds"], ["deadline", "handoff"])
            self.assertEqual(sum(group["count"] for group in groups), 7)
            token = contract_response(client, "POST", "/v1/pair", 201)["token"]
            head = {"authorization": "Bearer " + token}
            empty = contract_response(client, "GET", "/v1/pair", headers=head)
            self.assertIsNone(empty["envelope"])
            box = {"v": 1, "iv": "A" * 16, "box": "A" * 24}
            contract_response(client, "PUT", "/v1/pair", headers=head, json=box)
            for edit in [{"extra": "private"}, {"box": "x=" * 12}, {"v": False}]:
                contract_response(
                    client, "PUT", "/v1/pair", 400, headers=head, json={**box, **edit}
                )
            self.assertEqual(
                contract_response(client, "GET", "/v1/pair", headers=head)["envelope"],
                box,
            )
            contract_response(client, "DELETE", "/v1/pair", headers=head)
            contract_response(client, "GET", "/v1/pair", 404, headers=head)
            contract_response(client, "GET", "/v1/pair", 404)
