"""Set NEXUS_TEST_PG_URL to an EMPTY disposable PostgreSQL database."""

import hashlib
import json
import os
from pathlib import Path
import unittest
from backend.nexus.bootstrap import Runtime


@unittest.skipUnless(
    os.environ.get("NEXUS_TEST_PG_URL"), "optional PostgreSQL compatibility suite"
)
class PostgresTransition(unittest.TestCase):
    def test_prior_tables_events_and_active_pairing(self):
        import psycopg

        url = os.environ["NEXUS_TEST_PG_URL"]
        token = "1" * 64
        envelope = {"v": 1, "box": "A" * 24, "iv": "A" * 16}
        with psycopg.connect(url) as conn:
            existing = conn.execute(
                "SELECT nspname FROM pg_namespace WHERE nspname IN ('routing','insights','pairing')"
            ).fetchall()
            if existing:
                self.fail(
                    "Use an empty disposable database. Existing schemas were preserved."
                )
            conn.execute("""
                CREATE SCHEMA routing; CREATE SCHEMA insights; CREATE SCHEMA pairing;
                CREATE TABLE routing.inbox(id text PRIMARY KEY,item jsonb NOT NULL);
                CREATE TABLE routing.outbox(id text PRIMARY KEY REFERENCES routing.inbox,event jsonb NOT NULL,delivered boolean NOT NULL DEFAULT false);
                CREATE TABLE routing.runs(seq bigserial PRIMARY KEY,run jsonb NOT NULL);
                CREATE TABLE insights.receipts(id text PRIMARY KEY,event jsonb NOT NULL);
                CREATE TABLE pairing.mailboxes(address text PRIMARY KEY,envelope jsonb,expires timestamptz NOT NULL);
            """)
            event = {
                "version": 1,
                "eventId": "interview",
                "category": "jobs",
                "lane": "priority",
            }
            from backend.nexus.bootstrap import ASSETS

            legacy = next(
                row
                for row in json.loads((ASSETS / "demo.json").read_text())
                if row["id"] == "interview"
            )
            legacy.update(category="jobs", score=92, lane="priority")
            conn.execute(
                "INSERT INTO routing.inbox VALUES ('interview',%s)",
                (json.dumps(legacy),),
            )
            conn.execute(
                "INSERT INTO routing.outbox VALUES ('interview',%s,false)",
                (json.dumps(event),),
            )
            conn.execute(
                "INSERT INTO insights.receipts VALUES ('interview',%s)",
                (json.dumps(event),),
            )
            conn.execute(
                "INSERT INTO pairing.mailboxes VALUES (%s,%s,now()+interval '1 hour')",
                (hashlib.sha256(token.encode()).hexdigest(), json.dumps(envelope)),
            )
        runtime = Runtime(Path("."), url)
        try:
            runtime.initialize()
            self.assertEqual(runtime.pairing.read(token)["envelope"], envelope)
            runtime.router.dispatch()
            self.assertEqual(runtime.analytics.metrics()["total"], 7)
            self.assertEqual(runtime.inbox.snapshot()["pending"], 0)
            fresh = runtime.pairing.create()["token"]
            self.assertTrue(runtime.pairing.write(fresh, envelope))
            runtime.pairing.forget(fresh)
            self.assertIsNone(runtime.pairing.read(fresh))
        finally:
            runtime.close()
