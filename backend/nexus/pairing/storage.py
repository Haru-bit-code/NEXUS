from datetime import datetime, timedelta, timezone
from sqlalchemy import Column, DateTime, Table, Text, delete, func, select, update
from ..contracts import Envelope
from ..infrastructure.database import Database, json_type


class SqlMailboxes:
    def __init__(self, db: Database):
        self.db = db
        self.rows = Table(
            "mailboxes",
            db.metadata,
            Column("address", Text, primary_key=True),
            Column("envelope", json_type),
            Column("expires", DateTime(timezone=True), nullable=False),
        )

    def allocate(self, address: str) -> bool:
        with self.db.engine.begin() as conn:
            if conn.dialect.name == "sqlite":
                conn.exec_driver_sql("BEGIN IMMEDIATE")
            else:
                conn.exec_driver_sql(
                    "LOCK TABLE pairing.mailboxes IN SHARE ROW EXCLUSIVE MODE"
                )
            now = datetime.now(timezone.utc)
            conn.execute(delete(self.rows).where(self.rows.c.expires <= now))
            if conn.scalar(select(func.count()).select_from(self.rows)) >= 64:
                return False
            conn.execute(
                self.rows.insert().values(
                    address=address, expires=now + timedelta(days=1)
                )
            )
            return True

    def live(self, address: str):
        return (self.rows.c.address == address) & (
            self.rows.c.expires > datetime.now(timezone.utc)
        )

    def read(self, address: str) -> dict | None:
        with self.db.engine.connect() as conn:
            row = conn.execute(
                select(self.rows.c.envelope).where(self.live(address))
            ).first()
            return {"envelope": row.envelope} if row is not None else None

    def store(self, address: str, envelope: Envelope) -> bool:
        with self.db.engine.begin() as conn:
            return (
                conn.execute(
                    update(self.rows)
                    .where(self.live(address))
                    .values(envelope=envelope)
                ).rowcount
                == 1
            )

    def forget(self, address: str) -> None:
        with self.db.engine.begin() as conn:
            conn.execute(delete(self.rows).where(self.rows.c.address == address))

    def expire(self) -> None:
        with self.db.engine.begin() as conn:
            conn.execute(
                delete(self.rows).where(
                    self.rows.c.expires <= datetime.now(timezone.utc)
                )
            )
