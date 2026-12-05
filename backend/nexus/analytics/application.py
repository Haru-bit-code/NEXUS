from collections import Counter
from typing import Protocol
from ..contracts import CATEGORIES, LANES, Routed


class Receipts(Protocol):
    def accept(self, event: Routed) -> None: ...
    def all(self) -> list[Routed]: ...


class Analytics:
    def __init__(self, receipts: Receipts, demo_ids: set[str]):
        self.receipts = receipts
        self.demo_ids = demo_ids

    def accept(self, event: Routed) -> None:
        if (
            set(event) != {"version", "eventId", "category", "lane"}
            or type(event["version"]) is not int
            or event["version"] != 1
            or event["eventId"] not in self.demo_ids
            or event["category"] not in CATEGORIES
            or event["lane"] not in LANES
        ):
            raise ValueError("Invalid routed event")
        self.receipts.accept(event)

    def metrics(self) -> dict:
        rows = self.receipts.all()
        return {
            "mode": "demo",
            "total": len(rows),
            "categories": dict(Counter(r["category"] for r in rows)),
            "lanes": dict(Counter(r["lane"] for r in rows)),
        }
