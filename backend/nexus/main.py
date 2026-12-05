import asyncio
import json
import logging
import os
import re
from contextlib import asynccontextmanager
from pathlib import Path

from fastapi import Body, FastAPI, Header, HTTPException, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse
from base64 import b64decode
from binascii import Error as Base64Error
from pydantic import BaseModel, ConfigDict, Field, StrictInt, field_validator

from .bootstrap import OPENAPI, ROOT, Runtime
from .intelligence.briefing import summarize_topics

logger = logging.getLogger("nexus")


class Empty(BaseModel):
    model_config = ConfigDict(extra="forbid", strict=True)


class Event(Empty):
    version: StrictInt = Field(ge=1, le=1)
    eventId: str
    category: str
    lane: str


class EnvelopeBody(Empty):
    v: StrictInt = Field(ge=1, le=1)
    iv: str = Field(pattern=r"^[A-Za-z0-9+/]{16}$")
    box: str = Field(min_length=24, max_length=2048, pattern=r"^[A-Za-z0-9+/]+={0,2}$")

    @field_validator("box")
    @classmethod
    def padded(cls, value: str) -> str:
        if len(value) % 4:
            raise ValueError("Invalid base64 length")
        try:
            b64decode(value, validate=True)
        except Base64Error as error:
            raise ValueError("Invalid base64") from error
        return value


def capability(header: str | None) -> str:
    if not header or not re.fullmatch(r"Bearer [0-9a-f]{64}", header):
        raise HTTPException(404, "Mailbox unavailable")
    return header[7:]


def make_app(directory: Path | None = None, database_url: str | None = None):
    @asynccontextmanager
    async def lifespan(app: FastAPI):
        runtime = Runtime(
            directory or Path(os.environ.get("NEXUS_DATA_DIR", ROOT / ".local/nexus")),
            database_url
            or (os.environ.get("DATABASE_URL") if directory is None else None),
        )
        app.state.runtime = runtime
        stop = asyncio.Event()

        async def maintain():
            while not stop.is_set():
                try:
                    await asyncio.to_thread(runtime.router.dispatch)
                    await asyncio.to_thread(runtime.mailboxes.expire)
                except Exception:
                    logger.warning("Background delivery or expiry failed. Retrying.")
                try:
                    await asyncio.wait_for(stop.wait(), timeout=3)
                except TimeoutError:
                    pass

        try:
            await asyncio.to_thread(runtime.initialize)
            worker = asyncio.create_task(maintain())
            try:
                yield
            finally:
                stop.set()
                await worker
        finally:
            runtime.close()

    app = FastAPI(
        title="NEXUS", version="1.0.0", lifespan=lifespan, openapi_url="/openapi.json"
    )
    # Swagger, clients and conformance tests use the same language-neutral file.
    app.openapi = lambda: json.loads(OPENAPI.read_text())

    @app.exception_handler(RequestValidationError)
    async def invalid(_request, _error):
        return JSONResponse({"detail": "Invalid request"}, status_code=400)

    @app.get("/v1/inbox")
    def inbox(request: Request):
        return request.app.state.runtime.inbox.snapshot()

    @app.post("/v1/demo/replay", status_code=201)
    def replay(request: Request, body: Empty | None = Body(default=None)):
        return request.app.state.runtime.router.replay()

    @app.get("/v1/briefing")
    def briefing(request: Request):
        return summarize_topics(request.app.state.runtime.inbox.snapshot()["items"])

    @app.get("/v1/analytics")
    def metrics(request: Request):
        return request.app.state.runtime.analytics.metrics()

    @app.put("/internal/v1/routed")
    def accept(event: Event, request: Request):
        try:
            request.app.state.runtime.analytics.accept(event.model_dump())
        except ValueError as error:
            raise HTTPException(400, "Invalid demo event") from error
        return {"accepted": True}

    @app.post("/v1/pair", status_code=201)
    def allocate(request: Request, body: Empty | None = Body(default=None)):
        created = request.app.state.runtime.pairing.create()
        if created is None:
            raise HTTPException(429, "Local pairing limit reached")
        return created

    @app.get("/v1/pair")
    def read(request: Request, authorization: str | None = Header(default=None)):
        result = request.app.state.runtime.pairing.read(capability(authorization))
        if result is None:
            raise HTTPException(404, "Mailbox unavailable")
        return result

    @app.put("/v1/pair")
    def store(
        body: EnvelopeBody,
        request: Request,
        authorization: str | None = Header(default=None),
    ):
        if not request.app.state.runtime.pairing.write(
            capability(authorization), body.model_dump()
        ):
            raise HTTPException(404, "Mailbox unavailable")
        return {"stored": True}

    @app.delete("/v1/pair")
    def forget(request: Request, authorization: str | None = Header(default=None)):
        request.app.state.runtime.pairing.forget(capability(authorization))
        return {"removed": True}

    return app


app = make_app()
