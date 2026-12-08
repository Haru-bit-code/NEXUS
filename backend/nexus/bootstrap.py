"""The single composition root. Only this module connects the bounded contexts."""

import json
from pathlib import Path
from .analytics.application import Analytics
from .analytics.storage import SqlReceipts
from .infrastructure.database import Database
from .intelligence.classifier import Classifier
from .pairing.application import Pairing
from .pairing.storage import SqlMailboxes
from .routing.application import Router
from .routing.storage import SqlInbox

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "packages/contracts/assets"
OPENAPI = ROOT / "packages/contracts/openapi/v1.json"


class Runtime:
    def __init__(self, directory: Path, url: str | None = None):
        routing, analytics, pairing = self.databases = [
            Database(owner, directory, url)
            for owner in ("routing", "insights", "pairing")
        ]
        self.inbox = SqlInbox(routing)
        self.mailboxes = SqlMailboxes(pairing)
        fixtures = json.loads((ASSETS / "demo.json").read_text())
        rules = json.loads((ASSETS / "rules.json").read_text())
        model = json.loads((ASSETS / "classifier-v1.json").read_text())
        signals = json.loads((ASSETS / "signals.json").read_text())
        self.analytics = Analytics(
            SqlReceipts(analytics), {row["id"] for row in fixtures}
        )
        self.pairing = Pairing(self.mailboxes)
        self.router = Router(
            self.inbox, self.analytics, Classifier(rules, model, signals), fixtures
        )

    def initialize(self):
        for db in self.databases:
            db.initialize()
        self.mailboxes.expire()
        self.router.replay()

    def close(self):
        for db in self.databases:
            db.engine.dispose()
