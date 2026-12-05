from datetime import datetime, timezone
from sqlalchemy import (
    BigInteger,
    Boolean,
    Column,
    ForeignKey,
    Integer,
    Table,
    Text,
    delete,
    false,
    select,
    update,
)
from ..contracts import Routed
from ..infrastructure.database import Database, json_type


class SqlInbox:
    def __init__(self, db: Database):
        self.db = db
        self.items = Table(
            "inbox",
            db.metadata,
            Column("id", Text, primary_key=True),
            Column("item", json_type, nullable=False),
        )
        self.outbox = Table(
            "outbox",
            db.metadata,
            Column("id", Text, ForeignKey(self.items.c.id), primary_key=True),
            Column("event", json_type, nullable=False),
            Column("delivered", Boolean, nullable=False, server_default=false()),
        )
        self.runs = Table(
            "runs",
            db.metadata,
            Column(
                "seq", BigInteger().with_variant(Integer, "sqlite"), primary_key=True
            ),
            Column("run", json_type, nullable=False),
        )

    def record(self, item: dict, event: Routed) -> bool:
        with self.db.engine.begin() as conn:
            result = conn.execute(
                self.db.insert(self.items)
                .values(id=item["id"], item=item)
                .on_conflict_do_nothing()
                .returning(self.items.c.id)
            )
            if result.scalar_one_or_none() is None:
                return False
            conn.execute(self.outbox.insert().values(id=item["id"], event=event))
            return True

    def snapshot(self) -> dict:
        with self.db.engine.connect() as conn:
            rows = conn.execute(
                select(self.items.c.item, self.outbox.c.delivered)
                .select_from(self.items.join(self.outbox))
                .order_by(self.items.c.item["at"].as_string().desc(), self.items.c.id)
            ).all()
            runs = conn.scalars(
                select(self.runs.c.run).order_by(self.runs.c.seq.desc()).limit(20)
            ).all()
        return {
            "mode": "demo",
            "items": [row.item for row in rows],
            "pending": sum(not row.delivered for row in rows),
            "runs": list(runs),
        }

    def pending(self) -> list[Routed]:
        with self.db.engine.connect() as conn:
            return list(
                conn.scalars(
                    select(self.outbox.c.event)
                    .where(~self.outbox.c.delivered)
                    .order_by(self.outbox.c.id)
                    .limit(100)
                )
            )

    def acknowledge(self, event_id: str) -> None:
        with self.db.engine.begin() as conn:
            conn.execute(
                update(self.outbox)
                .where(self.outbox.c.id == event_id)
                .values(delivered=True)
            )

    def log(self, delivered: int, status: str) -> None:
        run = {
            "at": datetime.now(timezone.utc).isoformat(),
            "delivered": delivered,
            "status": status,
        }
        with self.db.engine.begin() as conn:
            conn.execute(self.runs.insert().values(run=run))
            latest = select(self.runs.c.seq).order_by(self.runs.c.seq.desc()).limit(50)
            conn.execute(delete(self.runs).where(self.runs.c.seq.not_in(latest)))
