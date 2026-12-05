"""Technical connection plumbing only. Each module declares and queries its own tables."""

from pathlib import Path
from sqlalchemy import JSON, MetaData, create_engine, event
from sqlalchemy.dialects import postgresql, sqlite
from sqlalchemy.engine import make_url
from sqlalchemy.schema import CreateSchema

json_type = JSON().with_variant(postgresql.JSONB(), "postgresql")


class Database:
    def __init__(self, owner: str, directory: Path, postgres_url: str | None):
        if postgres_url:
            url = make_url(postgres_url)
            if url.get_backend_name() not in ("postgres", "postgresql"):
                raise ValueError("DATABASE_URL must identify PostgreSQL")
            self.engine = create_engine(
                url.set(drivername="postgresql+psycopg"), pool_pre_ping=True
            )
            self.metadata = MetaData(schema=owner)
            self.insert = postgresql.insert
        else:
            directory.mkdir(parents=True, exist_ok=True)
            self.engine = create_engine(
                "sqlite:///" + str((directory / (owner + ".sqlite3")).resolve()),
                connect_args={"timeout": 15},
            )
            self.metadata = MetaData()
            self.insert = sqlite.insert

            @event.listens_for(self.engine, "connect")
            def configure(connection, _record):
                connection.execute("PRAGMA foreign_keys=ON")

    def initialize(self):
        with self.engine.begin() as conn:
            if self.metadata.schema:
                conn.execute(CreateSchema(self.metadata.schema, if_not_exists=True))
            self.metadata.create_all(conn)
