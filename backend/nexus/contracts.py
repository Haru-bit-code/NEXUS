"""Wire vocabulary shared by modules. OpenAPI v1 is the external source of truth."""

from typing import Literal, TypedDict

CATEGORIES = ("security", "jobs", "finance", "work", "ai-tech", "other")
LANES = ("priority", "grouped", "quiet")


class Routed(TypedDict):
    version: Literal[1]
    eventId: str
    category: str
    lane: str


class Envelope(TypedDict):
    v: Literal[1]
    iv: str
    box: str
