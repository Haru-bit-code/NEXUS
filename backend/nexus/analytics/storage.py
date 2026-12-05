from sqlalchemy import Column, Table, Text, select
from ..contracts import Routed
from ..infrastructure.database import Database, json_type


class SqlReceipts:
    def __init__(self, db: Database):
        self.db = db
        self.rows = Table(
            "receipts",
            db.metadata,
            Column("id", Text, primary_key=True),
            Column("event", json_type, nullable=False),
        )

    def accept(self, event: Routed) -> None:
        with self.db.engine.begin() as conn:
            conn.execute(
                self.db.insert(self.rows)
                .values(id=event["eventId"], event=event)
                .on_conflict_do_nothing()
            )

    def all(self) -> list[Routed]:
        with self.db.engine.connect() as conn:
            return list(conn.scalars(select(self.rows.c.event)))
